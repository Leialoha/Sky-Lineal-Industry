package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

final class CloudVolumeTexture implements AutoCloseable {
    private static final AtomicInteger IDS = new AtomicInteger();

    private final Identifier id;
    private final CloudVolume.Encoded volume;
    private final RenderType outside;
    private final RenderType inside;

    private CloudVolumeTexture(Identifier id, CloudVolume.Encoded volume) {
        this.id = id;
        this.volume = volume;
        this.outside = RenderType.create("sli_cloud_volume", RenderSetup.builder(SliRenderPipelines.CLOUD_VOLUME)
                .withTexture("Sampler0", id, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                .setOitPipelines(SliRenderPipelines.OIT_CLOUD_VOLUME)
                .createRenderSetup());
        this.inside = RenderType.create("sli_cloud_volume_inside", RenderSetup.builder(SliRenderPipelines.CLOUD_VOLUME_INSIDE)
                .withTexture("Sampler0", id, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                .setOitPipelines(SliRenderPipelines.OIT_CLOUD_VOLUME_INSIDE)
                .createRenderSetup());
    }

    static CloudVolumeTexture upload(CloudVolume.Encoded volume) {
        NativeImage image = new NativeImage(volume.width(), volume.height(), false);
        int[] pixels = volume.pixels();
        for (int y = 0; y < volume.height(); y++) {
            for (int x = 0; x < volume.width(); x++) {
                image.setPixelABGR(x, y, pixels[y * volume.width() + x]);
            }
        }
        Identifier id = SkyLinealIndustry.id("dynamic/cloud_volume_" + IDS.incrementAndGet());
        DynamicTexture texture = new DynamicTexture(id::toString, image);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return new CloudVolumeTexture(id, volume);
    }

    AbstractTexture texture() {
        return Minecraft.getInstance().getTextureManager().getTexture(this.id);
    }

    CloudVolume.Encoded volume() {
        return this.volume;
    }

    RenderType renderType(boolean cameraInside) {
        return cameraInside ? this.inside : this.outside;
    }

    @Override
    public void close() {
        Minecraft.getInstance().getTextureManager().release(this.id);
    }
}
