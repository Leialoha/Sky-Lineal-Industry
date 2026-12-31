package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.compat.ShaderPacks;
import dev.leialoha.mods.sli.web.CloudModelPayload;
import dev.leialoha.mods.sli.web.Strand;
import dev.leialoha.mods.sli.web.WebAim;
import dev.leialoha.mods.sli.web.WebView;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class WebRenderer {
    private static final Identifier PUFF = SkyLinealIndustry.id("textures/environment/web_cloud.png");
    private static final int WIND = 0xEAF8FF;
    private static final int AIMED_WIND = 0xA8E8FF;
    private static final int WISPS = 4;
    private static final int STEPS = 36;
    private static final double START = 1.8;
    private static final double START_DROP = 0.9;
    private static final double BEYOND = 7.0;
    private static final float WISP_RADIUS = 0.28F;
    private static final float LINE_WIDTH = 2.2F;
    private static final float AIMED_SCALE = 1.25F;
    private static final double NAME_HEIGHT = 0.95;
    private static final float NAME_SCALE = 1.7F;
    private static final float TILT = 28.0F;
    private static final double GROW_TICKS = 12.0;
    private static final Map<UUID, Kept> MINIATURES = new HashMap<>();
    private static double shownSince;
    private static boolean shown;

    private WebRenderer() {
    }

    private record Kept(CloudModelPayload payload, CloudMiniature miniature) {
    }

    @SubscribeEvent
    static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        List<Strand> strands = WebView.strands();
        if (player == null || strands.isEmpty()) {
            shown = false;
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = player.tickCount + partial;
        if (!shown || time < shownSince) {
            shown = true;
            shownSince = time;
        }
        float grown = Mth.smoothstep((float) Math.clamp((time - shownSince) / GROW_TICKS, 0.0, 1.0));
        CameraRenderState camera = event.getLevelRenderState().cameraRenderState;
        Vec3 eye = player.getEyePosition(partial).subtract(camera.pos);
        Strand aimed = WebAim.aimed(strands, player.getViewVector(partial)).orElse(null);
        List<Vec3> places = WebAim.place(strands);
        for (int i = 0; i < strands.size(); i++) {
            submit(event.getSubmitNodeCollector(), event.getPoseStack(), camera, eye, strands.get(i), places.get(i), strands.get(i) == aimed, grown, time);
        }
    }

    private static void submit(SubmitNodeCollector collector, PoseStack poseStack, CameraRenderState camera, Vec3 eye, Strand strand, Vec3 direction, boolean aimed, float grown, double time) {
        if (grown <= 0.0F) {
            return;
        }
        Vec3 flat = Vec3.directionFromRotation(0.0F, strand.yaw());
        Vec3 from = flat.scale(START).add(0.0, -START_DROP, 0.0);
        Vec3 at = direction.scale(WebAim.DISTANCE * grown).add(0.0, Math.sin(time * 0.05 + strand.yaw()) * 0.08, 0.0);
        Vec3 to = at.add(flat.scale(BEYOND * grown));
        poseStack.pushPose();
        poseStack.translate(eye.x, eye.y, eye.z);
        wind(collector, poseStack, from, at, to, aimed ? AIMED_WIND : WIND, (aimed ? 1.0F : 0.6F) * grown, time);
        poseStack.translate(at.x, at.y, at.z);
        CloudMiniature miniature = miniature(strand);
        double top = 0.0;
        if (miniature != null) {
            poseStack.pushPose();
            float scale = grown * (aimed ? AIMED_SCALE : 1.0F);
            poseStack.scale(scale, scale, scale);
            poseStack.rotateDegrees(Axis.YP, -strand.yaw());
            poseStack.rotateDegrees(Axis.XP, -TILT);
            poseStack.rotateDegrees(Axis.YP, strand.yaw());
            top = miniature.top() * scale;
            miniature.pose(poseStack);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(PUFF), miniature::drawPuffs);
            if (miniature.hasBlocks()) {
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS), miniature::drawBlocks);
            }
            poseStack.popPose();
        }
        Component name = switch (strand.kind()) {
            case CLOUD -> Component.literal(strand.name());
            case HOME -> Component.translatable("sli.web.home");
            case SPOT -> Component.translatable("sli.web.spot");
        };
        poseStack.translate(0.0, top + NAME_HEIGHT, 0.0);
        poseStack.scale(NAME_SCALE, NAME_SCALE, NAME_SCALE);
        collector.submitNameTag(poseStack, new Vec3(0.0, -0.5, 0.0), 0, aimed ? name.copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD) : name, false, LightCoordsUtil.FULL_BRIGHT, camera);
        poseStack.popPose();
    }

    private static @Nullable CloudMiniature miniature(Strand strand) {
        CloudModelPayload payload = strand.revision() == 0 ? null : WebView.model(strand.owner());
        if (payload == null) {
            return null;
        }
        Kept kept = MINIATURES.get(strand.owner());
        if (kept == null || kept.payload != payload || kept.miniature.bakedWith != Minecraft.getInstance().getModelManager().getBlockStateModelSet()) {
            kept = new Kept(payload, new CloudMiniature(payload.model()));
            MINIATURES.put(strand.owner(), kept);
        }
        return kept.miniature;
    }

    private static void wind(SubmitNodeCollector collector, PoseStack poseStack, Vec3 from, Vec3 at, Vec3 to, int color, float strength, double time) {
        SubmitNodeCollector.CustomGeometryRenderer renderer = (pose, buffer) -> {
            for (int wisp = 0; wisp < WISPS; wisp++) {
                Vec3 last = point(from, at, to, 0.0F, wisp, time);
                for (int step = 1; step <= STEPS; step++) {
                    float t = (float) step / STEPS;
                    Vec3 next = point(from, at, to, t, wisp, time);
                    line(pose, buffer, last, alpha(t - 1.0F / STEPS, wisp, strength, time), next, alpha(t, wisp, strength, time), color);
                    last = next;
                }
            }
        };
        RenderType type = RenderTypes.linesTranslucentNoDepthWrite();
        if (AfterCloudsPass.takesOverlay()) {
            AfterCloudsPass.overlay(type, poseStack.last().copy(), renderer);
        } else {
            collector.order(CloudOutline.AFTER_CLOUDS).submitCustomGeometry(poseStack, type, renderer);
        }
    }

    private static Vec3 point(Vec3 from, Vec3 at, Vec3 to, float t, int wisp, double time) {
        Vec3 below = at.add(0.0, -0.5, 0.0);
        Vec3 bend = new Vec3(below.x, from.y, below.z).lerp(from, 0.35);
        double rest = 1.0 - t;
        Vec3 path = t < 0.7F ? curve(from, bend, below, t / 0.7) : below.lerp(to, (t - 0.7) / 0.3);
        double turn = t * 9.0 - time * 0.12 + wisp * Mth.TWO_PI / WISPS;
        double radius = WISP_RADIUS * Math.sin(Math.PI * Math.min(1.0, t * 1.1)) * (0.6 + 0.4 * rest);
        Vec3 along = at.subtract(from).normalize();
        Vec3 side = along.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = side.cross(along);
        return path.add(side.scale(Math.cos(turn) * radius)).add(up.scale(Math.sin(turn) * radius));
    }

    private static Vec3 curve(Vec3 from, Vec3 bend, Vec3 to, double t) {
        return from.lerp(bend, t).lerp(bend.lerp(to, t), t);
    }

    private static float alpha(float t, int wisp, float strength, double time) {
        float ends = Math.min(1.0F, Math.min(t * 5.0F, (1.0F - t) * 3.5F));
        float gust = 0.55F + 0.45F * (float) Math.sin(t * 14.0 - time * 0.22 + wisp * 1.7);
        return Math.clamp(ends * gust * strength, 0.0F, 1.0F);
    }

    private static void line(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, float alphaA, Vec3 b, float alphaB, int color) {
        Vec3 normal = b.subtract(a).normalize();
        float width = Minecraft.getInstance().getWindow().getAppropriateLineWidth() * (ShaderPacks.inUse() ? LINE_WIDTH * 1.5F : LINE_WIDTH);
        buffer.addVertex(pose, (float) a.x, (float) a.y, (float) a.z).setColor(ARGB.color(alphaA, color))
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z).setLineWidth(width);
        buffer.addVertex(pose, (float) b.x, (float) b.y, (float) b.z).setColor(ARGB.color(alphaB, color))
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z).setLineWidth(width);
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        WebView.clear();
        MINIATURES.clear();
        shown = false;
    }
}
