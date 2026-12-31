package dev.leialoha.mods.sli.island;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.machine.SkyMachineBlock;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.wind.BreezeTransformerBlock;
import dev.leialoha.mods.sli.wind.BreezeTransformerItem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;

public final class Islands {
    private static final int REMOVE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE
            | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
    private static final int RESTORE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;

    private Islands() {
    }

    public static Path file(MinecraftServer server, UUID owner) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(SkyLinealIndustry.MOD_ID).resolve("islands").resolve(owner + ".nbt");
    }

    public static boolean hasSaved(MinecraftServer server, UUID owner) {
        return Files.isRegularFile(file(server, owner));
    }

    public static SavedIsland snapshot(ServerLevel level, CloudLayout layout, BlockPos anchor, List<BlockPos> blocks) {
        List<SavedIsland.Entry> entries = new ArrayList<>(blocks.size());
        for (BlockPos pos : blocks) {
            entries.add(entry(level, anchor, pos));
        }
        return new SavedIsland(layout, entries);
    }

    public static SavedIsland.Entry entry(ServerLevel level, BlockPos anchor, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        CompoundTag data = blockEntity == null ? null : blockEntity.saveWithFullMetadata(level.registryAccess());
        return new SavedIsland.Entry(pos.subtract(anchor), level.getBlockState(pos), data);
    }

    public static void save(MinecraftServer server, UUID owner, SavedIsland island) throws IOException {
        Path target = file(server, owner);
        Files.createDirectories(target.getParent());
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        NbtIo.writeCompressed(island.write(), temporary);
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public static Optional<SavedIsland> load(ServerLevel level, UUID owner) throws IOException {
        Path source = file(level.getServer(), owner);
        if (!Files.isRegularFile(source)) {
            return Optional.empty();
        }
        CompoundTag root = NbtIo.readCompressed(source, NbtAccounter.unlimitedHeap());
        return Optional.of(SavedIsland.read(root, level.holderLookup(Registries.BLOCK)));
    }

    public static void forget(MinecraftServer server, UUID owner) throws IOException {
        Files.deleteIfExists(file(server, owner));
    }

    public static void removeOne(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        removeQuietly(level, pos);
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(state));
    }

    public static void removeQuietly(ServerLevel level, BlockPos pos) {
        level.removeBlockEntity(pos);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), REMOVE_FLAGS);
    }

    public static Optional<BlockPos> firstObstruction(ServerLevel level, SavedIsland island, BlockPos anchor) {
        for (SavedIsland.Entry entry : island.blocks()) {
            BlockPos pos = anchor.offset(entry.offset());
            if (!level.isInsideBuildHeight(pos) || !level.getBlockState(pos).isAir()) {
                return Optional.of(pos);
            }
        }
        return Optional.empty();
    }

    public static void restoreOne(ServerLevel level, SavedIsland.Entry entry, BlockPos pos) {
        restoreQuietly(level, entry, pos);
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(entry.state()));
    }

    public static void restoreQuietly(ServerLevel level, SavedIsland.Entry entry, BlockPos pos) {
        level.setBlock(pos, entry.state(), RESTORE_FLAGS);
        if (entry.blockEntity() != null) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity != null) {
                try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(blockEntity.problemPath(), SkyLinealIndustry.LOGGER)) {
                    blockEntity.loadWithComponents(TagValueInput.create(reporter, level.registryAccess(), entry.blockEntity()));
                }
                blockEntity.setChanged();
                level.sendBlockUpdated(pos, entry.state(), entry.state(), Block.UPDATE_CLIENTS);
            }
        }
    }

    public static void dropAsItem(ServerLevel level, SavedIsland.Entry entry, BlockPos pos) {
        ItemStack stack = entry.state().getBlock() instanceof BreezeTransformerBlock
                ? BreezeTransformerItem.stack(entry.state().getValue(SkyMachineBlock.RUNNING))
                : new ItemStack(entry.state().getBlock());
        if (stack.isEmpty()) {
            return;
        }
        if (entry.blockEntity() != null) {
            BlockEntity blockEntity = BlockEntity.loadStatic(pos, entry.state(), entry.blockEntity(), level.registryAccess());
            if (blockEntity != null) {
                stack.applyComponents(blockEntity.collectComponents());
            }
        }
        Block.popResource(level, pos, stack);
    }
}
