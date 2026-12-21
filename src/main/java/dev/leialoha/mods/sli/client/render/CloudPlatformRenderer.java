package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.SliClientConfig;
import dev.leialoha.mods.sli.client.compat.ShaderPacks;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector4fc;

public final class CloudPlatformRenderer extends EntityRenderer<CloudPlatformEntity, CloudPlatformRenderer.State> {
    private static final RenderType SHADOW_TYPE = RenderTypes.entitySolid(SkyLinealIndustry.id("textures/misc/white.png"));
    private static final float RAIN_GRAY = 0.6F;
    private static final double GRID_EPSILON = 1.0E-4;
    private static final float INSIDE_MARGIN = 0.3F;
    private static final float ORIGIN_SCALE = 16384.0F;
    private static final float ORIGIN_RANGE = 512.0F;
    private static final int ORIGIN_MAX = (1 << 24) - 1;
    private static final int[][] BOX_FACES = {
            {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
    private static final Map<CloudPlatformEntity, Cache> CACHES = new HashMap<>();

    public CloudPlatformRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CloudPlatformEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.layout = entity.layout();
        state.formation = entity.formation(partialTicks);
        fillSky(state, entity.level(), partialTicks);
        Minecraft minecraft = Minecraft.getInstance();
        int baseX = Mth.floor(entity.getX() + GRID_EPSILON);
        int baseZ = Mth.floor(entity.getZ() + GRID_EPSILON);
        int surface = Mth.floor(entity.surfaceY() + GRID_EPSILON);
        state.offsetX = (float) (baseX - entity.getX());
        state.offsetY = (float) (surface - entity.getY());
        state.offsetZ = (float) (baseZ - entity.getZ());
        Cache cache = CACHES.computeIfAbsent(entity, key -> new Cache());
        state.mesh = cache.mesh(entity, baseX, surface, baseZ);
        state.volume = cache.volume;
        Vec3 camera = minecraft.gameRenderer.mainCamera().position();
        state.cameraInside = state.volume != null && insideBox(state.volume.volume(),
                (float) (camera.x - baseX), (float) (camera.y - surface), (float) (camera.z - baseZ));
        state.overlay.extract(entity, partialTicks);
    }

    @Override
    protected AABB getBoundingBoxForCulling(CloudPlatformEntity entity, float partialTicks) {
        AABB bounds = entity.layoutBounds();
        double reach = CloudPuffs.REACH + TetherOverlay.FLIGHT_MARGIN;
        return new AABB(bounds.minX - reach, bounds.minY - CloudPuffs.DEPTH, bounds.minZ - reach,
                bounds.maxX + reach, bounds.maxY + 2.0, bounds.maxZ + reach);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        submitCloud(state, poseStack, collector);
        if (!ShaderPacks.renderingShadowPass()) {
            state.overlay.submit(poseStack, collector);
        }
        super.submit(state, poseStack, collector, camera);
    }

    static void fillSky(State state, Level level, float partialTicks) {
        state.motion = SliClientConfig.CLOUD_MOTION.getAsBoolean();
        Vector4fc tint = Minecraft.getInstance().gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.CLOUD_COLOR, partialTicks);
        state.brightness = Mth.clamp(Math.max(tint.x(), Math.max(tint.y(), tint.z())), 0.0F, 1.0F);
        state.storm = Mth.clamp(Math.max(level.getRainLevel(partialTicks) * RAIN_GRAY, level.getThunderLevel(partialTicks)), 0.0F, 1.0F);
    }

    static void submitCloud(State state, PoseStack poseStack, SubmitNodeCollector collector) {
        if (!state.layout.cells().isEmpty()) {
            if (ShaderPacks.renderingShadowPass()) {
                collector.submitCustomGeometry(poseStack, SHADOW_TYPE, (pose, buffer) -> drawShadowProxy(state, pose, buffer));
            } else if (state.volume != null && ShaderPacks.inUse()) {
                CloudVolumeOverlay.queue(state.volume, state.cameraInside, poseStack.last().copy(), state);
            } else if (state.volume != null) {
                RenderType type = state.volume.renderType(state.cameraInside);
                CloudVolume.Encoded encoded = state.volume.volume();
                SubmitNodeCollector.CustomGeometryRenderer box = (pose, buffer) -> drawVolumeBox(state, encoded, pose, buffer);
                if (collector instanceof SubmitNodeStorage storage && !Minecraft.getInstance().gameRenderer.useImprovedTransparency()) {
                    storage.order(0).afterTerrain.submit(new CustomFeatureRenderer.Submit(poseStack.last().copy(), type, box));
                } else {
                    collector.submitCustomGeometry(poseStack, type, box);
                }
            }
        }
    }

    private static boolean insideBox(CloudVolume.Encoded volume, float x, float y, float z) {
        return x > volume.boxMinX() - INSIDE_MARGIN && x < volume.boxMaxX() + INSIDE_MARGIN
                && y > volume.boxMinY() - INSIDE_MARGIN && y < volume.boxMaxY() + INSIDE_MARGIN
                && z > volume.boxMinZ() - INSIDE_MARGIN && z < volume.boxMaxZ() + INSIDE_MARGIN;
    }

