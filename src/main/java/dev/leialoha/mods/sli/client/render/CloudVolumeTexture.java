package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
//? if >=26.4 {
/*import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
*///?} else {
import net.minecraft.client.renderer.texture.DynamicTexture;
//?}

final class CloudVolumeTexture implements AutoCloseable {
    private static final AtomicInteger IDS = new AtomicInteger();

    private final Identifier id;
    private final CloudVolume.Encoded volume;
    private final RenderType outside;
    private final RenderType inside;
    //? if >=26.4 {
    /*private final TextureResources resources;
    *///?}

    //? if >=26.4 {
    /*private CloudVolumeTexture(Identifier id, CloudVolume.Encoded volume, TextureResources resources) {
        this.resources = resources;
    *///?} else {
    private CloudVolumeTexture(Identifier id, CloudVolume.Encoded volume) {
    //?}
        this.id = id;
        this.volume = volume;
        this.outside = RenderType.create("sli_cloud_volume", renderSetup(id, false));
        this.inside = RenderType.create("sli_cloud_volume_inside", renderSetup(id, true));
    }

    private static RenderSetup renderSetup(Identifier texture, boolean inside) {
        //? if >=26.4 {
        /*return RenderSetup.builder(stage -> SliRenderPipelines.volume(inside, stage))
                .withTexture("Sampler0", texture, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                .createRenderSetup();
        *///?} else {
        return RenderSetup.builder(SliRenderPipelines.volume(inside))
                .withTexture("Sampler0", texture, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                .setOitPipelines(SliRenderPipelines.oitVolume(inside))
                .createRenderSetup();
        //?}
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
        //? if >=26.4 {
        /*TextureResources resources;
        try (image) {
            resources = TextureResources.from2dImage(id::toString, image, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        }
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
        return new CloudVolumeTexture(id, volume, resources);
        *///?} else {
        DynamicTexture texture = new DynamicTexture(id::toString, image);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return new CloudVolumeTexture(id, volume);
        //?}
    }

    GpuTextureView textureView() {
        //? if >=26.4 {
        /*return Minecraft.getInstance().getTextureManager().getTexture(this.id).textureView();
        *///?} else {
        return Minecraft.getInstance().getTextureManager().getTexture(this.id).getTextureView();
        //?}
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
        //? if >=26.4 {
        /*this.resources.close();
        *///?}
    }
}
