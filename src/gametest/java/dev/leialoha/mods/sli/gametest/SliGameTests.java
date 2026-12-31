package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.bottle.BottleRocketEntity;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.bottle.ReturnPoint;
import dev.leialoha.mods.sli.flight.SkyFlight;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.island.IslandSchedule;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import dev.leialoha.mods.sli.platform.CloudCellPart;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.platform.CloudSupport;
import dev.leialoha.mods.sli.registry.SliEntities;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.sky.CloudHomes;
import dev.leialoha.mods.sli.weight.CloudWeights;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@GameTests(SkyLinealIndustry.MOD_ID)
@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class SliGameTests {
    private static final UUID OWNER_A = UUID.fromString("5f1c3a2e-8b7d-4e21-9c4f-0a1b2c3d4e5f");
    private static final UUID OWNER_B = UUID.fromString("a9e8d7c6-b5a4-4321-8fed-cba987654321");
    private static final Vec3 PLATFORM_ORIGIN = new Vec3(2.0, 2.5, 2.0);
    private static final Vec3 ABOVE_CENTER_CELL = new Vec3(3.0, 4.5, 3.0);
    private static final Vec3 BELOW_CENTER_CELL = new Vec3(3.0, 1.0, 3.0);
    private static final int TEST_SKY_HEIGHT = -64;
    private static final Vec3 ROCKET_LAUNCH = new Vec3(2.5, 10.0, 2.5);
    private static final int TEST_COLUMN_LOAD = 16;
    private static final Vec3 ISLAND_ORIGIN = new Vec3(1.0, 1.75, 1.0);

    private SliGameTests() {
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 20)
    public static void modLoads(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded(SkyLinealIndustry.MOD_ID), "sli is not loaded");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 20)
    public static void layoutDeterministic(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void platformHoldsItem(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ItemEntity item = helper.spawnItem(Items.DIAMOND, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> assertResting(helper, item, platform));
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void platformHoldsMob(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> assertResting(helper, pig, platform));
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void platformIgnoresProjectiles(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Arrow arrow = helper.spawn(EntityTypes.ARROW, ABOVE_CENTER_CELL);
        arrow.setDeltaMovement(0.0, -1.0, 0.0);
        helper.succeedWhen(() -> helper.assertTrue(
                arrow.getY() < platform.getY() - 1.0,
                "arrow at y=" + arrow.getY() + " did not pass through the platform at y=" + platform.getY()));
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void platformDissolves(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        platform.discard();
        ItemEntity item = helper.spawnItem(Items.DIAMOND, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> helper.assertTrue(
                item.getY() < platform.surfaceY() - 1.0,
                "item at y=" + item.getY() + " is still held by a dissolved platform"));
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void platformOneWayItem(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ItemEntity item = helper.spawnItem(Items.DIAMOND, BELOW_CENTER_CELL);
        item.setDeltaMovement(0.0, 0.5, 0.0);
        helper.succeedWhen(() -> assertResting(helper, item, platform));
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void platformOneWayMob(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, BELOW_CENTER_CELL);
        pig.setDeltaMovement(0.0, 0.75, 0.0);
        helper.succeedWhen(() -> assertResting(helper, pig, platform));
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void buildingTop(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        CloudCellPart part = part(helper, platform, new CloudLayout.Cell(0, 0));
        ServerPlayer player = builder(helper);
        platform.configure(player.getUUID(), platform.rootLayout());
        InteractionResult result = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(0.3, CloudLayout.THICKNESS, 0.3));
        BlockPos expected = BlockPos.containing(part.getX() + 0.3, platform.surfaceY(), part.getZ() + 0.3);
        helper.assertTrue(result.consumesAction(), "placing on the cloud top was not handled: " + result);
        helper.assertTrue(helper.getLevel().getBlockState(expected).is(Blocks.STONE), "no stone on top of the cloud at " + expected);
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void buildingSide(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        CloudCellPart part = part(helper, platform, new CloudLayout.Cell(0, 0));
        ServerPlayer player = builder(helper);
        platform.configure(player.getUUID(), platform.rootLayout());
        InteractionResult result = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(part.getBoundingBox().maxX - part.getX(), 0.1, 0.4));
        BlockPos expected = BlockPos.containing(part.getBoundingBox().maxX + 0.5, platform.surfaceY() - 0.5, part.getZ() + 0.4);
        helper.assertTrue(result.consumesAction(), "placing on the cloud side was not handled: " + result);
        helper.assertTrue(helper.getLevel().getBlockState(expected).is(Blocks.STONE), "no stone beside the cloud at " + expected);
        InteractionResult below = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(0.2, 0.0, 0.2));
        helper.assertFalse(below.consumesAction(), "placing on the cloud underside should be ignored");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void supportMarksPlayer(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        platform.configure(player.getUUID(), platform.rootLayout());
        Vec3 standing = helper.absoluteVec(new Vec3(3.0, 1.0, 3.0));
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

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 300)
    public static void islandRoundTrip(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 200)
    public static void islandBuildOrder(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 200)
    public static void islandBuildConflictDrops(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void islandFinishesOnStop(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void islandRefusedWhenObstructed(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void islandFileRoundTrip(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void islandRefusedOnGround(GameTestHelper helper) {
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

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        if (!(event.getServer() instanceof GameTestServer) && !Boolean.getBoolean("testkit.client")) {
            return;
        }
        List.of(SliServerConfig.MAX_REACH, SliServerConfig.DIRT_STRENGTH, SliServerConfig.PLANK_STRENGTH, SliServerConfig.STONE_STRENGTH,
                        SliServerConfig.METAL_STRENGTH, SliServerConfig.LOG_STRENGTH, SliServerConfig.FENCE_STRENGTH, SliServerConfig.SLAB_STRENGTH,
                        SliServerConfig.STONE_HANG, SliServerConfig.PLANK_HANG, SliServerConfig.METAL_HANG, SliServerConfig.LOG_HANG,
                        SliServerConfig.FENCE_HANG, SliServerConfig.CHAIN_HANG, SliServerConfig.STONE_DROP, SliServerConfig.PLANK_DROP,
                        SliServerConfig.METAL_DROP, SliServerConfig.LOG_DROP, SliServerConfig.FENCE_DROP, SliServerConfig.CHAIN_DROP,
                        SliServerConfig.WARNING_TICKS)
                .forEach(value -> value.set(value.getDefault()));
        SliServerConfig.DEBRIS_DAMAGE.set(SliServerConfig.DEFAULT_DEBRIS_DAMAGE);
        SliServerConfig.SKY_HEIGHT.set(TEST_SKY_HEIGHT);
        SliServerConfig.COLUMN_LOAD.set(TEST_COLUMN_LOAD);
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void weightValues(GameTestHelper helper) {
        helper.assertValueEqual(12, CloudWeights.weight(Blocks.IRON_BLOCK.defaultBlockState()), "iron block weight (data map)");
        helper.assertValueEqual(12, CloudWeights.weight(Blocks.GOLD_BLOCK.defaultBlockState()), "gold block weight (data map)");
        helper.assertValueEqual(6, CloudWeights.weight(Blocks.ENDER_CHEST.defaultBlockState()), "ender chest weight (data map)");
        helper.assertValueEqual(1, CloudWeights.weight(Blocks.DIRT.defaultBlockState()), "dirt weight (hardness)");
        helper.assertValueEqual(3, CloudWeights.weight(Blocks.STONE.defaultBlockState()), "stone weight (hardness)");
        helper.assertValueEqual(20, CloudWeights.weight(Blocks.OBSIDIAN.defaultBlockState()), "obsidian weight (clamped hardness)");
        helper.assertValueEqual(20, CloudWeights.weight(Blocks.BEDROCK.defaultBlockState()), "bedrock weight (unbreakable)");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void weightHeavySinks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = spawnIslandPlatform(helper, UUID.randomUUID(), ISLAND_ORIGIN).anchor();
        level.setBlockAndUpdate(anchor, Blocks.IRON_BLOCK.defaultBlockState());
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getBlockState(anchor).isAir(), "the iron block is still on the cloud");
            helper.assertTrue(level.getBlockState(anchor.below()).is(Blocks.IRON_BLOCK), "the iron block did not land below the cloud");
        });
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void weightLightStays(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void weightHangingFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = spawnIslandPlatform(helper, UUID.randomUUID(), ISLAND_ORIGIN).anchor();
        BlockPos hanging = anchor.east(2);
        level.setBlockAndUpdate(hanging, Blocks.STONE.defaultBlockState());
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getBlockState(hanging).isAir(), "a block beside the cloud is still hanging");
            helper.assertTrue(level.getBlockState(hanging.below()).is(Blocks.STONE), "the hanging block did not fall like sand");
        });
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void weightScaffolding(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void weightColumnOverload(GameTestHelper helper) {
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

    private static final Vec3 CREATION_START = new Vec3(2.5, 13.0, 2.5);

    private static ServerPlayer bottleUser(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 start = helper.absoluteVec(CREATION_START);
        player.setPos(start.x, start.y, start.z);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get()));
        return player;
    }

    private static boolean launchFromBelow(ServerPlayer player) {
        SliServerConfig.SKY_HEIGHT.set(Mth.floor(player.getY()) + 1);
        try {
            return CloudCreation.start(player, InteractionHand.MAIN_HAND);
        } finally {
            SliServerConfig.SKY_HEIGHT.set(TEST_SKY_HEIGHT);
        }
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void bottleRefusedAtCloudHeight(GameTestHelper helper) {
        ServerPlayer player = bottleUser(helper);
        helper.assertFalse(CloudCreation.start(player, InteractionHand.MAIN_HAND), "the bottle launched at cloud height");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "bottles left in hand");
        helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "a refused bottle started a launch");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void craftingReturnsBottles(GameTestHelper helper) {
        ItemStack bottle = new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get());
        ItemStack copper = new ItemStack(Items.COPPER_INGOT);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        assertBottlesBack(helper, "cloud_boots", CraftingInput.of(3, 1, List.of(new ItemStack(Items.LEATHER_BOOTS), bottle.copy(), bottle.copy())), 2);
        assertBottlesBack(helper, "copper_sky_hook", CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, copper.copy(), ItemStack.EMPTY,
                copper.copy(), ItemStack.EMPTY, copper.copy(),
                ItemStack.EMPTY, bottle.copy(), ItemStack.EMPTY)), 1);
        assertBottlesBack(helper, "iron_sky_hook", CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, iron.copy(), ItemStack.EMPTY,
                iron.copy(), ItemStack.EMPTY, iron.copy(),
                ItemStack.EMPTY, bottle.copy(), ItemStack.EMPTY)), 1);
        helper.succeed();
    }

    private static void assertBottlesBack(GameTestHelper helper, String recipe, CraftingInput input, int expected) {
        ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, SkyLinealIndustry.id(recipe));
        RecipeHolder<?> holder = helper.getLevel().getServer().getRecipeManager().byKey(key)
                .orElseThrow(() -> helper.assertionException("no recipe " + key));
        if (!(holder.value() instanceof CraftingRecipe crafting)) {
            throw helper.assertionException(recipe + " is not a crafting recipe");
        }
        helper.assertTrue(crafting.matches(input, helper.getLevel()), "the test grid does not match " + recipe);
        int bottles = crafting.getRemainingItems(input).stream().filter(stack -> stack.is(Items.GLASS_BOTTLE)).mapToInt(ItemStack::getCount).sum();
        helper.assertValueEqual(bottles, expected, "glass bottles left by " + recipe);
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void bottlingACloud(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        CloudLayout.Cell core = new CloudLayout.Cell(0, 0);
        int density = platform.densityAt(core);
        CloudLayout layout = platform.layout();
        CloudCellPart part = part(helper, platform, core);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 2));
        InteractionResult result = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(0.3, CloudLayout.THICKNESS, 0.3));
        helper.assertTrue(result.consumesAction(), "filling a bottle from the cloud was not handled: " + result);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "glass bottles left in hand");
        helper.assertTrue(hasBottle(player), "no cloud in a bottle in the inventory");
        helper.assertTrue(platform.layout().equals(layout), "bottling changed the cloud's cells");
        helper.assertValueEqual(platform.densityAt(core), density, "core cell density");
        helper.succeed();
    }

    private static boolean hasBottle(ServerPlayer player) {
        return player.getInventory().contains(new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get()));
    }

    private static int glass(ServerPlayer player) {
        return player.getInventory().countItem(Items.GLASS_BOTTLE);
    }

    private static boolean inPhase(ServerPlayer player, CloudCreation.Phase phase) {
        return CloudCreation.phase(player.getUUID()).filter(phase::equals).isPresent();
    }

    private static boolean ownsCloud(GameTestHelper helper, ServerPlayer player) {
        return CloudPlatforms.all(helper.getLevel()).stream().anyMatch(platform -> platform.owner().filter(player.getUUID()::equals).isPresent());
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.creation_forms", timeoutTicks = 200)
    public static void creationFormsAndLands(GameTestHelper helper) {
        ServerPlayer player = bottleUser(helper);
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the bottle was not taken");
        helper.assertTrue(CloudCreation.boosting(player.getUUID()), "the launch gave no boost");
        helper.assertTrue(player.getEffect(MobEffects.LEVITATION) == null, "the launch used levitation");
        helper.assertTrue(SkyFlight.has(player, SkyFlight.LAUNCH) && !player.getAbilities().flying, "the boost is not exempt from the flying kick, or let the player fly");
        CloudPlatformEntity[] formed = new CloudPlatformEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(inPhase(player, CloudCreation.Phase.FORMING), "the cloud never formed"))
                .thenExecute(() -> {
                    formed[0] = CloudCreation.forming(player.getUUID()).orElseThrow();
                    double expected = Math.floor(player.getY()) - CloudCreation.FORM_DEPTH;
                    helper.assertTrue(Math.abs(formed[0].surfaceY() - expected) < 1.0E-6, "the cloud surface is at " + formed[0].surfaceY() + ", not " + expected);
                    helper.assertTrue(formed[0].formation(0.0F) > 0.0F, "the cloud is not fading in");
                    helper.assertFalse(CloudCreation.boosting(player.getUUID()), "the boost is still on");
                    helper.assertFalse(SkyFlight.has(player, SkyFlight.LAUNCH), "the launch flight allowance outlived the boost");
                    helper.assertTrue(player.getEffect(MobEffects.SLOW_FALLING) != null, "no slow falling while the cloud forms");
                    player.setPos(player.getX(), formed[0].surfaceY(), player.getZ());
                    player.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "landing did not finish the creation"))
                .thenExecute(() -> {
                    helper.assertFalse(formed[0].isRemoved(), "the cloud vanished after landing");
                    helper.assertFalse(hasBottle(player), "the bottle came back after a successful landing");
                    helper.assertTrue(player.getEffect(MobEffects.SLOW_FALLING) == null, "slow falling stayed on");
                    formed[0].discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.creation_blocked", timeoutTicks = 500)
    public static void creationBlockedFallsBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = bottleUser(helper);
        int feet = (int) Math.floor(player.getY());
        BlockPos anchor = CloudPlatforms.anchorFor(player.getX(), feet - CloudCreation.FORM_DEPTH - CloudLayout.THICKNESS, player.getZ());
        BlockPos block = new BlockPos(anchor.getX(), feet, anchor.getZ());
        level.setBlockAndUpdate(block, Blocks.BEDROCK.defaultBlockState());
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch");
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> helper.assertFalse(ownsCloud(helper, player), "a cloud formed into a blocked space"))
                .thenWaitUntil(() -> helper.assertTrue(inPhase(player, CloudCreation.Phase.FALLING_BACK), "the blocked launch never gave up"))
                .thenExecute(() -> {
                    helper.assertFalse(ownsCloud(helper, player), "a cloud formed into a blocked space");
                    float health = player.getHealth();
                    helper.assertFalse(player.causeFallDamage(40.0, 1.0F, level.damageSources().fall()), "the fall back still hurt");
                    helper.assertTrue(player.getHealth() == health, "the fall back took health");
                    helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "landing did not end the creation");
                    helper.assertTrue(hasBottle(player), "the bottle was not given back");
                    helper.assertValueEqual(glass(player), 0, "glass bottles after a launch that failed");
                    level.removeBlock(block, false);
                })
                .thenSucceed();
    }

    private static CloudPlatformEntity neighbour(GameTestHelper helper, UUID owner) {
        Vec3 at = helper.absoluteVec(new Vec3(5.0, 17.75, 1.0));
        return CloudPlatforms.spawn(helper.getLevel(), owner, smallLayout(), at.x, at.y, at.z);
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.creation_near_a_stranger", timeoutTicks = 500)
    public static void creationKeepsAwayFromOtherClouds(GameTestHelper helper) {
        ServerPlayer player = bottleUser(helper);
        CloudPlatformEntity stranger = neighbour(helper, UUID.randomUUID());
        helper.assertFalse(launchFromBelow(player), "a new cloud was started under a stranger's cloud");
        helper.assertTrue(hasBottle(player), "the refused launch took the bottle");
        stranger.discard();
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch with no cloud around");
        CloudPlatformEntity late = neighbour(helper, UUID.randomUUID());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(inPhase(player, CloudCreation.Phase.FALLING_BACK), "the launch next to a stranger's cloud never gave up"))
                .thenExecute(() -> {
                    helper.assertFalse(ownsCloud(helper, player), "a cloud formed next to a stranger's cloud");
                    helper.assertFalse(player.causeFallDamage(40.0, 1.0F, helper.getLevel().damageSources().fall()), "the fall back hurt");
                    helper.assertTrue(hasBottle(player), "the bottle was not given back");
                    late.discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.travel_hops_onto_a_friend", timeoutTicks = 200)
    public static void launchHopsOntoANearbyFriendsCloud(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = bottleUser(helper);
        UUID id = player.getUUID();
        UUID friend = UUID.randomUUID();
        CloudPlatformEntity cloud = neighbour(helper, friend);
        CloudHomes.Home home = new CloudHomes.Home(level.dimension(), cloud.anchor().offset(5000, 0, 0));
        CloudHomes.get(level.getServer()).record(id, home);
        CloudAccess.set(level.getServer(), friend, new Guest(id, "guest", Access.VISIT));
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch under a friend's cloud");
        helper.assertValueEqual(CloudCreation.mode(id), Optional.of(CloudCreation.Mode.TRAVEL), "launch under a friend's cloud");
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(player.position().distanceTo(cloud.position()) < 48.0, "the launch went to the own cloud: " + player.position());
                    player.setPos(cloud.getX() + 1.0, cloud.surfaceY(), cloud.getZ() + 1.0);
                    player.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(id).isEmpty(), "landing on the friend's cloud did not end the launch"))
                .thenExecute(() -> {
                    helper.assertFalse(ownsCloud(helper, player), "the hop made a cloud");
                    helper.assertFalse(hasBottle(player), "the bottle came back after a hop");
                    helper.assertValueEqual(CloudHomes.get(level.getServer()).find(id), Optional.of(home), "own cloud after a hop");
                    CloudHomes.get(level.getServer()).forget(id, home);
                    cloud.discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void carryOnCannotPickUpClouds(GameTestHelper helper) {
        TagKey<EntityType<?>> refused = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("carryon", "entity_blacklist"));
        helper.assertTrue(SliEntities.CLOUD_PLATFORM.is(refused), "Carry On can pick up clouds");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.creation_miss", timeoutTicks = 200)
    public static void creationMissDissolves(GameTestHelper helper) {
        ServerPlayer player = bottleUser(helper);
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch");
        CloudPlatformEntity[] formed = new CloudPlatformEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(inPhase(player, CloudCreation.Phase.FORMING), "the cloud never formed"))
                .thenExecute(() -> {
                    formed[0] = CloudCreation.forming(player.getUUID()).orElseThrow();
                    player.setPos(player.getX(), formed[0].surfaceY() - CloudCreation.MISS_DEPTH - 1.0, player.getZ());
                })
                .thenWaitUntil(() -> helper.assertTrue(inPhase(player, CloudCreation.Phase.FALLING_BACK), "missing the cloud did not count as a fall back"))
                .thenExecute(() -> {
                    helper.assertTrue(formed[0].isRemoved(), "the missed cloud did not dissolve");
                    helper.assertFalse(hasBottle(player), "the bottle came back before landing");
                    player.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "touching the ground did not end the creation"))
                .thenExecute(() -> helper.assertTrue(hasBottle(player), "the bottle was not given back"))
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.creation_rebuilds", timeoutTicks = 200)
    public static void creationRebuildsStoredIsland(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = bottleUser(helper);
        UUID owner = player.getUUID();
        SavedIsland island = new SavedIsland(smallLayout(), List.of(new SavedIsland.Entry(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), null)));
        try {
            Islands.save(level.getServer(), owner, island);
        } catch (IOException exception) {
            throw helper.assertionException("could not save the test island: " + exception);
        }
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(inPhase(player, CloudCreation.Phase.FORMING), "the cloud never formed"))
                .thenExecute(() -> {
                    CloudPlatformEntity platform = CloudCreation.forming(owner).orElseThrow();
                    helper.assertTrue(platform.layout().equals(smallLayout()), "the cloud did not take the stored island's shape");
                    IslandJobs.finish(owner);
                    helper.assertTrue(level.getBlockState(platform.anchor()).is(Blocks.STONE), "the stored island was not rebuilt on the new cloud");
                    helper.assertFalse(Islands.hasSaved(level.getServer(), owner), "the island file is still there");
                    level.removeBlock(platform.anchor(), false);
                    platform.discard();
                })
                .thenSucceed();
    }

    private static final Vec3 OWN_CLOUD = new Vec3(1.0, 9.75, 1.0);

    private static CloudPlatformEntity ownCloud(GameTestHelper helper, ServerPlayer player) {
        Vec3 at = helper.absoluteVec(OWN_CLOUD);
        return CloudPlatforms.spawn(helper.getLevel(), player.getUUID(), smallLayout(), at.x, at.y, at.z);
    }

    private static long ownedClouds(GameTestHelper helper, ServerPlayer player) {
        return CloudPlatforms.all(helper.getLevel()).stream().filter(platform -> platform.owner().filter(player.getUUID()::equals).isPresent()).count();
    }

    private static ItemStack wearBoots(ServerPlayer player) {
        ItemStack boots = new ItemStack(SliItems.CLOUD_BOOTS.get());
        player.setItemSlot(EquipmentSlot.FEET, boots);
        return boots;
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.travel_lands_on_own_cloud", timeoutTicks = 200)
    public static void travelLandsOnOwnCloud(GameTestHelper helper) {
        ServerPlayer player = bottleUser(helper);
        CloudPlatformEntity cloud = ownCloud(helper, player);
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch");
        helper.assertTrue(CloudCreation.mode(player.getUUID()).filter(CloudCreation.Mode.TRAVEL::equals).isPresent(), "an owner's launch did not travel");
        helper.assertTrue(CloudCreation.boosting(player.getUUID()) && player.getEffect(MobEffects.LEVITATION) == null, "the travel launch gave no motion boost");
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(ownedClouds(helper, player) == 1, "the travel launch built another cloud");
                    player.setPos(player.getX(), cloud.surfaceY(), player.getZ());
                    player.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "landing on the own cloud did not end the launch"))
                .thenExecute(() -> {
                    helper.assertFalse(cloud.isRemoved(), "the own cloud vanished");
                    helper.assertFalse(hasBottle(player), "the bottle came back after a successful travel");
                    helper.assertValueEqual(glass(player), 1, "glass bottles after a successful travel");
                    helper.assertFalse(SkyFlight.has(player, SkyFlight.LAUNCH), "the boost stayed on");
                    helper.assertTrue(player.getEffect(MobEffects.SLOW_FALLING) == null, "the landing slow fall stayed on");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    ItemStack boots = wearBoots(player);
                    helper.assertFalse(NeoForge.EVENT_BUS.post(new LivingFallEvent(player, 20.0, 1.0F)).isCanceled(), "landing on the cloud used the boots");
                    helper.assertTrue(boots.getDamageValue() == 0, "landing on the cloud cost durability");
                    player.setOnGround(false);
                    player.setPos(player.getX(), cloud.surfaceY() - 6.0, player.getZ());
                    player.fallDistance = 6.0;
                    player.setOnGround(true);
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
                    helper.assertTrue(NeoForge.EVENT_BUS.post(new LivingFallEvent(player, 20.0, 1.0F)).isCanceled(), "falling off the cloud was not saved after the server saw the ground first");
                    helper.assertTrue(boots.getDamageValue() == CloudBoots.saveCost(boots), "falling off the cloud cost " + boots.getDamageValue());
                    cloud.discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.travel_saves_return_point")
    public static void travelSavesReturnPoint(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer builder = bottleUser(helper);
        helper.assertTrue(launchFromBelow(builder), "the bottle refused to launch without a cloud");
        helper.assertTrue(ReturnPoint.of(builder).isEmpty(), "building a first cloud saved a return point");

        ServerPlayer player = bottleUser(helper);
        CloudPlatformEntity cloud = ownCloud(helper, player);
        player.setYRot(37.5F);
        player.setXRot(-12.25F);
        Optional<ReturnPoint> left = Optional.of(new ReturnPoint(level.dimension(), player.position(), 37.5F, -12.25F));
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch");
        helper.assertValueEqual(ReturnPoint.of(player), left, "return point after a bottle launch");

        player.setPos(player.getX(), player.getY() + 3.0, player.getZ());
        player.setYRot(90.0F);
        helper.assertFalse(launchFromBelow(player), "launched twice at once");
        helper.assertValueEqual(ReturnPoint.of(player), left, "return point after a refused launch");

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        player.saveWithoutId(output);
        ServerPlayer loaded = helper.makeMockServerPlayerInLevel();
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
        helper.assertValueEqual(ReturnPoint.of(loaded), left, "return point after a save and load");

        ServerPlayer respawned = helper.makeMockServerPlayerInLevel();
        respawned.restoreFrom(player, false);
        helper.assertValueEqual(ReturnPoint.of(respawned), left, "return point after dying");

        ServerPlayer jumper = bottleUser(helper);
        CloudPlatformEntity jumperCloud = ownCloud(helper, jumper);
        helper.assertTrue(CloudCreation.startWithoutBottle(jumper), "the boots launch was refused");
        helper.assertValueEqual(ReturnPoint.of(jumper).map(ReturnPoint::position), Optional.of(jumper.position()), "return point after a boots launch");
        cloud.discard();
        jumperCloud.discard();
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.travel_miss_boots_save", timeoutTicks = 200)
    public static void travelMissBootsSave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = bottleUser(helper);
        CloudPlatformEntity cloud = ownCloud(helper, player);
        ItemStack boots = wearBoots(player);
        helper.assertTrue(launchFromBelow(player), "the bottle refused to launch");
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> player.setPos(player.getX(), cloud.surfaceY() - CloudCreation.MISS_DEPTH - 1.0, player.getZ()))
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "the missed launch never ended"))
                .thenExecute(() -> {
                    helper.assertFalse(cloud.isRemoved(), "a missed travel dissolved the own cloud");
                    helper.assertFalse(hasBottle(player), "a missed travel gave the bottle back");
                    helper.assertValueEqual(glass(player), 1, "glass bottles after a missed travel");
                    float health = player.getHealth();
                    helper.assertFalse(player.causeFallDamage(40.0, 1.0F, level.damageSources().fall()), "the boots did not save the fall");
                    helper.assertTrue(player.getHealth() == health, "the saved fall took health");
                    int cost = CloudBoots.saveCost(boots);
                    helper.assertTrue(cost == Mth.ceil(boots.getMaxDamage() * 0.25F), "the save cost is " + cost);
                    helper.assertTrue(boots.getDamageValue() == cost, "the boots lost " + boots.getDamageValue() + " durability, not " + cost);
                    player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
                    helper.assertFalse(NeoForge.EVENT_BUS.post(new LivingFallEvent(player, 40.0, 1.0F)).isCanceled(), "a fall from the clouds without boots was still saved");
                    cloud.discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.boots_charge_launches", timeoutTicks = 300)
    public static void bootsChargeLaunches(GameTestHelper helper) {
        ServerPlayer player = bottleUser(helper);
        ItemStack boots = wearBoots(player);
        player.setOnGround(true);
        CloudPlatformEntity[] formed = new CloudPlatformEntity[1];
        CloudBoots.chargeStart(player);
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertFalse(CloudBoots.chargeRelease(player), "a short charge launched");
                    helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "a short charge started a launch");
                    CloudBoots.chargeStart(player);
                })
                .thenIdle(CloudBoots.CHARGE_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(CloudBoots.chargeRelease(player), "a full charge did not launch");
                    helper.assertTrue(CloudCreation.mode(player.getUUID()).filter(CloudCreation.Mode.CREATE::equals).isPresent(), "a cloudless full charge did not create");
                    helper.assertTrue(boots.getDamageValue() == CloudBoots.JUMP_COST, "the jump cost " + boots.getDamageValue());
                    helper.assertTrue(hasBottle(player), "the boots jump used a bottle");
                })
                .thenWaitUntil(() -> helper.assertTrue(inPhase(player, CloudCreation.Phase.FORMING), "the boots launch never formed a cloud"))
                .thenExecute(() -> {
                    formed[0] = CloudCreation.forming(player.getUUID()).orElseThrow();
                    player.setPos(player.getX(), formed[0].surfaceY(), player.getZ());
                    player.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "landing did not end the boots launch"))
                .thenExecute(() -> {
                    helper.assertTrue(hasBottle(player), "a successful boots launch took a bottle");
                    formed[0].discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 40)
    public static void bootsIgnoreGroundFalls(GameTestHelper helper) {
        ServerPlayer player = bottleUser(helper);
        ItemStack boots = wearBoots(player);
        Vec3 ground = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        player.setPos(ground.x, ground.y, ground.z);
        player.setOnGround(true);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    player.setOnGround(false);
                    helper.assertFalse(NeoForge.EVENT_BUS.post(new LivingFallEvent(player, 20.0, 1.0F)).isCanceled(), "a fall that never left a cloud was saved");
                    helper.assertTrue(boots.getDamageValue() == 0, "a ground fall cost durability");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 200)
    public static void bootsRefuseCloudOrCover(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = bottleUser(helper);
        wearBoots(player);
        CloudPlatformEntity cloud = ownCloud(helper, player);
        player.setPos(player.getX(), cloud.surfaceY(), player.getZ());
        player.setOnGround(true);
        Vec3 covered = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        BlockPos roof = BlockPos.containing(covered).above(3);
        helper.assertFalse(CloudBoots.canLaunchFrom(player), "the boots would launch from on top of a cloud");
        CloudBoots.chargeStart(player);
        helper.startSequence()
                .thenIdle(CloudBoots.CHARGE_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(CloudBoots.chargeRelease(player), "a full charge launched from a cloud");
                    helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "a launch started on a cloud");
                    level.setBlockAndUpdate(roof, Blocks.BEDROCK.defaultBlockState());
                    player.setPos(covered.x, covered.y, covered.z);
                    helper.assertFalse(CloudBoots.canLaunchFrom(player), "the boots would launch under a roof");
                    player.setPos(player.getX(), cloud.surfaceY() + 12.0, player.getZ());
                    helper.assertTrue(CloudBoots.canLaunchFrom(player) == false, "high above the cloud still counts as over it");
                    player.setPos(covered.x, covered.y, covered.z);
                    CloudBoots.chargeStart(player);
                })
                .thenIdle(CloudBoots.CHARGE_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(CloudBoots.chargeRelease(player), "a full charge launched under a roof");
                    helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "a launch started under a roof");
                    level.removeBlock(roof, false);
                    cloud.discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 20)
    public static void bootsRecipe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack bottle = new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get());
        CraftingInput input = CraftingInput.of(2, 2, List.of(new ItemStack(Items.LEATHER_BOOTS), bottle.copy(), bottle.copy(), ItemStack.EMPTY));
        helper.assertTrue(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level)
                .filter(holder -> holder.id().identifier().equals(SkyLinealIndustry.id("cloud_boots")))
                .isPresent(), "leather boots and two bottles did not craft Cloud Boots");
        ItemStack boots = new ItemStack(SliItems.CLOUD_BOOTS.get());
        helper.assertTrue(boots.getMaxDamage() == 195, "the boots have " + boots.getMaxDamage() + " durability");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 300)
    public static void rocketCatchesCloud(GameTestHelper helper) {
        assertRocketDrops(helper, 20, SliItems.CLOUD_IN_A_BOTTLE.get(), Items.GLASS_BOTTLE);
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 300)
    public static void rocketAtTheLimit(GameTestHelper helper) {
        assertRocketDrops(helper, BottleRocketEntity.MAX_CLIMB, SliItems.CLOUD_IN_A_BOTTLE.get(), Items.GLASS_BOTTLE);
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 400)
    public static void rocketAboveSkyHeight(GameTestHelper helper) {
        assertRocketDrops(helper, -20, SliItems.CLOUD_IN_A_BOTTLE.get(), Items.GLASS_BOTTLE);
    }

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 300)
    public static void rocketFallsShort(GameTestHelper helper) {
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

    @GameTestCase(template = "testkit/empty_5x6x5", timeoutTicks = 20)
    public static void rocketRecipe(GameTestHelper helper) {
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
        helper.assertTrue(platform.layout().cells().contains(cell), "layout has no cell " + cell);
        double x = platform.getX() + (cell.x() + 0.5) * CloudLayout.CELL_SIZE;
        double z = platform.getZ() + (cell.z() + 0.5) * CloudLayout.CELL_SIZE;
        for (PartEntity<?> part : platform.getParts()) {
            if (part instanceof CloudCellPart cellPart && cellPart.isActive()
                    && cellPart.getBoundingBox().minX < x && x < cellPart.getBoundingBox().maxX
                    && cellPart.getBoundingBox().minZ < z && z < cellPart.getBoundingBox().maxZ) {
                return cellPart;
            }
        }
        throw helper.assertionException("no active part covers cell " + cell);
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