    static void drawVolumeBox(State state, CloudVolume.Encoded volume, PoseStack.Pose pose, VertexConsumer buffer) {
        Vector3f origin = pose.pose().transformPosition(state.offsetX, state.offsetY, state.offsetZ, new Vector3f());
        int packedY = Mth.clamp(Math.round((origin.y() + ORIGIN_RANGE) * ORIGIN_SCALE), 0, ORIGIN_MAX);
        int red = packedY >>> 16 & 0xFF;
        int green = packedY >>> 8 & 0xFF;
        int blue = packedY & 0xFF;
        int alpha = state.motion ? 0xFF : 0;
        float[] xs = {volume.boxMinX(), volume.boxMaxX()};
        float[] ys = {volume.boxMinY(), volume.boxMaxY()};
        float[] zs = {volume.boxMinZ(), volume.boxMaxZ()};
        Vector3f corner = new Vector3f();
        for (int[] face : BOX_FACES) {
            for (int index : face) {
                pose.pose().transformPosition(
                        state.offsetX + xs[index >> 2 & 1],
                        state.offsetY + ys[index >> 1 & 1],
                        state.offsetZ + zs[index & 1],
                        corner);
                buffer.addVertex(corner.x(), corner.y(), corner.z())
                        .setUv(origin.x(), origin.z())
                        .setColor(red, green, blue, alpha)
                        .setNormal(state.brightness, state.storm, state.formation);
            }
        }
    }

    private static void drawShadowProxy(State state, PoseStack.Pose pose, VertexConsumer buffer) {
        float[] vertices = state.mesh.solid();
        for (int v = 0; v < vertices.length; v += CloudMesher.VERTEX_STRIDE) {
            buffer.addVertex(pose, state.offsetX + vertices[v], state.offsetY + vertices[v + 1], state.offsetZ + vertices[v + 2])
                    .setColor(1.0F, 1.0F, 1.0F, 1.0F)
                    .setUv(0.5F, 0.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(state.lightCoords)
                    .setNormal(pose, vertices[v + 3], vertices[v + 4], vertices[v + 5]);
        }
    }

    public static float insideAmount(CloudPlatformEntity entity, Vec3 position) {
        Cache cache = CACHES.get(entity);
        if (cache == null) {
            return 0.0F;
        }
        float density = cache.mesh.density(
                (float) (position.x - cache.baseX),
                (float) (position.y - cache.surface),
                (float) (position.z - cache.baseZ));
        return Mth.clamp((density - CloudMesher.MIST_ISO) / (CloudMesher.SOLID_ISO - CloudMesher.MIST_ISO), 0.0F, 1.0F);
    }

    public static void releaseStale(Level level) {
        Iterator<Map.Entry<CloudPlatformEntity, Cache>> entries = CACHES.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<CloudPlatformEntity, Cache> entry = entries.next();
            if (level == null || entry.getKey().isRemoved() || entry.getKey().level() != level) {
                entry.getValue().close();
                entries.remove();
            }
        }
    }

    private static final class Cache implements AutoCloseable {
        private CloudLayout layout;
        private List<CloudMesher.Blob> blobs = List.of();
        private long[] region = new long[0];
        private Set<Long> blocked;
        private long checkedTick = Long.MIN_VALUE;
        private int baseX;
        private int surface;
        private int baseZ;
        private CloudMesher.Mesh mesh = CloudMesher.Mesh.EMPTY;
        private CloudVolumeTexture volume;

        CloudMesher.Mesh mesh(CloudPlatformEntity entity, int baseX, int surface, int baseZ) {
            Level level = entity.level();
            CloudLayout layout = entity.layout();
            boolean moved = baseX != this.baseX || surface != this.surface || baseZ != this.baseZ;
            if (layout != this.layout) {
                this.layout = layout;
                List<CloudPuffs.Puff> voxels = CloudPuffs.generate(layout);
                this.blobs = CloudMesher.blobs(voxels, CloudPuffs.seed(layout.cells()));
                this.region = CloudMesher.region(voxels);
                this.blocked = null;
            }
            long tick = level.getGameTime();
            if (this.blocked != null && !moved && tick == this.checkedTick) {
                return this.mesh;
            }
            this.checkedTick = tick;
            this.baseX = baseX;
            this.surface = surface;
            this.baseZ = baseZ;
            Set<Long> blocked = new HashSet<>();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (long cell : this.region) {
                pos.set(baseX + BlockPos.getX(cell), surface + BlockPos.getY(cell), baseZ + BlockPos.getZ(cell));
                BlockState block = level.getBlockState(pos);
                if (!block.isAir() && !block.getCollisionShape(level, pos).isEmpty()) {
                    blocked.add(cell);
                }
            }
            if (!blocked.equals(this.blocked)) {
                this.blocked = blocked;
                this.mesh = CloudMesher.build(this.blobs, blocked);
                this.rebuildVolume(blocked);
            }
            return this.mesh;
        }

        private void rebuildVolume(Set<Long> blocked) {
            this.close();
            if (this.mesh.field() == null) {
                return;
            }
            CloudVolume.Encoded encoded = CloudVolume.encode(this.mesh.field(), blocked);
            if (encoded.occupied()) {
                this.volume = CloudVolumeTexture.upload(encoded);
            }
        }

        @Override
        public void close() {
            if (this.volume != null) {
                this.volume.close();
                this.volume = null;
            }
        }
    }

    public static final class State extends EntityRenderState {
        CloudLayout layout = new CloudLayout(List.of());
        CloudMesher.Mesh mesh = CloudMesher.Mesh.EMPTY;
        CloudVolumeTexture volume;
        boolean cameraInside;
        boolean motion;
        float brightness = 1.0F;
        float storm;
        float formation;
        float offsetX;
        float offsetY;
        float offsetZ;
        final TetherOverlay overlay = new TetherOverlay();
    }
}
