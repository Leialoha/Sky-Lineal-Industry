package dev.leialoha.mods.sli.island;

import dev.leialoha.mods.sli.platform.CloudLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public record SavedIsland(CloudLayout layout, List<Entry> blocks, int grown, int density) {
    public static final int FORMAT = 1;

    public SavedIsland {
        blocks = List.copyOf(blocks);
        grown = Math.max(0, grown);
        density = Math.max(0, density);
    }

    public SavedIsland(CloudLayout layout, List<Entry> blocks) {
        this(layout, blocks, 0, 0);
    }

    public SavedIsland withGrowth(int grown, int density) {
        return new SavedIsland(this.layout, this.blocks, grown, density);
    }

    public CompoundTag write() {
        CompoundTag root = new CompoundTag();
        root.putInt("format", FORMAT);
        if (this.grown > 0) {
            root.putInt("grown", this.grown);
        }
        if (this.density > 0) {
            root.putInt("density", this.density);
        }
        CloudLayout.CODEC.encodeStart(NbtOps.INSTANCE, this.layout).ifSuccess(layout -> root.put("layout", layout));
        Map<BlockState, Integer> indices = new LinkedHashMap<>();
        ListTag palette = new ListTag();
        ListTag entries = new ListTag();
        for (Entry entry : this.blocks) {
            int index = indices.computeIfAbsent(entry.state(), state -> {
                palette.add(NbtUtils.writeBlockState(state));
                return palette.size() - 1;
            });
            CompoundTag block = new CompoundTag();
            block.put("pos", new IntArrayTag(new int[]{entry.offset().getX(), entry.offset().getY(), entry.offset().getZ()}));
            block.putInt("state", index);
            if (entry.blockEntity() != null) {
                block.put("block_entity", entry.blockEntity());
            }
            entries.add(block);
        }
        root.put("palette", palette);
        root.put("blocks", entries);
        return root;
    }

    public static SavedIsland read(CompoundTag root, HolderGetter<Block> blocks) {
        int format = root.getIntOr("format", 0);
        if (format != FORMAT) {
            throw new IllegalArgumentException("Unsupported island format " + format);
        }
        CloudLayout layout = root.get("layout") == null
                ? new CloudLayout(List.of())
                : CloudLayout.CODEC.parse(NbtOps.INSTANCE, root.get("layout")).getOrThrow(IllegalArgumentException::new);
        List<BlockState> palette = new ArrayList<>();
        for (Tag state : root.getListOrEmpty("palette")) {
            palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) state));
        }
        List<Entry> entries = new ArrayList<>();
        for (Tag tag : root.getListOrEmpty("blocks")) {
            CompoundTag block = (CompoundTag) tag;
            int[] pos = block.getIntArray("pos").orElseThrow(() -> new IllegalArgumentException("Island block without a position"));
            int index = block.getIntOr("state", -1);
            if (pos.length != 3 || index < 0 || index >= palette.size()) {
                throw new IllegalArgumentException("Malformed island block " + block);
            }
            Optional<CompoundTag> blockEntity = block.getCompound("block_entity");
            entries.add(new Entry(new BlockPos(pos[0], pos[1], pos[2]), palette.get(index), blockEntity.orElse(null)));
        }
        return new SavedIsland(layout, entries, root.getIntOr("grown", 0), root.getIntOr("density", 0));
    }

    public record Entry(BlockPos offset, BlockState state, @Nullable CompoundTag blockEntity) {
    }
}
