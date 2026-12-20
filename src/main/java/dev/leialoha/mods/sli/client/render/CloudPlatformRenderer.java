package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4fc;

public final class CloudPlatformRenderer extends EntityRenderer<CloudPlatformEntity, CloudPlatformRenderer.State> {
    private static final float RED = 1.0F;
    private static final float GREEN = 1.0F;
    private static final float BLUE = 1.0F;
    private static final float TOP_ALPHA = 0.55F;
    private static final float SIDE_ALPHA = 0.35F;
    private static final float BOTTOM_ALPHA = 0.25F;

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
    }

    @Override
    protected AABB getBoundingBoxForCulling(CloudPlatformEntity entity, float partialTicks) {
        return entity.layoutBounds();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        List<CloudLayout.Cell> cells = state.layout.cells();
        if (!cells.isEmpty()) {
            collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
                Matrix4fc matrix = pose.pose();
                float half = CloudLayout.CELL_SIZE / 2.0F;
                for (CloudLayout.Cell cell : cells) {
                    float cx = (float) state.layout.centerX(cell);
                    float cz = (float) state.layout.centerZ(cell);
                    box(buffer, matrix, cx - half, 0.0F, cz - half, cx + half, CloudLayout.THICKNESS, cz + half);
                }
            });
        }
        super.submit(state, poseStack, collector, camera);
    }

    private static void box(VertexConsumer buffer, Matrix4fc m, float x0, float y0, float z0, float x1, float y1, float z1) {
        quad(buffer, m, TOP_ALPHA, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(buffer, m, BOTTOM_ALPHA, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(buffer, m, SIDE_ALPHA, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(buffer, m, SIDE_ALPHA, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1);
        quad(buffer, m, SIDE_ALPHA, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0);
        quad(buffer, m, SIDE_ALPHA, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    private static void quad(VertexConsumer buffer, Matrix4fc m, float alpha,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        buffer.addVertex(m, ax, ay, az).setColor(RED, GREEN, BLUE, alpha);
        buffer.addVertex(m, bx, by, bz).setColor(RED, GREEN, BLUE, alpha);
        buffer.addVertex(m, cx, cy, cz).setColor(RED, GREEN, BLUE, alpha);
        buffer.addVertex(m, dx, dy, dz).setColor(RED, GREEN, BLUE, alpha);
    }

    public static final class State extends EntityRenderState {
        CloudLayout layout = new CloudLayout(List.of());
    }
}
