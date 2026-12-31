package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.hook.SkyHookBlock;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.platform.CloudGround;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

final class Structure {
    static final int MAX_BLOCKS = 16384;
    private static final int DENSITY_STRENGTH = 16;
    private static final Direction[] SIDES = Direction.values();
    private static final Direction[] LEVEL_SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    final LoadPaths paths = new LoadPaths();
    private final List<Cell> cells = new ArrayList<>();
    private final Scan scan;
    private boolean uncertain;

    private Structure(Scan scan) {
        this.scan = scan;
    }

    boolean uncertain() {
        return this.uncertain;
    }

    int size() {
        return this.cells.size();
    }

    BlockPos pos(int index) {
        return this.cells.get(index).pos;
    }

    private enum Role {
        EMPTY,
        UNKNOWN,
        GROUND,
        HANGING
    }

    private static final class Cell {
        final BlockPos pos;
        final BlockState state;
        final @Nullable OverhangKind kind;
        final @Nullable Cell[] beside = new Cell[SIDES.length];
        @Nullable Role role;
        @Nullable Structure owner;
        int index;

        Cell(BlockPos pos, BlockState state, @Nullable OverhangKind kind, @Nullable Role role) {
            this.pos = pos;
            this.state = state;
            this.kind = kind;
            this.role = role;
        }

        boolean holds() {
            return this.role == Role.GROUND || this.role == Role.HANGING;
        }
    }

    static final class Scan {
        private final ServerLevel level;
        private final List<CloudPlatformEntity> clouds;
        private final int skyHeight = SliServerConfig.skyHeight();
        private final int maxReach = SliServerConfig.maxReach();
        private final @Nullable BlockPos planned;
        private final @Nullable BlockState plannedState;
        private final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>();
        private final Reference2ObjectOpenHashMap<BlockState, OverhangKind> kinds = new Reference2ObjectOpenHashMap<>();
        private @Nullable LevelChunk chunk;
        private int hanging;

        Scan(ServerLevel level) {
            this(level, null, null);
        }

        Scan(ServerLevel level, @Nullable BlockPos planned, @Nullable BlockState plannedState) {
            this.level = level;
            this.planned = planned;
            this.plannedState = plannedState;
            this.clouds = CloudPlatforms.all(level);
        }

        int scanned() {
            return this.cells.size();
        }

        int hanging() {
            return this.hanging;
        }

        private @Nullable LevelChunk chunk(BlockPos pos) {
            int x = SectionPos.blockToSectionCoord(pos.getX());
            int z = SectionPos.blockToSectionCoord(pos.getZ());
            if (this.chunk == null || this.chunk.getPos().x() != x || this.chunk.getPos().z() != z) {
                this.chunk = this.level.getChunkSource().getChunkNow(x, z);
            }
            return this.chunk;
        }

        private @Nullable OverhangKind kind(BlockState state) {
            if (this.kinds.containsKey(state)) {
                return this.kinds.get(state);
            }
            OverhangKind kind = OverhangKind.of(state);
            this.kinds.put(state, kind);
            return kind;
        }

        private Cell cell(BlockPos pos) {
            long key = pos.asLong();
            Cell cell = this.cells.get(key);
            if (cell == null) {
                cell = this.read(pos.immutable());
                this.cells.put(key, cell);
            }
            return cell;
        }

        private Cell beside(Cell cell, Direction side) {
            Cell beside = cell.beside[side.ordinal()];
            if (beside == null) {
                beside = this.cell(cell.pos.relative(side));
                cell.beside[side.ordinal()] = beside;
                beside.beside[side.getOpposite().ordinal()] = cell;
            }
            return beside;
        }

        private BlockState state(LevelChunk chunk, BlockPos pos) {
            return pos.equals(this.planned) ? this.plannedState : chunk.getBlockState(pos);
        }

