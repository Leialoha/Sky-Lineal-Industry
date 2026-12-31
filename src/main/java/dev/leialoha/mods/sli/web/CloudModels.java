package dev.leialoha.mods.sli.web;

import com.mojang.serialization.Codec;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.List;
import java.util.UUID;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

public final class CloudModels extends SavedData {
    public static final Codec<CloudModels> CODEC = CloudModel.CODEC.xmap(CloudModels::new, CloudModels::model);
    private CloudModel model;
    private int revision = 1;

    private CloudModels() {
        this(new CloudModel(List.of(), List.of(), new IntArrayList(), new IntArrayList()));
    }

    private CloudModels(CloudModel model) {
        this.model = model;
    }

    private static SavedDataType<CloudModels> type(UUID owner) {
        return new SavedDataType<>(SkyLinealIndustry.id("cloud_model_" + owner), CloudModels::new, CODEC);
    }

    public static @Nullable CloudModels find(MinecraftServer server, UUID owner) {
        return server.getDataStorage().get(type(owner));
    }

    public static void update(MinecraftServer server, UUID owner, CloudModel model) {
        CloudModels saved = server.getDataStorage().computeIfAbsent(type(owner));
        if (!saved.model.equals(model)) {
            saved.model = model;
            saved.revision++;
            saved.setDirty();
        }
    }

    public CloudModel model() {
        return this.model;
    }

    public int revision() {
        return this.revision;
    }
}
