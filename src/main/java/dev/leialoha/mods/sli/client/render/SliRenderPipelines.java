package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
//? if >=26.4 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.jspecify.annotations.Nullable;
*///?} else {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
//?}

public final class SliRenderPipelines {
    private static final Identifier SHADER = SkyLinealIndustry.id("core/cloud_volume");

    private static final RenderPipeline.Snippet VOLUME_SNIPPET = RenderPipeline.builder()
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .buildSnippet();

    //? if >=26.4 {
    /*private static final Identifier VOLUME_ID = SkyLinealIndustry.id("cloud_volume");

    private SliRenderPipelines() {
    }

    static RenderPipeline volume(boolean inside) {
        return volume(inside, null);
    }

    static RenderPipeline volume(boolean inside, @Nullable OitStage stage) {
        return RenderPipelines.dynamicPipeline(new VolumeParameters(inside, stage), VOLUME_ID, parameters -> RenderPipelines.finishDynamicPipeline(
                RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET, VOLUME_SNIPPET).withCull(!inside),
                VOLUME_ID,
                true,
                stage,
                builder -> builder.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                        .withDepthStencilState(new DepthStencilState(inside ? CompareOp.ALWAYS_PASS : CompareOp.GREATER_THAN_OR_EQUAL, false)),
                null,
                null,
                null,
                inside ? "inside" : null));
    }

    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerDynamicPipelines((registrar, context) -> {
            registrar.registerOit(stage -> volume(false, stage));
            registrar.registerOit(stage -> volume(true, stage));
        });
    }

    private record VolumeParameters(boolean inside, @Nullable OitStage stage) {
    }
    *///?} else {
    public static final RenderPipeline CLOUD_VOLUME = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET, VOLUME_SNIPPET)
            .withLocation(SkyLinealIndustry.id("pipeline/cloud_volume"))
            .withCull(true)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();

    public static final RenderPipeline CLOUD_VOLUME_INSIDE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET, VOLUME_SNIPPET)
            .withLocation(SkyLinealIndustry.id("pipeline/cloud_volume_inside"))
            .withCull(false)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .build();

    public static final OitPipelineSet OIT_CLOUD_VOLUME = OitPipelineSet.builder(
                    SkyLinealIndustry.id("cloud_volume"),
                    RenderPipeline.builder(VOLUME_SNIPPET)
                            .withCull(true)
                            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                            .withBindGroupLayout(BindGroupLayouts.FOG))
            .build();

    public static final OitPipelineSet OIT_CLOUD_VOLUME_INSIDE = OitPipelineSet.builder(
                    SkyLinealIndustry.id("cloud_volume_inside"),
                    RenderPipeline.builder(VOLUME_SNIPPET)
                            .withCull(false)
                            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                            .withBindGroupLayout(BindGroupLayouts.FOG))
            .build();

    private SliRenderPipelines() {
    }

    static RenderPipeline volume(boolean inside) {
        return inside ? CLOUD_VOLUME_INSIDE : CLOUD_VOLUME;
    }

    static OitPipelineSet oitVolume(boolean inside) {
        return inside ? OIT_CLOUD_VOLUME_INSIDE : OIT_CLOUD_VOLUME;
    }

    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(CLOUD_VOLUME);
        event.registerPipeline(CLOUD_VOLUME_INSIDE);
        event.registerOitPipelineSet(OIT_CLOUD_VOLUME);
        event.registerOitPipelineSet(OIT_CLOUD_VOLUME_INSIDE);
    }
    //?}
}
