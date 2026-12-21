package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.bottle.BottleRocketEntity;
import dev.leialoha.mods.sli.registry.SliItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import dev.leialoha.mods.sli.weight.CloudWeights;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import dev.leialoha.mods.sli.platform.CloudCellPart;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.platform.CloudSupport;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.island.IslandSchedule;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SkyLinealIndustry.MOD_ID)
public final class SliGameTests {
    private static final UUID OWNER_A = UUID.fromString("5f1c3a2e-8b7d-4e21-9c4f-0a1b2c3d4e5f");
    private static final UUID OWNER_B = UUID.fromString("a9e8d7c6-b5a4-4321-8fed-cba987654321");
    private static final Vec3 PLATFORM_ORIGIN = new Vec3(2.0, 1.5, 2.0);
    private static final Vec3 ABOVE_CENTER_CELL = new Vec3(3.0, 3.5, 3.0);
    private static final Vec3 BELOW_CENTER_CELL = new Vec3(3.0, 0.0, 3.0);
    private static final int TEST_SKY_HEIGHT = -64;
    private static final Vec3 ROCKET_LAUNCH = new Vec3(2.5, 9.0, 2.5);
    private static final int TEST_COLUMN_LOAD = 16;
    private static final Vec3 ISLAND_ORIGIN = new Vec3(1.0, 0.75, 1.0);

