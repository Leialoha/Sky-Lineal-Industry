package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.balloon.BalloonEntity;
import dev.leialoha.mods.sli.hook.SkyHooks;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class BalloonRenderer extends EntityRenderer<BalloonEntity, BalloonRenderer.State> {
    private static final Map<DyeColor, Identifier> TEXTURES = textures();
    private static final int UNTINTED = -1;
    private static final int STRING = 0xFFE4E0D8;
    private static final int OWN_STRING = 0x40E4E0D8;
    private static final int STRING_STEPS = 12;
    private static final double STRING_REACH = 4.0;
    private final ModelPart model = createModel().bakeRoot();

    public BalloonRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    private static Map<DyeColor, Identifier> textures() {
        Map<DyeColor, Identifier> textures = new EnumMap<>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            textures.put(color, SkyLinealIndustry.id("textures/entity/balloon/" + color.getSerializedName() + ".png"));
        }
        return textures;
    }

    private static LayerDefinition createModel() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("balloon", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, 3.0F, -4.0F, 8.0F, 7.0F, 8.0F)
                .texOffs(32, 0).addBox(-3.0F, 10.0F, -3.0F, 6.0F, 1.0F, 6.0F)
                .texOffs(32, 8).addBox(-3.0F, 2.0F, -3.0F, 6.0F, 1.0F, 6.0F)
                .texOffs(0, 16).addBox(-2.0F, 1.0F, -2.0F, 4.0F, 1.0F, 4.0F)
                .texOffs(16, 16).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 1.0F, 2.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(BalloonEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.0).expandTowards(0.0, -STRING_REACH, 0.0);
    }

    @Override
    public void extractRenderState(BalloonEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.texture = TEXTURES.get(entity.color());
        Player owner = entity.owner();
        Minecraft minecraft = Minecraft.getInstance();
        state.faded = owner != null && owner == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
        state.string = owner == null ? null
                : owner.getPosition(partialTicks).add(0.0, SkyHooks.HARNESS_HEIGHT, 0.0).subtract(entity.getPosition(partialTicks));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        RenderType type = RenderTypes.entityCutout(state.texture);
        collector.submitModelPart(this.model, poseStack, type, state.lightCoords, OverlayTexture.NO_OVERLAY, null, UNTINTED, state.outlineColor);
        Vec3 string = state.string;
        if (string != null) {
            float width = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
            int color = state.faded ? OWN_STRING : STRING;
            RenderType lines = state.faded ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.lines();
            collector.submitCustomGeometry(poseStack, lines, (pose, buffer) -> {
                for (int i = 0; i < STRING_STEPS; i++) {
                    Vec3 from = along(string, (double) i / STRING_STEPS);
                    Vec3 to = along(string, (double) (i + 1) / STRING_STEPS);
                    Vec3 normal = to.subtract(from).normalize();
                    for (Vec3 at : new Vec3[]{from, to}) {
                        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                                .setColor(color)
                                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z)
                                .setLineWidth(width);
                    }
                }
            });
        }
        super.submit(state, poseStack, collector, camera);
    }

    private static Vec3 along(Vec3 string, double t) {
        double hang = t * t;
        return new Vec3(string.x * hang, string.y * t, string.z * hang);
    }

    public static final class State extends EntityRenderState {
        Identifier texture = TEXTURES.get(DyeColor.WHITE);
        @Nullable Vec3 string;
        boolean faded;
    }
}
