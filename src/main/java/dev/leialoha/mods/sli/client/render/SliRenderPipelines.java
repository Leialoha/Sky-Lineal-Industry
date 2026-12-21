package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

public final class SliRenderPipelines {
    private static final Identifier SHADER = SkyLinealIndustry.id("core/cloud_volume");

    private static final RenderPipeline.Snippet VOLUME_SNIPPET = RenderPipeline.builder()
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .buildSnippet();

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

    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(CLOUD_VOLUME);
        event.registerPipeline(CLOUD_VOLUME_INSIDE);
        event.registerOitPipelineSet(OIT_CLOUD_VOLUME);
        event.registerOitPipelineSet(OIT_CLOUD_VOLUME_INSIDE);
    }
}