    private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, SkyLinealIndustry.MOD_ID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOD_LOADS =
            TEST_FUNCTIONS.register("mod_loads", () -> SliGameTests::modLoads);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LAYOUT_DETERMINISTIC =
            TEST_FUNCTIONS.register("cloud_layout_deterministic", () -> SliGameTests::layoutDeterministic);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_HOLDS_ITEM =
            TEST_FUNCTIONS.register("cloud_platform_holds_item", () -> SliGameTests::platformHoldsItem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_HOLDS_MOB =
            TEST_FUNCTIONS.register("cloud_platform_holds_mob", () -> SliGameTests::platformHoldsMob);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_IGNORES_PROJECTILES =
            TEST_FUNCTIONS.register("cloud_platform_ignores_projectiles", () -> SliGameTests::platformIgnoresProjectiles);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_DISSOLVES =
            TEST_FUNCTIONS.register("cloud_platform_dissolves", () -> SliGameTests::platformDissolves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_ONE_WAY_ITEM =
            TEST_FUNCTIONS.register("cloud_platform_one_way_item", () -> SliGameTests::platformOneWayItem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_ONE_WAY_MOB =
            TEST_FUNCTIONS.register("cloud_platform_one_way_mob", () -> SliGameTests::platformOneWayMob);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILDING_TOP =
            TEST_FUNCTIONS.register("cloud_building_top", () -> SliGameTests::buildingTop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILDING_SIDE =
            TEST_FUNCTIONS.register("cloud_building_side", () -> SliGameTests::buildingSide);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUPPORT_MARKS_PLAYER =
            TEST_FUNCTIONS.register("cloud_support_marks_player", () -> SliGameTests::supportMarksPlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ISLAND_ROUND_TRIP =
            TEST_FUNCTIONS.register("island_round_trip", () -> SliGameTests::islandRoundTrip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ISLAND_REFUSED_WHEN_OBSTRUCTED =
            TEST_FUNCTIONS.register("island_refused_when_obstructed", () -> SliGameTests::islandRefusedWhenObstructed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ISLAND_FILE_ROUND_TRIP =
            TEST_FUNCTIONS.register("island_file_round_trip", () -> SliGameTests::islandFileRoundTrip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ISLAND_REFUSED_ON_GROUND =
            TEST_FUNCTIONS.register("island_refused_on_ground", () -> SliGameTests::islandRefusedOnGround);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ISLAND_BUILD_ORDER =
            TEST_FUNCTIONS.register("island_build_order", () -> SliGameTests::islandBuildOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ISLAND_BUILD_CONFLICT_DROPS =
            TEST_FUNCTIONS.register("island_build_conflict_drops", () -> SliGameTests::islandBuildConflictDrops);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ISLAND_FINISHES_ON_STOP =
            TEST_FUNCTIONS.register("island_finishes_on_stop", () -> SliGameTests::islandFinishesOnStop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEIGHT_VALUES =
            TEST_FUNCTIONS.register("cloud_weight_values", () -> SliGameTests::weightValues);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEIGHT_HEAVY_SINKS =
            TEST_FUNCTIONS.register("cloud_weight_heavy_sinks", () -> SliGameTests::weightHeavySinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEIGHT_LIGHT_STAYS =
            TEST_FUNCTIONS.register("cloud_weight_light_stays", () -> SliGameTests::weightLightStays);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEIGHT_HANGING_FALLS =
            TEST_FUNCTIONS.register("cloud_weight_hanging_falls", () -> SliGameTests::weightHangingFalls);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEIGHT_SCAFFOLDING =
            TEST_FUNCTIONS.register("cloud_weight_scaffolding", () -> SliGameTests::weightScaffolding);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEIGHT_COLUMN_OVERLOAD =
            TEST_FUNCTIONS.register("cloud_weight_column_overload", () -> SliGameTests::weightColumnOverload);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROCKET_CATCHES_CLOUD =
            TEST_FUNCTIONS.register("bottle_rocket_catches_cloud", () -> SliGameTests::rocketCatchesCloud);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROCKET_FALLS_SHORT =
            TEST_FUNCTIONS.register("bottle_rocket_falls_short", () -> SliGameTests::rocketFallsShort);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROCKET_CLIMBS_ABOVE_SKY =
            TEST_FUNCTIONS.register("bottle_rocket_climbs_above_sky", () -> SliGameTests::rocketAboveSkyHeight);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROCKET_AT_THE_LIMIT =
            TEST_FUNCTIONS.register("bottle_rocket_at_the_limit", () -> SliGameTests::rocketAtTheLimit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROCKET_RECIPE =
            TEST_FUNCTIONS.register("bottle_rocket_recipe", () -> SliGameTests::rocketRecipe);

    public SliGameTests(IEventBus modBus) {
        TEST_FUNCTIONS.register(modBus);
        NeoForge.EVENT_BUS.addListener(SliGameTests::onServerStarted);
    }

    private static void modLoads(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded(SkyLinealIndustry.MOD_ID), "sli is not loaded");
        helper.succeed();
    }

    private static void layoutDeterministic(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed();
        CloudLayout first = CloudLayout.generate(seed, OWNER_A);
        CloudLayout second = CloudLayout.generate(seed, OWNER_A);
        CloudLayout other = CloudLayout.generate(seed, OWNER_B);
        CloudLayout otherWorld = CloudLayout.generate(seed + 1, OWNER_A);
        helper.assertTrue(first.equals(second), "same seed and owner produced different layouts");
        helper.assertFalse(first.equals(other), "different owners produced the same layout");
        helper.assertFalse(first.equals(otherWorld), "different world seeds produced the same layout");
        helper.assertTrue(first.cells().contains(new CloudLayout.Cell(0, 0)), "core cell (0, 0) is missing");
        helper.assertTrue(first.cells().size() <= CloudLayout.MAX_CELLS, "layout exceeds MAX_CELLS");
        helper.succeed();
    }

    private static void platformHoldsItem(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ItemEntity item = helper.spawnItem(Items.DIAMOND, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> assertResting(helper, item, platform));
    }

    private static void platformHoldsMob(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> assertResting(helper, pig, platform));
    }

    private static void platformIgnoresProjectiles(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Arrow arrow = helper.spawn(EntityTypes.ARROW, ABOVE_CENTER_CELL);
        arrow.setDeltaMovement(0.0, -1.0, 0.0);
        helper.succeedWhen(() -> helper.assertTrue(
                arrow.getY() < platform.getY() - 1.0,
                "arrow at y=" + arrow.getY() + " did not pass through the platform at y=" + platform.getY()));
    }

    private static void platformDissolves(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        platform.discard();
        ItemEntity item = helper.spawnItem(Items.DIAMOND, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> helper.assertTrue(
                item.getY() < platform.surfaceY() - 1.0,
                "item at y=" + item.getY() + " is still held by a dissolved platform"));
    }

    private static void platformOneWayItem(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ItemEntity item = helper.spawnItem(Items.DIAMOND, BELOW_CENTER_CELL);
        item.setDeltaMovement(0.0, 0.5, 0.0);
        helper.succeedWhen(() -> assertResting(helper, item, platform));
    }

    private static void platformOneWayMob(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, BELOW_CENTER_CELL);
        pig.setDeltaMovement(0.0, 0.75, 0.0);
        helper.succeedWhen(() -> assertResting(helper, pig, platform));
    }

    private static void buildingTop(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        CloudCellPart part = part(helper, platform, new CloudLayout.Cell(0, 0));
        ServerPlayer player = builder(helper);
        InteractionResult result = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(0.3, CloudLayout.THICKNESS, 0.3));
        BlockPos expected = BlockPos.containing(part.getX() + 0.3, platform.surfaceY(), part.getZ() + 0.3);
        helper.assertTrue(result.consumesAction(), "placing on the cloud top was not handled: " + result);
        helper.assertTrue(helper.getLevel().getBlockState(expected).is(Blocks.STONE), "no stone on top of the cloud at " + expected);
        helper.succeed();
    }

    private static void buildingSide(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        CloudCellPart part = part(helper, platform, new CloudLayout.Cell(0, 0));
        ServerPlayer player = builder(helper);
        InteractionResult result = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(1.0, 0.1, 0.4));
        BlockPos expected = BlockPos.containing(part.getBoundingBox().maxX + 0.5, platform.surfaceY() - 0.5, part.getZ() + 0.4);
        helper.assertTrue(result.consumesAction(), "placing on the cloud side was not handled: " + result);
        helper.assertTrue(helper.getLevel().getBlockState(expected).is(Blocks.STONE), "no stone beside the cloud at " + expected);
        InteractionResult below = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(0.2, 0.0, 0.2));
        helper.assertFalse(below.consumesAction(), "placing on the cloud underside should be ignored");
        helper.succeed();
    }

    private static void supportMarksPlayer(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 standing = helper.absoluteVec(new Vec3(3.0, 0.0, 3.0));
        player.setPos(standing.x, platform.surfaceY(), standing.z);
        player.verticalCollisionBelow = false;
        CloudSupport.markSupported(player);
        helper.assertTrue(player.verticalCollisionBelow, "a player standing on a cloud is still treated as floating");
        player.setPos(standing.x, platform.surfaceY() + 1.0, standing.z);
        player.verticalCollisionBelow = false;
        CloudSupport.markSupported(player);
        helper.assertFalse(player.verticalCollisionBelow, "a player above the cloud was marked as standing on it");
        helper.succeed();
    }

    private static void islandRoundTrip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity platform = spawnIslandPlatform(helper, owner, ISLAND_ORIGIN);
        BlockPos anchor = platform.anchor();
        level.setBlockAndUpdate(anchor, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(anchor.above(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(anchor.east(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        ((ChestBlockEntity) level.getBlockEntity(anchor.east())).setItem(4, new ItemStack(Items.DIAMOND, 7));

        CloudPlatforms.Outcome dissolved = CloudPlatforms.dissolve(platform, anchor.getY() - 1);
        helper.assertTrue(dissolved.succeeded(), "dissolving was refused: " + dissolved);
        helper.assertValueEqual(3, dissolved.islandBlocks(), "captured block count");
        helper.assertTrue(Islands.hasSaved(level.getServer(), owner), "the island file was not written before the break");
        helper.assertFalse(platform.isRemoved(), "the cloud vanished before its island broke");
        helper.assertTrue(IslandJobs.busy(owner), "the break did not run as a job");

        Vec3 elsewhere = helper.absoluteVec(ISLAND_ORIGIN.add(0.0, 2.0, 0.0));
        CloudPlatforms.Outcome[] placed = new CloudPlatforms.Outcome[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertFalse(IslandJobs.busy(owner), "the break has not finished"))
                .thenExecute(() -> {
                    helper.assertTrue(platform.isRemoved(), "the cloud outlived its island");
                    for (BlockPos pos : List.of(anchor, anchor.above(), anchor.east())) {
                        helper.assertTrue(level.getBlockState(pos).isAir(), "island block left behind at " + pos);
                    }
                    helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(anchor).inflate(4.0)).isEmpty(), "breaking the island dropped items");
                    placed[0] = CloudPlatforms.place(level, owner, smallLayout(), elsewhere.x, elsewhere.y, elsewhere.z);
                    helper.assertTrue(placed[0].succeeded(), "placing the cloud was refused: " + placed[0]);
                    helper.assertValueEqual(3, placed[0].islandBlocks(), "restored block count");
                    helper.assertFalse(placed[0].platform().isRemoved(), "the cloud is not there before the build");
                })
                .thenWaitUntil(() -> helper.assertFalse(IslandJobs.busy(owner), "the build has not finished"))
                .thenExecute(() -> {
                    BlockPos moved = placed[0].platform().anchor();
                    helper.assertValueEqual(anchor.above(2), moved, "new cloud anchor");
                    helper.assertTrue(level.getBlockState(moved).is(Blocks.STONE), "stone was not restored");
                    helper.assertTrue(level.getBlockState(moved.above()).is(Blocks.OAK_PLANKS), "planks were not restored");
                    helper.assertTrue(level.getBlockState(moved.east()).getValue(ChestBlock.FACING) == Direction.SOUTH, "chest lost its facing");
                    ItemStack restored = ((ChestBlockEntity) level.getBlockEntity(moved.east())).getItem(4);
                    helper.assertTrue(restored.is(Items.DIAMOND) && restored.getCount() == 7, "chest holds " + restored + " instead of 7 diamonds");
                    helper.assertFalse(Islands.hasSaved(level.getServer(), owner), "the island file outlived its restore");
                })
                .thenSucceed();
    }

    private static void islandBuildOrder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        Vec3 origin = helper.absoluteVec(ISLAND_ORIGIN);
        BlockPos anchor = CloudPlatforms.anchorFor(origin.x, origin.y, origin.z);
        List<SavedIsland.Entry> entries = new ArrayList<>();
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) {
                    entries.add(new SavedIsland.Entry(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), null));
                }
            }
        }
        try {
            Islands.save(level.getServer(), owner, new SavedIsland(smallLayout(), entries));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
        CloudPlatforms.Outcome placed = CloudPlatforms.place(level, owner, smallLayout(), origin.x, origin.y, origin.z);
        helper.assertTrue(placed.succeeded(), "placing the cloud was refused: " + placed);
        long started = helper.getTick();
        int[] last = {0};
        long[] finished = {-1};
        helper.onEachTick(() -> {
            int[] perLayer = new int[3];
            for (SavedIsland.Entry entry : entries) {
                if (!level.getBlockState(anchor.offset(entry.offset())).isAir()) {
                    perLayer[entry.offset().getY()]++;
                }
            }
            for (int y = 1; y < 3; y++) {
                if (perLayer[y] > 0) {
                    helper.assertValueEqual(4, perLayer[y - 1], "blocks in layer " + (y - 1) + " while layer " + y + " is building");
                }
            }
            int filled = perLayer[0] + perLayer[1] + perLayer[2];
            helper.assertTrue(filled - last[0] <= IslandSchedule.MAX_PER_TICK, "placed " + (filled - last[0]) + " blocks in one tick");
            last[0] = filled;
            if (filled == entries.size() && finished[0] < 0) {
                finished[0] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(finished[0] >= 0, "the island is not built yet");
            helper.assertTrue(finished[0] - started >= 30, "the build finished in " + (finished[0] - started) + " ticks");
            helper.assertFalse(IslandJobs.busy(owner), "the build job is still registered");
        });
    }

    private static void islandBuildConflictDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        Vec3 origin = helper.absoluteVec(ISLAND_ORIGIN);
        BlockPos anchor = CloudPlatforms.anchorFor(origin.x, origin.y, origin.z);
        BlockState chestState = Blocks.CHEST.defaultBlockState();
        ChestBlockEntity chest = new ChestBlockEntity(anchor.east(), chestState);
        chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
        CompoundTag chestData = chest.saveWithFullMetadata(level.registryAccess());
        try {
            Islands.save(level.getServer(), owner, new SavedIsland(smallLayout(), List.of(
                    new SavedIsland.Entry(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), null),
                    new SavedIsland.Entry(new BlockPos(1, 0, 0), chestState, chestData))));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
        CloudPlatforms.Outcome placed = CloudPlatforms.place(level, owner, smallLayout(), origin.x, origin.y, origin.z);
        helper.assertTrue(placed.succeeded(), "placing the cloud was refused: " + placed);
        level.setBlockAndUpdate(anchor.east(), Blocks.DIRT.defaultBlockState());
        helper.succeedWhen(() -> {
            helper.assertFalse(IslandJobs.busy(owner), "the build has not finished");
            helper.assertTrue(level.getBlockState(anchor).is(Blocks.STONE), "the free spot was not built");
            helper.assertTrue(level.getBlockState(anchor.east()).is(Blocks.DIRT), "the occupied spot was overwritten");
            boolean dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(anchor).inflate(4.0)).stream()
                    .map(ItemEntity::getItem)
                    .anyMatch(stack -> stack.is(Items.CHEST) && stack.has(DataComponents.CONTAINER)
                            && stack.get(DataComponents.CONTAINER).nonEmptyItemCopyStream().anyMatch(item -> item.is(Items.DIAMOND) && item.getCount() == 3));
            helper.assertTrue(dropped, "the displaced chest did not drop with its diamonds");
        });
    }

    private static void islandFinishesOnStop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        try {
            CloudPlatformEntity platform = spawnIslandPlatform(helper, owner, ISLAND_ORIGIN);
            BlockPos anchor = platform.anchor();
            List<BlockPos> blocks = List.of(anchor, anchor.above(), anchor.east());
            for (BlockPos pos : blocks) {
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
            helper.assertTrue(CloudPlatforms.dissolve(platform, anchor.getY() - 1).succeeded(), "dissolving was refused");
            IslandJobs.finish(owner);
            helper.assertFalse(IslandJobs.busy(owner), "finishing left the break running");
            helper.assertTrue(platform.isRemoved(), "finishing the break left the cloud");
            for (BlockPos pos : blocks) {
                helper.assertTrue(level.getBlockState(pos).isAir(), "finishing the break left a block at " + pos);
            }
            helper.assertValueEqual(3, Islands.load(level, owner).orElseThrow().blocks().size(), "saved block count");

            CloudPlatforms.Outcome placed = CloudPlatforms.place(level, owner, smallLayout(), anchor.getX(), anchor.getY() - CloudLayout.THICKNESS, anchor.getZ());
            helper.assertTrue(placed.succeeded(), "placing the cloud was refused: " + placed);
            IslandJobs.finish(owner);
            for (BlockPos pos : blocks) {
                helper.assertTrue(level.getBlockState(pos).is(Blocks.STONE), "finishing the build missed " + pos);
            }
            helper.assertFalse(Islands.hasSaved(level.getServer(), owner), "the island file outlived a finished build");
            helper.succeed();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        } finally {
            IslandJobs.finish(owner);
            forgetIsland(level, owner);
        }
    }

    private static void islandRefusedWhenObstructed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        try {
            Vec3 origin = helper.absoluteVec(ISLAND_ORIGIN);
            BlockPos anchor = CloudPlatforms.anchorFor(origin.x, origin.y, origin.z);
            SavedIsland island = new SavedIsland(smallLayout(), List.of(
                    new SavedIsland.Entry(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), null),
                    new SavedIsland.Entry(new BlockPos(0, 1, 0), Blocks.GLASS.defaultBlockState(), null)));
            Islands.save(level.getServer(), owner, island);
            level.setBlockAndUpdate(anchor.above(), Blocks.DIRT.defaultBlockState());
            int clouds = CloudPlatforms.all(level).size();

            CloudPlatforms.Outcome placed = CloudPlatforms.place(level, owner, smallLayout(), origin.x, origin.y, origin.z);
            helper.assertFalse(placed.succeeded(), "placing over a block was allowed");
            helper.assertValueEqual(CloudPlatforms.Problem.OBSTRUCTED, placed.problem(), "refusal reason");
            helper.assertValueEqual(anchor.above(), placed.at(), "reported obstruction");
            helper.assertTrue(level.getBlockState(anchor).isAir(), "the refused placement still wrote a block");
            helper.assertTrue(level.getBlockState(anchor.above()).is(Blocks.DIRT), "the obstructing block was replaced");
            helper.assertValueEqual(clouds, CloudPlatforms.all(level).size(), "cloud count after a refusal");
            helper.assertTrue(Islands.hasSaved(level.getServer(), owner), "the island file was lost on a refusal");
            helper.succeed();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        } finally {
            forgetIsland(level, owner);
        }
    }

    private static void islandFileRoundTrip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        try {
            CompoundTag chest = new CompoundTag();
            chest.putString("id", "minecraft:chest");
            chest.putString("CustomName", "\"Stash\"");
            SavedIsland island = new SavedIsland(smallLayout(), List.of(
                    new SavedIsland.Entry(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), null),
                    new SavedIsland.Entry(new BlockPos(1, 0, 0), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), chest),
                    new SavedIsland.Entry(new BlockPos(-1, 2, 3), Blocks.STONE.defaultBlockState(), null)));
            Islands.save(level.getServer(), owner, island);
            level.getServer().saveEverything(true, true, true);
            SavedIsland loaded = Islands.load(level, owner).orElseThrow(() -> new IllegalStateException("island file missing after save"));
            helper.assertValueEqual(island.layout(), loaded.layout(), "layout");
            helper.assertValueEqual(island.blocks(), loaded.blocks(), "blocks");
            helper.succeed();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        } finally {
            forgetIsland(level, owner);
        }
    }

    private static void islandRefusedOnGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        try {
            CloudPlatformEntity platform = spawnIslandPlatform(helper, owner, ISLAND_ORIGIN);
            BlockPos anchor = platform.anchor();
            level.setBlockAndUpdate(anchor, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(anchor.east(2).below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(anchor.east(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(anchor.east(2), Blocks.STONE.defaultBlockState());

            CloudPlatforms.Outcome dissolved = CloudPlatforms.dissolve(platform, anchor.getY());
            helper.assertFalse(dissolved.succeeded(), "an island touching the ground was carried away");
            helper.assertValueEqual(CloudPlatforms.Problem.GROUND, dissolved.problem(), "refusal reason");
            helper.assertFalse(platform.isRemoved(), "the cloud dissolved despite the refusal");
            helper.assertTrue(level.getBlockState(anchor).is(Blocks.STONE), "a refused capture removed blocks");
            helper.assertFalse(Islands.hasSaved(level.getServer(), owner), "a refused capture wrote a file");
            helper.succeed();
        } finally {
            forgetIsland(level, owner);
        }
    }

    private static void onServerStarted(ServerStartedEvent event) {
        if (!(event.getServer() instanceof GameTestServer)) {
            return;
        }
        SliServerConfig.SKY_HEIGHT.set(TEST_SKY_HEIGHT);
        SliServerConfig.COLUMN_LOAD.set(TEST_COLUMN_LOAD);
    }

    private static void weightValues(GameTestHelper helper) {
        helper.assertValueEqual(12, CloudWeights.weight(Blocks.IRON_BLOCK.defaultBlockState()), "iron block weight (data map)");
        helper.assertValueEqual(12, CloudWeights.weight(Blocks.GOLD_BLOCK.defaultBlockState()), "gold block weight (data map)");
        helper.assertValueEqual(6, CloudWeights.weight(Blocks.ENDER_CHEST.defaultBlockState()), "ender chest weight (data map)");
        helper.assertValueEqual(1, CloudWeights.weight(Blocks.DIRT.defaultBlockState()), "dirt weight (hardness)");
        helper.assertValueEqual(3, CloudWeights.weight(Blocks.STONE.defaultBlockState()), "stone weight (hardness)");
        helper.assertValueEqual(20, CloudWeights.weight(Blocks.OBSIDIAN.defaultBlockState()), "obsidian weight (clamped hardness)");
        helper.assertValueEqual(20, CloudWeights.weight(Blocks.BEDROCK.defaultBlockState()), "bedrock weight (unbreakable)");
        helper.succeed();
    }

    private static void weightHeavySinks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = spawnIslandPlatform(helper, UUID.randomUUID(), ISLAND_ORIGIN).anchor();
        level.setBlockAndUpdate(anchor, Blocks.IRON_BLOCK.defaultBlockState());
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getBlockState(anchor).isAir(), "the iron block is still on the cloud");
            helper.assertTrue(level.getBlockState(anchor.below()).is(Blocks.IRON_BLOCK), "the iron block did not land below the cloud");
        });
    }

    private static void weightLightStays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = spawnIslandPlatform(helper, UUID.randomUUID(), ISLAND_ORIGIN).anchor();
        level.setBlockAndUpdate(anchor, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(anchor.east(), Blocks.SAND.defaultBlockState());
        level.setBlockAndUpdate(anchor.above(), Blocks.OAK_PLANKS.defaultBlockState());
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(level.getBlockState(anchor).is(Blocks.STONE), "stone left the cloud");
            helper.assertTrue(level.getBlockState(anchor.east()).is(Blocks.SAND), "sand left the cloud");
            helper.assertTrue(level.getBlockState(anchor.above()).is(Blocks.OAK_PLANKS), "planks on stone left the cloud");
            helper.assertTrue(level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(anchor).inflate(4.0)).isEmpty(), "a supported block is falling: " + level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(anchor).inflate(4.0)).stream().map(e -> e.getBlockState() + "@" + helper.relativePos(e.blockPosition()) + " tags " + e.entityTags()).toList() + " anchor " + helper.relativePos(anchor));
            helper.succeed();
        });
    }

    private static void weightHangingFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = spawnIslandPlatform(helper, UUID.randomUUID(), ISLAND_ORIGIN).anchor();
        BlockPos hanging = anchor.east(2);
        level.setBlockAndUpdate(hanging, Blocks.STONE.defaultBlockState());
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getBlockState(hanging).isAir(), "a block beside the cloud is still hanging");
            helper.assertTrue(level.getBlockState(hanging.below()).is(Blocks.STONE), "the hanging block did not fall like sand");
        });
    }

    private static void weightScaffolding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = spawnIslandPlatform(helper, UUID.randomUUID(), ISLAND_ORIGIN).anchor();
        BlockPos onCloud = anchor.east();
        BlockPos outward = anchor.east(2);
        level.setBlockAndUpdate(onCloud, Blocks.SCAFFOLDING.defaultBlockState());
        level.setBlockAndUpdate(outward, Blocks.SCAFFOLDING.defaultBlockState());
        helper.runAfterDelay(30, () -> {
            BlockState base = level.getBlockState(onCloud);
            BlockState arm = level.getBlockState(outward);
            helper.assertTrue(base.is(Blocks.SCAFFOLDING) && base.getValue(ScaffoldingBlock.DISTANCE) == 0, "scaffolding on the cloud is " + base);
            helper.assertTrue(arm.is(Blocks.SCAFFOLDING) && arm.getValue(ScaffoldingBlock.DISTANCE) == 1, "scaffolding built out from the cloud is " + arm);
            helper.succeed();
        });
    }

    private static void weightColumnOverload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = spawnIslandPlatform(helper, UUID.randomUUID(), ISLAND_ORIGIN).anchor();
        for (int i = 0; i < 3; i++) {
            level.setBlockAndUpdate(anchor.above(i), Blocks.DEEPSLATE.defaultBlockState());
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getBlockState(anchor.below()).is(Blocks.DEEPSLATE), "no deepslate sank below the cloud");
            helper.assertTrue(level.getBlockState(anchor).is(Blocks.DEEPSLATE), "the column did not settle onto the cloud: " + IntStream.rangeClosed(-2, 3).mapToObj(i -> i + "=" + level.getBlockState(anchor.above(i)).getBlock()).toList());
            helper.assertTrue(level.getBlockState(anchor.above()).is(Blocks.DEEPSLATE), "the second block did not settle");
            helper.assertTrue(level.getBlockState(anchor.above(2)).isAir(), "the column did not sink");
            helper.assertTrue(level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(anchor).inflate(4.0)).isEmpty(), "blocks are still falling");
        });
    }

    private static void rocketCatchesCloud(GameTestHelper helper) {
        assertRocketDrops(helper, 20, SliItems.CLOUD_IN_A_BOTTLE.get(), Items.GLASS_BOTTLE);
    }

    private static void rocketAtTheLimit(GameTestHelper helper) {
        assertRocketDrops(helper, BottleRocketEntity.MAX_CLIMB, SliItems.CLOUD_IN_A_BOTTLE.get(), Items.GLASS_BOTTLE);
    }

    private static void rocketAboveSkyHeight(GameTestHelper helper) {
        assertRocketDrops(helper, -20, SliItems.CLOUD_IN_A_BOTTLE.get(), Items.GLASS_BOTTLE);
    }

    private static void rocketFallsShort(GameTestHelper helper) {
        assertRocketDrops(helper, BottleRocketEntity.MAX_CLIMB + 1, Items.GLASS_BOTTLE, SliItems.CLOUD_IN_A_BOTTLE.get());
    }

    private static void assertRocketDrops(GameTestHelper helper, int skyAboveLaunch, Item expected, Item unexpected) {
        ServerLevel level = helper.getLevel();
        Vec3 from = helper.absoluteVec(ROCKET_LAUNCH);
        int skyHeight = (int) Math.floor(from.y) + skyAboveLaunch;
        BottleRocketEntity rocket = BottleRocketEntity.launch(level, UUID.randomUUID(), from, skyHeight);
        double[] peak = {from.y};
        helper.onEachTick(() -> peak[0] = Math.max(peak[0], rocket.getY()));
        AABB column = new AABB(from.x - 4.0, from.y - 8.0, from.z - 4.0, from.x + 4.0, from.y + BottleRocketEntity.MAX_CLIMB + 8.0, from.z + 4.0);
        helper.succeedWhen(() -> {
            helper.assertTrue(rocket.isRemoved(), "the rocket is still climbing");
            helper.assertTrue(peak[0] - from.y >= BottleRocketEntity.MAX_CLIMB - 1, "the rocket only climbed " + (peak[0] - from.y) + " blocks");
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, column);
            ItemEntity drop = drops.stream().filter(item -> item.getItem().is(expected)).findFirst().orElse(null);
            helper.assertTrue(drop != null, "no " + expected + " dropped for a launch " + skyAboveLaunch + " below sky height");
            helper.assertFalse(drops.stream().anyMatch(item -> item.getItem().is(unexpected)), unexpected + " dropped as well");
            helper.assertTrue(Math.abs(drop.getX() - from.x) < 1.0E-6 && Math.abs(drop.getZ() - from.z) < 1.0E-6,
                    "the drop left the launch column: " + drop.position() + " vs " + from);
            helper.assertTrue(drop.getDeltaMovement().horizontalDistanceSqr() == 0.0, "the drop has sideways velocity " + drop.getDeltaMovement());
        });
    }

    private static void rocketRecipe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(craftsBottleRocket(level, 3, 3), "flight 3 rockets did not craft a Bottle Rocket");
        helper.assertFalse(craftsBottleRocket(level, 2, 2), "flight 2 rockets crafted a Bottle Rocket");
        helper.assertFalse(craftsBottleRocket(level, 3, 1), "a flight 1 rocket crafted a Bottle Rocket");
        helper.succeed();
    }

    private static boolean craftsBottleRocket(ServerLevel level, int firstFlight, int secondFlight) {
        CraftingInput input = CraftingInput.of(2, 2, List.of(
                rocket(firstFlight), rocket(secondFlight),
                new ItemStack(Items.STRING), new ItemStack(Items.GLASS_BOTTLE)));
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level)
                .filter(holder -> holder.id().identifier().equals(SkyLinealIndustry.id("bottle_rocket")))
                .isPresent();
    }

    private static ItemStack rocket(int flight) {
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponents.FIREWORKS, new Fireworks(flight, List.of()));
        return stack;
    }

    private static CloudPlatformEntity spawnIslandPlatform(GameTestHelper helper, UUID owner, Vec3 relative) {
        Vec3 origin = helper.absoluteVec(relative);
        return CloudPlatforms.spawn(helper.getLevel(), owner, smallLayout(), origin.x, origin.y, origin.z);
    }

    private static CloudLayout smallLayout() {
        return new CloudLayout(List.of(new CloudLayout.Cell(0, 0)));
    }

    private static void forgetIsland(ServerLevel level, UUID owner) {
        try {
            Islands.forget(level.getServer(), owner);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static CloudCellPart part(GameTestHelper helper, CloudPlatformEntity platform, CloudLayout.Cell cell) {
        int index = platform.layout().cells().indexOf(cell);
        helper.assertTrue(index >= 0, "layout has no cell " + cell);
        return (CloudCellPart) platform.getParts()[index];
    }

    private static ServerPlayer builder(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 4));
        return player;
    }

    private static CloudPlatformEntity spawnPlatform(GameTestHelper helper) {
        Vec3 origin = helper.absoluteVec(PLATFORM_ORIGIN);
        CloudLayout layout = CloudLayout.generate(helper.getLevel().getSeed(), OWNER_A);
        return CloudPlatforms.spawn(helper.getLevel(), OWNER_A, layout, origin.x, origin.y, origin.z);
    }

    private static void assertResting(GameTestHelper helper, Entity entity, CloudPlatformEntity platform) {
        helper.assertTrue(entity.onGround(), entity.getType().getDescriptionId() + " has not landed");
        helper.assertTrue(
                Math.abs(entity.getY() - platform.surfaceY()) < 0.01,
                entity.getType().getDescriptionId() + " rests at y=" + entity.getY() + ", platform surface is y=" + platform.surfaceY());
    }
}
