package dev.leialoha.mods.sli.web;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.island.IslandCapture;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public record CloudModel(List<BlockPos> puffs, List<BlockState> palette, IntList places, IntList states) {
    public static final int MAX_BLOCKS = 4096;
    private static final int MAX_PUFFS = CloudLayout.MAX_TOTAL_CELLS * 2;
    private static final int HALF = 128;
    private static final int ALL_SIDES = (1 << Direction.values().length) - 1;
    private static final Codec<IntList> INTS = Codec.INT_STREAM.xmap(stream -> new IntArrayList(stream.toArray()), IntList::intStream);

    public static final Codec<CloudModel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.listOf().fieldOf("puffs").forGetter(CloudModel::puffs),
            BlockState.CODEC.listOf().fieldOf("palette").forGetter(CloudModel::palette),
            INTS.fieldOf("places").forGetter(CloudModel::places),
            INTS.fieldOf("states").forGetter(CloudModel::states)
    ).apply(instance, CloudModel::new));

    public static final StreamCodec<ByteBuf, CloudModel> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PUFFS)), CloudModel::puffs,
            ByteBufCodecs.<BlockState>idMapper(Block::stateById, Block::getId).apply(ByteBufCodecs.list(MAX_BLOCKS)), CloudModel::palette,
            ints(ByteBufCodecs.INT), CloudModel::places,
            ints(ByteBufCodecs.VAR_INT), CloudModel::states,
            CloudModel::new);

    private static StreamCodec<ByteBuf, IntList> ints(StreamCodec<ByteBuf, Integer> each) {
        return each.apply(ByteBufCodecs.list(MAX_BLOCKS)).map(IntArrayList::new, list -> list);
    }

    public int count() {
        return Math.min(this.places.size(), this.states.size());
    }

    public BlockPos offset(int index) {
        int place = this.places.getInt(index);
        return new BlockPos((place & 0xFF) - HALF, (place >> 8 & 0xFF) - HALF, (place >> 16 & 0xFF) - HALF);
    }

    public boolean hidden(int index, Direction side) {
        return (this.places.getInt(index) >> 24 & 1 << side.ordinal()) != 0;
    }

    public BlockState state(int index) {
        return this.palette.get(Math.floorMod(this.states.getInt(index), this.palette.size()));
    }

    private static int pack(BlockPos offset, int hidden) {
        return offset.getX() + HALF | offset.getY() + HALF << 8 | offset.getZ() + HALF << 16 | hidden << 24;
    }

    private static boolean fits(BlockPos offset) {
        return Math.max(Math.abs(offset.getX()), Math.max(Math.abs(offset.getY()), Math.abs(offset.getZ()))) <= IslandCapture.MAX_DISTANCE;
    }

    public static CloudModel capture(ServerLevel level, CloudPlatformEntity main) {
        BlockPos anchor = main.anchor();
        int cell = (int) CloudLayout.CELL_SIZE;
        List<BlockPos> puffs = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (IslandCapture.Footprint footprint : CloudCondensers.footprints(main)) {
            BlockPos corner = footprint.anchor().subtract(anchor);
            for (CloudLayout.Cell at : footprint.layout().cells()) {
                if (puffs.size() < MAX_PUFFS) {
                    puffs.add(corner.offset(at.x() * cell, 0, at.z() * cell));
                }
            }
            seen.addAll(IslandCapture.seeds(footprint.layout(), footprint.anchor()));
        }
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        IntList places = new IntArrayList();
        IntList states = new IntArrayList();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(seen);
        int found = 0;
        while (!queue.isEmpty() && found < MAX_BLOCKS) {
            BlockPos pos = queue.poll();
            BlockPos offset = pos.subtract(anchor);
            if (!fits(offset) || !level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            found++;
            int hidden = 0;
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (level.isLoaded(next) && level.getBlockState(next).isSolidRender()) {
                    hidden |= 1 << side.ordinal();
                }
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
            if (hidden != ALL_SIDES) {
                places.add(pack(offset, hidden));
                states.add(palette.computeIfAbsent(state, key -> palette.size()).intValue());
            }
        }
        return new CloudModel(List.copyOf(puffs), List.copyOf(palette.keySet()), places, states);
    }
}
