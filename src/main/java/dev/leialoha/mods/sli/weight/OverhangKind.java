package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import java.util.function.IntSupplier;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jspecify.annotations.Nullable;

public enum OverhangKind {
    DIRT(SliServerConfig::dirtStrength, () -> 0, () -> 0),
    PLANKS(SliServerConfig::plankStrength, SliServerConfig::plankHang, SliServerConfig::plankDrop),
    FOUNDATION(SliServerConfig::stoneStrength, SliServerConfig::stoneHang, SliServerConfig::stoneDrop),
    METAL(SliServerConfig::metalStrength, SliServerConfig::metalHang, SliServerConfig::metalDrop),
    LOG(SliServerConfig::logStrength, SliServerConfig::logHang, SliServerConfig::logDrop),
    FRAME(SliServerConfig::fenceStrength, SliServerConfig::fenceHang, SliServerConfig::fenceDrop),
    STAIRS(SliServerConfig::stoneStrength, () -> 0, () -> 0),
    SLAB(SliServerConfig::slabStrength, () -> 0, () -> 0),
    TRAPDOOR(SliServerConfig::slabStrength, () -> 0, () -> 0),
    CHAIN(() -> 0, SliServerConfig::chainHang, SliServerConfig::chainDrop);

    public static final TagKey<Block> FOUNDATIONS = TagKey.create(Registries.BLOCK, SkyLinealIndustry.id("foundation"));
    public static final TagKey<Block> DIRTS = TagKey.create(Registries.BLOCK, SkyLinealIndustry.id("overhang_dirt"));
    public static final TagKey<Block> PLANK_BLOCKS = TagKey.create(Registries.BLOCK, SkyLinealIndustry.id("overhang_planks"));
    public static final TagKey<Block> METALS = TagKey.create(Registries.BLOCK, SkyLinealIndustry.id("overhang_metals"));
    public static final TagKey<Block> FRAMES = TagKey.create(Registries.BLOCK, SkyLinealIndustry.id("overhang_frames"));
    public static final TagKey<Block> CHAINS = TagKey.create(Registries.BLOCK, SkyLinealIndustry.id("hanging_chains"));

    private final IntSupplier strength;
    private final IntSupplier hang;
    private final IntSupplier drop;

    OverhangKind(IntSupplier strength, IntSupplier hang, IntSupplier drop) {
        this.strength = strength;
        this.hang = hang;
        this.drop = drop;
    }

    public int strength() {
        return this.strength.getAsInt();
    }

    int strength(boolean alongGrain) {
        return this == LOG && !alongGrain ? PLANKS.strength() : this.strength();
    }

    static int joint(OverhangKind from, boolean fromAlong, OverhangKind to, boolean toAlong) {
        return Math.min(from.strength(fromAlong), to.strength(toAlong));
    }

    static int joint(OverhangKind from, BlockState fromState, OverhangKind to, BlockState toState, Direction side) {
        return joint(from, alongGrain(from, fromState, side), to, alongGrain(to, toState, side));
    }

    private static boolean alongGrain(OverhangKind kind, BlockState state, Direction side) {
        return kind == LOG && state.getValue(RotatedPillarBlock.AXIS) == side.getAxis();
    }

    private boolean full() {
        return switch (this) {
            case DIRT, PLANKS, FOUNDATION, METAL, LOG -> true;
            default -> false;
        };
    }

    public int hang() {
        return this.hang.getAsInt();
    }

    public int drop() {
        return this.drop.getAsInt();
    }

    public static @Nullable OverhangKind of(BlockState state) {
        if (state.isAir()) {
            return null;
        }
        if (state.is(FOUNDATIONS)) {
            return FOUNDATION;
        }
        if (state.is(PLANK_BLOCKS)) {
            return PLANKS;
        }
        if (state.is(METALS)) {
            return METAL;
        }
        if (state.is(DIRTS)) {
            return DIRT;
        }
        if (state.is(BlockTags.LOGS)) {
            return state.hasProperty(RotatedPillarBlock.AXIS) ? LOG : null;
        }
        if (state.is(FRAMES)) {
            return FRAME;
        }
        if (state.is(CHAINS)) {
            return !state.hasProperty(RotatedPillarBlock.AXIS) || upright(state) ? CHAIN : null;
        }
        if (state.is(BlockTags.SLABS)) {
            return state.hasProperty(SlabBlock.TYPE) && state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE ? SLAB : null;
        }
        if (state.is(BlockTags.TRAPDOORS)) {
            return state.hasProperty(TrapDoorBlock.FACING) ? TRAPDOOR : null;
        }
        return state.is(BlockTags.STAIRS) && state.hasProperty(StairBlock.FACING) && state.hasProperty(StairBlock.HALF) ? STAIRS : null;
    }

    private static boolean upright(BlockState state) {
        return state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y;
    }

    public static @Nullable Direction bracketBack(BlockState state) {
        return bracketBack(of(state), state);
    }

    static @Nullable Direction bracketBack(@Nullable OverhangKind kind, BlockState state) {
        if (kind == STAIRS) {
            return state.getValue(StairBlock.FACING);
        }
        return kind == TRAPDOOR ? state.getValue(TrapDoorBlock.FACING).getOpposite() : null;
    }

    public static boolean hangs(BlockState state, BlockState above) {
        return hangs(of(state), state, of(above));
    }

    static boolean hangs(@Nullable OverhangKind kind, BlockState state, @Nullable OverhangKind above) {
        return kind != null && kind == above && (kind != LOG || upright(state));
    }

    static boolean joins(OverhangKind from, BlockState fromState, OverhangKind to, BlockState toState, Direction side) {
        if (from.full() && (to.full() || to == FRAME || to == SLAB) || to.full() && (from == FRAME || from == SLAB)) {
            return true;
        }
        if (from != to) {
            return false;
        }
        return switch (from) {
            case FRAME -> true;
            case SLAB -> fromState.getValue(SlabBlock.TYPE) == toState.getValue(SlabBlock.TYPE);
            case STAIRS -> fromState.getValue(StairBlock.FACING) == toState.getValue(StairBlock.FACING)
                    && fromState.getValue(StairBlock.HALF) == toState.getValue(StairBlock.HALF)
                    && fromState.getValue(StairBlock.FACING).getAxis() != side.getAxis();
            default -> false;
        };
    }
}
