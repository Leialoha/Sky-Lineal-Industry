package dev.leialoha.mods.sli.tether;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.flight.SkyFlight;
import dev.leialoha.mods.sli.island.IslandCapture;
import dev.leialoha.mods.sli.machine.MachineRegistry;
import dev.leialoha.mods.sli.machine.SkyMachineBlock;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class SkyTethers {
    public static final int BASE_RANGE = 32;
    public static final int RANGE_STEP = 16;
    public static final int MAX_EXPANSIONS = 2;
    public static final int MAX_RANGE = BASE_RANGE + RANGE_STEP * MAX_EXPANSIONS;
    public static final int FLIGHT_MARGIN = 10;
    private static final int REACH = CloudLayout.MAX_REACH;
    public static final MachineRegistry REGISTRY = new MachineRegistry((level, pos) -> {
    });

    private SkyTethers() {
    }

    private static AABB around(BlockPos pos) {
        return new AABB(pos).inflate(REACH, REACH + 2, REACH);
    }

    public static void settle(ServerLevel level, Collection<BlockPos> positions) {
        for (BlockPos pos : positions) {
            if (level.getBlockEntity(pos) instanceof SkyTetherBlockEntity) {
                REGISTRY.addQuietly(level, pos);
            }
        }
    }

    private static boolean onPlatformLevel(BlockPos pos, BlockPos anchor) {
        return Math.abs(pos.getX() - anchor.getX()) <= REACH && Math.abs(pos.getZ() - anchor.getZ()) <= REACH
                && pos.getY() >= anchor.getY() && pos.getY() <= anchor.getY() + REACH;
    }

    public static int range(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SkyTetherBlockEntity tether ? tether.range() : BASE_RANGE;
    }

    public static boolean running(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getOptionalValue(SkyMachineBlock.RUNNING).orElse(false);
    }

    public static Optional<CloudPlatformEntity> platformOf(Level level, BlockPos pos) {
        for (CloudPlatformEntity platform : level.getEntitiesOfClass(CloudPlatformEntity.class, around(pos))) {
            if (onPlatformLevel(pos, platform.anchor()) && platform.covers(platform.cellAt(pos.getX(), pos.getZ()))) {
                return Optional.of(platform);
            }
        }
        return Optional.empty();
    }

    public static List<BlockPos> linkedTethers(CloudPlatformEntity platform) {
        Level level = platform.level();
        BlockPos anchor = platform.anchor();
        List<BlockPos> linked = new ArrayList<>();
        for (BlockPos pos : REGISTRY.loaded(level)) {
            if (onPlatformLevel(pos, anchor) && running(level, pos) && platform.covers(platform.cellAt(pos.getX(), pos.getZ()))) {
                linked.add(pos);
            }
        }
        return linked;
    }

    public static boolean nearCloud(CloudPlatformEntity platform, Vec3 position) {
        if (position.y < platform.surfaceY() - FLIGHT_MARGIN || position.y > platform.level().getMaxY() + 1) {
            return false;
        }
        double size = CloudLayout.CELL_SIZE;
        double localX = position.x - platform.getX();
        double localZ = position.z - platform.getZ();
        int cellX = (int) Math.floor(localX / size);
        int cellZ = (int) Math.floor(localZ / size);
        int window = (int) Math.ceil(FLIGHT_MARGIN / size) + 1;
        for (int dz = -window; dz <= window; dz++) {
            for (int dx = -window; dx <= window; dx++) {
                CloudLayout.Cell cell = new CloudLayout.Cell(cellX + dx, cellZ + dz);
                if (!platform.covers(cell)) {
                    continue;
                }
                double gapX = Math.max(0.0, Math.max(cell.x() * size - localX, localX - (cell.x() + 1) * size));
                double gapZ = Math.max(0.0, Math.max(cell.z() * size - localZ, localZ - (cell.z() + 1) * size));
                if (gapX <= FLIGHT_MARGIN && gapZ <= FLIGHT_MARGIN) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean nearAnyCloud(Level level, Vec3 position) {
        double reach = REACH * 2.0 + FLIGHT_MARGIN;
        AABB around = new AABB(position.x - reach, level.getMinY(), position.z - reach, position.x + reach, position.y + FLIGHT_MARGIN + 1.0, position.z + reach);
        for (CloudPlatformEntity platform : level.getEntitiesOfClass(CloudPlatformEntity.class, around)) {
            if (nearCloud(platform, position)) {
                return true;
            }
        }
        return false;
    }

    public static Optional<Link> link(Level level, Vec3 position) {
        Link best = null;
        for (BlockPos pos : REGISTRY.loaded(level)) {
            double distance = Vec3.atCenterOf(pos).distanceToSqr(position);
            if (distance > (double) MAX_RANGE * MAX_RANGE || best != null && distance >= best.distanceSqr() || !running(level, pos)) {
                continue;
            }
            int range = range(level, pos);
            if (distance > (double) range * range) {
                continue;
            }
            Optional<CloudPlatformEntity> platform = platformOf(level, pos);
            if (platform.isPresent()) {
                best = new Link(pos, platform.get(), distance);
            }
        }
        return best != null && nearAnyCloud(level, position) ? Optional.of(best) : Optional.empty();
    }

    public static boolean flying(Player player) {
        return SkyFlight.has(player, SkyFlight.TETHER);
    }

    public static boolean mayTetherFly(Player player) {
        return !player.isSpectator() && !player.getAbilities().mayfly && CloudCreation.phase(player.getUUID()).isEmpty();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (mayTetherFly(player) && link(player.level(), player.position()).isPresent()) {
                SkyFlight.grant(player, SkyFlight.TETHER);
            } else {
                SkyFlight.revoke(player, SkyFlight.TETHER);
            }
        }
    }

    public record Link(BlockPos tether, CloudPlatformEntity platform, double distanceSqr) {
    }
}
