package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.compat.ShaderPacks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.PrepareRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fStack;
//? if >=26.4 {
/*import net.minecraft.client.renderer.RenderPassLayouts;
*///?}

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
final class AfterCloudsPass {
    private static final int INITIAL_CAPACITY = 262144;
    private static final List<Queued> CLOUDS = new ArrayList<>();
    private static final List<Queued> OVERLAYS = new ArrayList<>();
    private static final List<Prepared> PREPARED = new ArrayList<>();
    private static StagedVertexBuffer buffer;

    private AfterCloudsPass() {
    }

    static boolean active() {
        return !Minecraft.getInstance().gameRenderer.useImprovedTransparency() && !ShaderPacks.inUse();
    }

    static boolean takesOverlay() {
        return ShaderPacks.inUse() || !Minecraft.getInstance().gameRenderer.useImprovedTransparency();
    }

    static void cloud(RenderType type, PoseStack.Pose pose, SubmitNodeCollector.CustomGeometryRenderer renderer) {
        CLOUDS.add(new Queued(type, pose, renderer));
    }

    static void overlay(RenderType type, PoseStack.Pose pose, SubmitNodeCollector.CustomGeometryRenderer renderer) {
        OVERLAYS.add(new Queued(type, pose, renderer));
    }

    @SubscribeEvent
    static void onPrepareBuffers(PrepareRenderBuffersEvent event) {
        PREPARED.clear();
        if (ShaderPacks.inUse() || CLOUDS.isEmpty() && OVERLAYS.isEmpty()) {
            return;
        }
        stageAll();
    }

    private static void stageAll() {
        if (buffer == null) {
            buffer = new StagedVertexBuffer(() -> "sli after clouds", INITIAL_CAPACITY);
        }
        stage(CLOUDS);
        stage(OVERLAYS);
        CLOUDS.clear();
        OVERLAYS.clear();
        buffer.upload();
        for (Prepared prepared : PREPARED) {
            buffer.requestIndexCount(prepared.draw());
        }
    }

    private static void stage(List<Queued> queue) {
        for (Queued queued : queue) {
            RenderType type = queued.type();
            StagedVertexBuffer.Draw draw = buffer.appendDraw(type.format(), type.primitiveTopology(),
                    type.sortOnUpload() && type.primitiveTopology() == PrimitiveTopology.QUADS ? RenderSystem.getProjectionType().vertexSorting() : null);
            queued.renderer().render(queued.pose(), buffer.getVertexBuilder(draw));
            PREPARED.add(new Prepared(type.prepare(), draw));
        }
    }

    @SubscribeEvent
    static void onAfterWeather(RenderLevelStageEvent.AfterWeather event) {
        drawPrepared(event.getRenderPass());
    }

    private static void drawPrepared(RenderPass pass) {
        for (Prepared prepared : PREPARED) {
            StagedVertexBuffer.ExecuteInfo info = buffer.getExecuteInfo(prepared.draw());
            if (info != null) {
                prepared.type().drawFromBuffer(info, pass);
            }
        }
        PREPARED.clear();
    }

    @SubscribeEvent
    static void onLevelRendered(RenderLevelStageEvent.AfterLevel event) {
        try {
            if (ShaderPacks.inUse()) {
                CloudVolumeOverlay.drawQueued(event.getModelViewMatrix());
                if (!OVERLAYS.isEmpty()) {
                    drawLate(event);
                }
            }
        } finally {
            CLOUDS.clear();
            OVERLAYS.clear();
            PREPARED.clear();
            CloudVolumeOverlay.endFrame();
            if (buffer != null) {
                buffer.endFrame();
            }
        }
    }

    private static void drawLate(RenderLevelStageEvent.AfterLevel event) {
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        GpuBufferSlice projection = CloudVolumeOverlay.levelProjection();
        if (projection == null || target.getColorTextureView() == null || target.getDepthTextureView() == null) {
            return;
        }
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.set(event.getModelViewMatrix());
        try {
            stageAll();
        } finally {
            modelView.popMatrix();
        }
        RenderSystem.resizeAllAutoStorageIndexBuffers();
        GpuBufferSlice fog = RenderSystem.getShaderFog();
        GpuBufferSlice levelFog = CloudVolumeOverlay.levelFog();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, ProjectionType.PERSPECTIVE);
        if (levelFog != null) {
            RenderSystem.setShaderFog(levelFog);
        }
        //? if >=26.4 {
        /*try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "sli overlay", RenderPassLayouts.COLOR_DEPTH, target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
        *///?} else {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "sli overlay", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
        //?}
            drawPrepared(pass);
        } finally {
            RenderSystem.restoreProjectionMatrix();
            if (fog != null) {
                RenderSystem.setShaderFog(fog);
            }
        }
    }

    private record Queued(RenderType type, PoseStack.Pose pose, SubmitNodeCollector.CustomGeometryRenderer renderer) {
    }

    private record Prepared(PreparedRenderType type, StagedVertexBuffer.Draw draw) {
    }
}
