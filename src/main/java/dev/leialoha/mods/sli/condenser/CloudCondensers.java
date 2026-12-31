package dev.leialoha.mods.sli.condenser;

import dev.leialoha.mods.sli.island.IslandCapture;
import dev.leialoha.mods.sli.machine.MachineRegistry;
import dev.leialoha.mods.sli.machine.SkyMachineBlockEntity;
import dev.leialoha.mods.sli.platform.CloudClaims;
import dev.leialoha.mods.sli.platform.CloudHoles;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.wind.WindNetworks;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class CloudCondensers {
    public static final int GROWTH_TICKS = 40;
    public static final int CELLS_PER_TIER = 20;
    public static final int MAX_EXPANSIONS = 2;
    public static final int MAX_DENSITY = 3;
    public static final int BASE_WIND = 2;
    public static final int DENSITY_LIMIT_STEP = 4;
    public static final int DENSITY_LOAD_STEP = 32;
    private static final UUID NO_OWNER = new UUID(0L, 0L);
    public static final MachineRegistry REGISTRY = new MachineRegistry(CloudCondensers::changed);

    private CloudCondensers() {
    }

    private static void changed(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            WindNetworks.invalidate(serverLevel);
        }
        for (CloudPlatformEntity platform : level.getEntitiesOfClass(CloudPlatformEntity.class, around(pos))) {
            platform.markClaimsDirty();
        }
    }

    static AABB around(BlockPos pos) {
        double reach = IslandCapture.MAX_DISTANCE;
        return new AABB(pos).inflate(reach, CloudGrowth.ISLAND_MAX_RISE + CloudLayout.MAX_REACH, reach);
    }

    public static void settle(ServerLevel level, Collection<BlockPos> positions) {
        Set<CloudPlatformEntity> platforms = new LinkedHashSet<>();
        for (BlockPos pos : positions) {
            if (level.getBlockEntity(pos) instanceof CloudCondenserBlockEntity) {
                REGISTRY.addQuietly(level, pos);
                platforms.addAll(level.getEntitiesOfClass(CloudPlatformEntity.class, around(pos)));
            }
        }
        platforms.stream().filter(platform -> !platform.isIsland()).forEach(CloudPlatformEntity::refreshClaims);
        platforms.stream().filter(CloudPlatformEntity::isIsland).forEach(CloudPlatformEntity::refreshClaims);
    }

    public static boolean onPlatform(CloudPlatformEntity platform, BlockPos pos) {
        BlockPos anchor = platform.anchor();
        int reach = CloudLayout.MAX_REACH;
        return Math.abs(pos.getX() - anchor.getX()) <= reach && Math.abs(pos.getZ() - anchor.getZ()) <= reach
                && pos.getY() >= anchor.getY() && pos.getY() <= anchor.getY() + reach
                && platform.covers(platform.cellAt(pos.getX(), pos.getZ()));
    }

    public static int countdownSeconds(ServerLevel level, BlockPos pos) {
        for (CloudPlatformEntity platform : level.getEntitiesOfClass(CloudPlatformEntity.class, around(pos))) {
            if (onPlatform(platform, pos)) {
                return platform.main().map(CloudPlatformEntity::countdownSeconds).orElse(0);
            }
        }
        return 0;
    }

    public static Power power(CloudPlatformEntity main) {
        Level level = main.level();
        List<CloudPlatformEntity> family = new ArrayList<>();
        family.add(main);
        family.addAll(main.islands());
        int budget = 0;
        int density = 0;
        int poweredBudget = 0;
        int poweredDensity = 0;
        boolean unknown = false;
        for (BlockPos pos : REGISTRY.loaded(level)) {
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof CloudCondenserBlockEntity condenser)
                    || !SkyMachineBlockEntity.canRun(level, pos)
                    || family.stream().noneMatch(platform -> onPlatform(platform, pos))) {
                continue;
            }
            budget += condenser.budget();
            density = Math.max(density, condenser.densities());
            WindNetworks.Supply supply = level instanceof ServerLevel serverLevel ? WindNetworks.supply(serverLevel, pos) : WindNetworks.Supply.UNKNOWN;
            if (supply == WindNetworks.Supply.POWERED) {
                poweredBudget += condenser.budget();
                poweredDensity = Math.max(poweredDensity, condenser.densities());
            }
            unknown |= supply == WindNetworks.Supply.UNKNOWN;
        }
        return new Power(budget, density, poweredBudget, poweredDensity, unknown);
    }

    public static List<CloudLayout.Cell> sequence(CloudPlatformEntity platform) {
        if (!(platform.level() instanceof ServerLevel level)) {
            return List.of();
        }
        return CloudGrowth.sequence(level.getSeed(), platform.owner().orElse(NO_OWNER), platform.rootLayout());
    }

    public static List<CloudGrowth.Island> islands(CloudPlatformEntity platform) {
        if (!(platform.level() instanceof ServerLevel level)) {
            return List.of();
        }
        return CloudGrowth.islands(level.getSeed(), platform.owner().orElse(NO_OWNER));
    }

    public static int maxGrowth(CloudPlatformEntity main) {
        int total = sequence(main).size();
        for (CloudGrowth.Island island : islands(main)) {
            total += island.cells().size();
        }
        return total;
    }

    public static int islandCount(CloudPlatformEntity main, int index, int grown) {
        int left = grown - sequence(main).size();
        for (CloudGrowth.Island island : islands(main)) {
            int count = Math.clamp(left, 0, island.cells().size());
            if (island.index() == index) {
                return count;
            }
            left -= island.cells().size();
        }
        return 0;
    }

    public static CloudClaims claims(CloudPlatformEntity platform, int grown, int density) {
        return claims(platform.rootLayout(), sequence(platform), grown, density);
    }

    public static CloudClaims claims(CloudLayout root, List<CloudLayout.Cell> sequence, int grown, int density) {
        Map<CloudLayout.Cell, Integer> claims = new HashMap<>();
        for (int i = 0; i < Math.min(grown, sequence.size()); i++) {
            claims.put(sequence.get(i), density);
        }
        if (density > 0) {
            for (CloudLayout.Cell cell : root.cells()) {
                claims.put(cell, density);
            }
        }
        Set<CloudLayout.Cell> covered = new HashSet<>(root.cells());
        covered.addAll(claims.keySet());
        for (CloudLayout.Cell hole : CloudHoles.enclosed(covered)) {
            claims.put(hole, density);
        }
        return CloudClaims.of(claims);
    }

    public static List<IslandCapture.Footprint> footprints(CloudPlatformEntity main) {
        List<IslandCapture.Footprint> footprints = new ArrayList<>();
        BlockPos anchor = main.anchor();
        footprints.add(new IslandCapture.Footprint(main.layout(), anchor));
        for (CloudGrowth.Island island : islands(main)) {
            int count = islandCount(main, island.index(), main.grown());
            if (count > 0) {
                footprints.add(new IslandCapture.Footprint(new CloudLayout(island.cells().subList(0, count)), anchor.offset(island.offset())));
            }
        }
        return footprints;
    }

    public record Power(int budget, int density, int poweredBudget, int poweredDensity, boolean unknown) {
        public int heldDensity(int current) {
            return Math.max(this.poweredDensity, Math.min(current, this.density));
        }
    }
}