        private Cell read(BlockPos pos) {
            LevelChunk chunk = this.chunk(pos);
            if (chunk == null || IslandJobs.holds(this.level, pos)) {
                return new Cell(pos, Blocks.AIR.defaultBlockState(), null, Role.UNKNOWN);
            }
            BlockState state = this.state(chunk, pos);
            if (state.isAir() || state.getBlock() instanceof SkyHookBlock) {
                return new Cell(pos, state, null, Role.EMPTY);
            }
            OverhangKind kind = this.kind(state);
            boolean fixed = CloudGravity.isFixed(state);
            if (!fixed && kind == null && !state.is(Blocks.SCAFFOLDING) && state.getCollisionShape(this.level, pos).isEmpty()) {
                return new Cell(pos, state, null, Role.EMPTY);
            }
            boolean grounded = fixed || pos.getY() < this.skyHeight || this.carried(pos) || !this.nearCloud(pos);
            return new Cell(pos, state, kind, grounded ? Role.GROUND : null);
        }

        private Cell settle(Cell cell) {
            if (cell.role != null) {
                return cell;
            }
            Deque<Cell> column = new ArrayDeque<>();
            Cell cursor = cell;
            while (cursor.role == null) {
                column.push(cursor);
                cursor = this.beside(cursor, Direction.DOWN);
            }
            Role role = cursor.role;
            while (!column.isEmpty()) {
                Cell above = column.pop();
                if (role == Role.EMPTY) {
                    role = above.state.is(Blocks.SCAFFOLDING) ? Role.GROUND : Role.HANGING;
                }
                above.role = role;
            }
            return cell;
        }

        private boolean collides(Cell cell) {
            return !cell.state.getCollisionShape(this.level, cell.pos).isEmpty();
        }

        private boolean carried(BlockPos pos) {
            for (CloudPlatformEntity cloud : this.clouds) {
                if (CloudGround.carries(cloud, pos)) {
                    return true;
                }
            }
            return false;
        }

        private boolean nearCloud(BlockPos pos) {
            AABB area = new AABB(pos).inflate(CloudLayout.MAX_REACH);
            for (CloudPlatformEntity cloud : this.clouds) {
                if (cloud.getBoundingBox().intersects(area)) {
                    return true;
                }
            }
            return false;
        }

        private int bonus(BlockPos support) {
            return DENSITY_STRENGTH * CloudGround.density(this.clouds, CloudGravity.columnBase(this.level, support));
        }

        void around(BlockPos changed, List<Structure> found) {
            this.collectBlock(changed, found);
            for (Direction side : SIDES) {
                this.collectBlock(changed.relative(side), found);
            }
        }

        private void collectBlock(BlockPos pos, List<Structure> found) {
            LevelChunk chunk = this.chunk(pos);
            if (chunk != null) {
                BlockState state = this.state(chunk, pos);
                if (!state.isAir() && !CloudGravity.isFixed(state)) {
                    this.collect(pos, found);
                }
            }
        }

        void collect(BlockPos start, List<Structure> found) {
            Cell cell = this.settle(this.cell(start));
            if (cell.owner == null && cell.role == Role.HANGING) {
                Structure structure = new Structure(this);
                structure.gather(cell);
                this.hanging += structure.size();
                found.add(structure);
            }
        }
    }

    private void gather(Cell start) {
        this.include(start);
        for (int i = 0; i < this.cells.size(); i++) {
            if (this.cells.size() > MAX_BLOCKS) {
                this.uncertain = true;
                return;
            }
            Cell cell = this.cells.get(i);
            for (Direction side : SIDES) {
                Cell beside = this.scan.settle(this.scan.beside(cell, side));
                this.uncertain |= beside.role == Role.UNKNOWN;
                if (beside.role == Role.HANGING && beside.owner != this && touches(cell, beside, side)) {
                    if (beside.owner == null) {
                        this.include(beside);
                    } else {
                        this.uncertain = true;
                    }
                }
            }
        }
        if (!this.uncertain) {
            this.cells.forEach(this::linkUp);
        }
    }

