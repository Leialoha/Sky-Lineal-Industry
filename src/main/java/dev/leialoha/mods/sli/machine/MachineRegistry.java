package dev.leialoha.mods.sli.machine;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public final class MachineRegistry {
    private final Map<Level, Set<BlockPos>> loaded = new WeakHashMap<>();
    private final BiConsumer<Level, BlockPos> onChange;

    public MachineRegistry(BiConsumer<Level, BlockPos> onChange) {
        this.onChange = onChange;
    }

    public Collection<BlockPos> loaded(Level level) {
        Set<BlockPos> positions = this.loaded.get(level);
        return positions == null ? List.of() : List.copyOf(positions);
    }

    public void add(Level level, BlockPos pos) {
        if (this.loaded.computeIfAbsent(level, key -> new HashSet<>()).add(pos.immutable())) {
            this.changed(level, pos);
        }
    }

    public boolean addQuietly(Level level, BlockPos pos) {
        return this.loaded.computeIfAbsent(level, key -> new HashSet<>()).add(pos.immutable());
    }

    public void remove(Level level, BlockPos pos) {
        Set<BlockPos> positions = this.loaded.get(level);
        if (positions != null && positions.remove(pos)) {
            this.changed(level, pos);
        }
    }

    public void changed(Level level, BlockPos pos) {
        if (!level.isClientSide()) {
            this.onChange.accept(level, pos);
        }
    }
}
