package dev.leialoha.mods.sli.platform;

import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.island.IslandCapture;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import dev.leialoha.mods.sli.registry.SliEntities;
import dev.leialoha.mods.sli.sky.CloudHomes;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class CloudPlatforms {
    private CloudPlatforms() {
    }

    public static List<CloudPlatformEntity> all(ServerLevel level) {
        List<CloudPlatformEntity> platforms = new ArrayList<>();
        level.getEntities(SliEntities.CLOUD_PLATFORM.get(), platform -> true, platforms);
        return platforms;
    }

    public static Outcome create(ServerPlayer player, int skyHeight, Consumer<Outcome> placed) {
        ServerLevel level = player.level();
        UUID owner = player.getUUID();
        if (IslandJobs.busy(owner)) {
            return Outcome.failed(Problem.BUSY, null);
        }
        Vec3 feet = player.position();
        Runnable placeHere = () -> placed.accept(place(level, owner, CloudLayout.generate(level.getSeed(), owner), feet.x, feet.y - CloudLayout.THICKNESS, feet.z));
        Optional<CloudPlatformEntity> existing = all(level).stream()
                .filter(platform -> platform.owner().filter(owner::equals).isPresent())
                .findFirst();
        if (existing.isEmpty()) {
            Optional<CloudHomes.Home> home = CloudHomes.get(level.getServer()).find(owner);
            if (home.isPresent()) {
                return Outcome.failed(home.get().inTheClouds() ? Problem.IN_THE_CLOUDS : Problem.ELSEWHERE, home.get().anchor());
            }
            if (CloudsDimension.is(level)) {
                return Outcome.failed(Problem.NOT_HERE, null);
            }
            placeHere.run();
            return Outcome.succeeded(null, 0);
        }
        return dissolve(existing.get(), skyHeight, placeHere);
    }

    public static Outcome place(ServerLevel level, UUID owner, CloudLayout fallbackLayout, double x, double y, double z) {
        if (IslandJobs.busy(owner)) {
            return Outcome.failed(Problem.BUSY, null);
        }
        BlockPos anchor = anchorFor(x, y, z);
        Optional<SavedIsland> saved;
        try {
            saved = Islands.load(level, owner);
        } catch (IOException | RuntimeException exception) {
            SkyLinealIndustry.LOGGER.error("Could not read the saved island of {}", owner, exception);
            return Outcome.failed(Problem.UNREADABLE, null);
        }
        if (saved.isPresent()) {
            Optional<BlockPos> obstruction = Islands.firstObstruction(level, saved.get(), anchor);
            if (obstruction.isPresent()) {
                return Outcome.failed(Problem.OBSTRUCTED, obstruction.get());
            }
        }
        CloudLayout layout = saved.map(SavedIsland::layout).filter(found -> !found.cells().isEmpty()).orElse(fallbackLayout);
        CloudPlatformEntity platform = spawn(level, owner, layout, x, y, z);
        saved.ifPresent(island -> {
            platform.restoreGrowth(island.grown());
            platform.restoreDensity(island.density());
            platform.allowWithoutWind(CloudPlatformEntity.RETURN_TICKS);
            platform.syncIslands();
        });
        if (saved.isEmpty()) {
            return Outcome.succeeded(platform, 0);
        }
        IslandJobs.startBuild(level, owner, anchor, saved.get());
        return Outcome.succeeded(platform, saved.get().blocks().size());
    }

    public static Outcome dissolve(CloudPlatformEntity platform, int skyHeight) {
        return dissolve(platform, skyHeight, null);
    }

    public static Outcome dissolve(CloudPlatformEntity platform, int skyHeight, @Nullable Runnable then) {
        Optional<UUID> owner = platform.owner();
        if (owner.isEmpty()) {
            platform.discard();
            runThen(then);
            return Outcome.succeeded(platform, 0);
        }
        if (IslandJobs.busy(owner.get())) {
            return Outcome.failed(Problem.BUSY, null);
        }
        ServerLevel level = (ServerLevel) platform.level();
        BlockPos anchor = platform.anchor();
        IslandCapture.Result capture = IslandCapture.capture(level, CloudCondensers.footprints(platform), anchor, skyHeight);
        if (!capture.accepted()) {
            return refused(capture);
        }
        if (capture.blocks().isEmpty()) {
            platform.discard();
            runThen(then);
            return Outcome.succeeded(platform, 0);
        }
        if (Islands.hasSaved(level.getServer(), owner.get())) {
            return Outcome.failed(Problem.ALREADY_SAVED, null);
        }
        SavedIsland island = Islands.snapshot(level, platform.rootLayout(), anchor, capture.blocks()).withGrowth(platform.grown(), platform.familyDensity());
        try {
            Islands.save(level.getServer(), owner.get(), island);
        } catch (IOException exception) {
            SkyLinealIndustry.LOGGER.error("Could not save the island of {}", owner.get(), exception);
            return Outcome.failed(Problem.UNWRITABLE, null);
        }
        IslandJobs.startBreak(level, owner.get(), platform, platform.rootLayout(), platform.grown(), platform.familyDensity(), anchor, capture.blocks(), then);
        return Outcome.succeeded(platform, capture.blocks().size());
    }

    public static Outcome refused(IslandCapture.Result capture) {
        return Outcome.failed(switch (capture.problem()) {
            case GROUND -> Problem.GROUND;
            case TOO_FAR -> Problem.TOO_FAR;
            case TOO_LARGE -> Problem.TOO_LARGE;
            case UNLOADED -> Problem.UNLOADED;
            case NONE -> throw new IllegalStateException("accepted capture reported as refused");
        }, capture.at());
    }

    private static void runThen(@Nullable Runnable then) {
        if (then != null) {
            then.run();
        }
    }

    public static CloudPlatformEntity spawn(ServerLevel level, UUID owner, CloudLayout layout, double x, double y, double z) {
        BlockPos anchor = anchorFor(x, y, z);
        CloudPlatformEntity platform = new CloudPlatformEntity(SliEntities.CLOUD_PLATFORM.get(), level);
        platform.setPos(anchor.getX(), anchor.getY() - CloudLayout.THICKNESS, anchor.getZ());
        platform.configure(owner, layout);
        level.addFreshEntity(platform);
        CloudHomes.get(level.getServer()).record(owner, CloudHomes.Home.of(platform));
        return platform;
    }

    public static CloudPlatformEntity spawnIsland(ServerLevel level, CloudPlatformEntity main, int index, BlockPos anchor) {
        CloudPlatformEntity island = new CloudPlatformEntity(SliEntities.CLOUD_PLATFORM.get(), level);
        island.setPos(anchor.getX(), anchor.getY() - CloudLayout.THICKNESS, anchor.getZ());
        island.configure(null, new CloudLayout(List.of(new CloudLayout.Cell(0, 0))));
        island.linkIsland(main, index);
        level.addFreshEntity(island);
        return island;
    }

    public static BlockPos anchorFor(double x, double y, double z) {
        return new BlockPos((int) Math.round(x), (int) Math.round(y + CloudLayout.THICKNESS), (int) Math.round(z));
    }

    public enum Problem {
        NONE,
        GROUND,
        TOO_FAR,
        TOO_LARGE,
        UNLOADED,
        ALREADY_SAVED,
        BUSY,
        UNWRITABLE,
        UNREADABLE,
        OBSTRUCTED,
        IN_THE_CLOUDS,
        ELSEWHERE,
        NOT_HERE
    }

    public record Outcome(@Nullable CloudPlatformEntity platform, int islandBlocks, Problem problem, @Nullable BlockPos at) {
        static Outcome succeeded(@Nullable CloudPlatformEntity platform, int islandBlocks) {
            return new Outcome(platform, islandBlocks, Problem.NONE, null);
        }

        static Outcome failed(Problem problem, @Nullable BlockPos at) {
            return new Outcome(null, 0, problem, at);
        }

        public boolean succeeded() {
            return this.problem == Problem.NONE;
        }

        public Component refusal() {
            String where = this.at == null ? "" : this.at.toShortString();
            return switch (this.problem) {
                case GROUND -> Component.translatable("sli.island.refused.ground", where, SliServerConfig.skyHeight());
                case TOO_FAR -> Component.translatable("sli.island.refused.too_far", where, IslandCapture.MAX_DISTANCE);
                case TOO_LARGE -> Component.translatable("sli.island.refused.too_large", IslandCapture.MAX_BLOCKS);
                case UNLOADED -> Component.translatable("sli.island.refused.unloaded", where);
                case ALREADY_SAVED -> Component.translatable("sli.island.refused.already_saved");
                case BUSY -> Component.translatable("sli.island.refused.busy");
                case UNWRITABLE -> Component.translatable("sli.island.refused.unwritable");
                case UNREADABLE -> Component.translatable("sli.island.refused.unreadable");
                case OBSTRUCTED -> Component.translatable("sli.island.refused.obstructed", where);
                case IN_THE_CLOUDS -> Component.translatable("sli.island.refused.in_the_clouds");
                case ELSEWHERE -> Component.translatable("sli.island.refused.elsewhere", where);
                case NOT_HERE -> Component.translatable("sli.cloud_in_a_bottle.not_here");
                case NONE -> Component.empty();
            };
        }
    }
}