    private void include(Cell cell) {
        cell.owner = this;
        cell.index = this.paths.add(CloudWeights.weight(cell.state));
        this.cells.add(cell);
    }

    private static boolean touches(Cell cell, Cell beside, Direction side) {
        return side.getAxis() == Direction.Axis.Y
                || joins(cell, beside, side)
                || OverhangKind.bracketBack(cell.kind, cell.state) == side
                || OverhangKind.bracketBack(beside.kind, beside.state) == side.getOpposite();
    }

    private static boolean joins(Cell cell, Cell beside, Direction side) {
        return cell.kind != null && beside.kind != null && OverhangKind.joins(cell.kind, cell.state, beside.kind, beside.state, side);
    }

    private void linkUp(Cell cell) {
        Cell below = this.scan.beside(cell, Direction.DOWN);
        if (below.role == Role.HANGING) {
            this.link(cell, below, LoadPaths.Link.REST, LoadPaths.UNBREAKABLE, 0);
        }
        if (cell.state.is(Blocks.SCAFFOLDING)) {
            return;
        }
        OverhangKind kind = cell.kind;
        Cell above = this.scan.beside(cell, Direction.UP);
        if (above.holds()) {
            if (OverhangKind.hangs(kind, cell.state, above.kind)) {
                this.link(cell, above, LoadPaths.Link.HANG, kind.hang(), kind.drop());
            } else if (kind == OverhangKind.CHAIN) {
                if (this.scan.collides(above)) {
                    this.link(cell, above, LoadPaths.Link.CHAIN_TOP, kind.hang(), kind.drop());
                }
            } else if (above.kind == OverhangKind.CHAIN) {
                this.link(cell, above, LoadPaths.Link.CHAIN_END, OverhangKind.CHAIN.hang(), 0);
            }
        }
        if (kind == null) {
            return;
        }
        Direction back = OverhangKind.bracketBack(kind, cell.state);
        for (Direction side : LEVEL_SIDES) {
            Cell beside = this.scan.beside(cell, side);
            if (!beside.holds()) {
                continue;
            }
            if (joins(cell, beside, side)) {
                this.link(cell, beside, LoadPaths.Link.SIDE, OverhangKind.joint(kind, cell.state, beside.kind, beside.state, side), this.scan.maxReach);
            } else if (side == back && this.scan.collides(beside)) {
                this.link(cell, beside, LoadPaths.Link.BACK, kind.strength(), 0);
            }
        }
    }

    private void link(Cell cell, Cell holder, LoadPaths.Link link, int strength, int limit) {
        if (holder.owner == this) {
            this.paths.link(cell.index, holder.index, link, strength, limit);
        } else if (strength > 0) {
            this.paths.link(cell.index, LoadPaths.GROUND, link, strength + this.scan.bonus(holder.pos), limit);
        }
    }

    List<Set<BlockPos>> groups(IntPredicate member) {
        List<Set<BlockPos>> groups = new ArrayList<>();
        Set<Cell> grouped = new HashSet<>();
        for (Cell start : this.cells) {
            if (!member.test(start.index) || !grouped.add(start)) {
                continue;
            }
            Set<BlockPos> group = new LinkedHashSet<>();
            Deque<Cell> open = new ArrayDeque<>();
            open.add(start);
            while (!open.isEmpty()) {
                Cell cell = open.poll();
                group.add(cell.pos);
                for (Direction side : SIDES) {
                    Cell beside = this.scan.beside(cell, side);
                    if (beside.owner == this && member.test(beside.index) && touches(cell, beside, side) && grouped.add(beside)) {
                        open.add(beside);
                    }
                }
            }
            groups.add(group);
        }
        return groups;
    }

    boolean contains(BlockPos pos) {
        return this.scan.cell(pos).owner == this;
    }

    int index(BlockPos pos) {
        return this.scan.cell(pos).index;
    }
}
