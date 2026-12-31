package dev.leialoha.mods.sli.gametest;

import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.registry.SliEntities;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.condenser.CloudCondenserBlockEntity;
import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.condenser.CloudGrowth;
import dev.leialoha.mods.sli.platform.CloudClaims;
import dev.leialoha.mods.sli.platform.CloudHoles;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.sky.CloudMoves;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.leialoha.mods.sli.machine.SkyMachineBlock;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import dev.leialoha.mods.sli.weight.CloudGravity;
import io.netty.buffer.Unpooled;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class CondenserGameTests {
    private static final Vec3 CLOUD = new Vec3(12.0, 2.75, 12.0);
    private static final Vec3 WIDE_CLOUD = new Vec3(48.0, 6.75, 48.0);
    private static final Vec3 HUGE_CLOUD = new Vec3(100.0, 2.75, 100.0);
    private static final int FULL_CONDENSER = 3 * CloudCondensers.CELLS_PER_TIER;
    private static final int CLOUD_ONLY = 1;
    private static final int TIER = CloudCondensers.CELLS_PER_TIER;
    private static final int ALL = 10_000;

    private CondenserGameTests() {
    }

    private static CloudPlatformEntity cloud(GameTestHelper helper, UUID owner) {
        Vec3 at = helper.absoluteVec(CLOUD);
        return CloudPlatforms.spawn(helper.getLevel(), owner, new CloudLayout(List.of(new CloudLayout.Cell(0, 0))), at.x, at.y, at.z);
    }

    static void transformer(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, SliBlocks.BREEZE_TRANSFORMER.get().defaultBlockState().setValue(SkyMachineBlock.RUNNING, true));
    }

    private static CloudCondenserBlockEntity condenser(ServerLevel level, BlockPos pos, ItemStack... upgrades) {
        CloudCondenserBlockEntity condenser = windless(level, pos, upgrades);
        transformer(level, pos.south());
        return condenser;
    }

    static CloudCondenserBlockEntity windless(ServerLevel level, BlockPos pos, ItemStack... upgrades) {
        level.setBlockAndUpdate(pos, SliBlocks.CLOUD_CONDENSER.get().defaultBlockState());
        CloudCondenserBlockEntity condenser = (CloudCondenserBlockEntity) level.getBlockEntity(pos);
        for (int i = 0; i < upgrades.length; i++) {
            condenser.setItem(i, upgrades[i]);
        }
        return condenser;
    }

    private static boolean running(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getOptionalValue(SkyMachineBlock.RUNNING).orElse(false);
    }

    private static int withHoles(List<CloudLayout.Cell> root, List<CloudLayout.Cell> grown) {
        Set<CloudLayout.Cell> covered = new HashSet<>(root);
        covered.addAll(grown);
        return covered.size() + CloudHoles.enclosed(covered).size();
    }

    private static int cells(CloudPlatformEntity platform) {
        return platform.layout().cells().size();
    }

    private static int grownCells(CloudPlatformEntity platform, int budget) {
        List<CloudLayout.Cell> sequence = CloudCondensers.sequence(platform);
        return withHoles(platform.rootLayout().cells(), sequence.subList(0, Math.min(budget, sequence.size())));
    }

    private static ItemStack expansion() {
        return new ItemStack(SliItems.CLOUD_EXPANSION.get());
    }

    private static ItemStack density() {
        return new ItemStack(SliItems.CLOUD_DENSITY.get());
    }

    private static ServerPlayer survivor(GameTestHelper helper, BlockPos anchor) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(anchor.getX() + 0.5, anchor.getY() + 3.0, anchor.getZ() + 0.5);
        return player;
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_stopped_under_cover", timeoutTicks = 200, skyAccess = true)
    public static void stoppedUnderCover(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = CloudPlatforms.spawn(level, UUID.randomUUID(),
                new CloudLayout(List.of(new CloudLayout.Cell(0, 0), new CloudLayout.Cell(1, 0))), helper.absoluteVec(CLOUD).x, helper.absoluteVec(CLOUD).y, helper.absoluteVec(CLOUD).z);
        BlockPos condenserAt = platform.anchor().east(2);
        condenser(level, condenserAt);
        level.setBlockAndUpdate(condenserAt.above(), Blocks.GLASS.defaultBlockState());
        helper.runAfterDelay(CloudCondensers.GROWTH_TICKS + 20, () -> {
            helper.assertFalse(running(level, condenserAt), "a covered condenser is running");
            helper.assertValueEqual(0, platform.grown(), "a covered condenser grew the cloud");
            level.setBlockAndUpdate(condenserAt.above(), Blocks.AIR.defaultBlockState());
            helper.succeedWhen(() -> {
                helper.assertTrue(running(level, condenserAt), "the condenser did not start once uncovered");
                helper.assertTrue(platform.grown() > 0, "no growth once uncovered");
            });
        });
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_unconnected_falls", skyAccess = true)
    public static void unconnectedFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        BlockPos strayCondenser = platform.anchor().west(6);
        condenser(level, strayCondenser);
        helper.runAfterDelay(CloudCondensers.GROWTH_TICKS + 20, () -> {
            helper.assertValueEqual(CLOUD_ONLY, cells(platform), "cells after unconnected machines");
            helper.assertFalse(level.getBlockState(strayCondenser).is(SliBlocks.CLOUD_CONDENSER.get()), "the unconnected condenser is still hanging");
            helper.succeed();
        });
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_grows_gradually", timeoutTicks = 600, skyAccess = true)
    public static void growsGradually(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        condenser(level, platform.anchor());
        List<CloudLayout.Cell> sequence = CloudCondensers.sequence(platform);
        int[] first = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(CLOUD_ONLY + 1, cells(platform), "the first grown cell"))
                .thenExecute(() -> {
                    helper.assertTrue(platform.covers(sequence.get(0)), "the first grown cell is not the first in the sequence");
                    first[0] = level.getServer().getTickCount();
                })
                .thenWaitUntil(() -> helper.assertValueEqual(CLOUD_ONLY + 2, cells(platform), "the second grown cell"))
                .thenExecute(() -> {
                    int gap = level.getServer().getTickCount() - first[0];
                    helper.assertTrue(gap >= CloudCondensers.GROWTH_TICKS - 1, "cells grew " + gap + " ticks apart");
                    helper.assertTrue(platform.covers(sequence.get(1)), "the second grown cell is not the second in the sequence");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_growth_is_seeded", timeoutTicks = 600, skyAccess = true)
    public static void growthIsSeeded(GameTestHelper helper) {
        CloudLayout root = CloudLayout.generate(42L, new UUID(1L, 2L));
        List<CloudLayout.Cell> sequence = CloudGrowth.sequence(42L, new UUID(1L, 2L), root);
        helper.assertValueEqual(sequence, CloudGrowth.sequence(42L, new UUID(1L, 2L), root), "the same seed grew differently");
        helper.assertFalse(sequence.equals(CloudGrowth.sequence(42L, new UUID(3L, 4L), root)), "a different player grew the same cloud");
        helper.assertTrue(sequence.size() >= 3 * TIER, "the sequence is shorter than the largest budget: " + sequence.size());
        Set<CloudLayout.Cell> seen = new HashSet<>(root.cells());
        int detached = 0;
        for (CloudLayout.Cell cell : sequence) {
            helper.assertFalse(seen.contains(cell), "a cell grew twice: " + cell);
            helper.assertTrue(CloudGrowth.withinReach(cell), "a cell grew out of reach: " + cell);
            boolean touches = seen.contains(new CloudLayout.Cell(cell.x() + 1, cell.z())) || seen.contains(new CloudLayout.Cell(cell.x() - 1, cell.z()))
                    || seen.contains(new CloudLayout.Cell(cell.x(), cell.z() + 1)) || seen.contains(new CloudLayout.Cell(cell.x(), cell.z() - 1));
            if (!touches) {
                detached++;
            }
            seen.add(cell);
        }
        helper.assertTrue(detached >= 4, "too few detached satellites: " + detached);
        int quarter = sequence.size() / 4;
        double early = sequence.subList(0, quarter).stream().mapToDouble(CondenserGameTests::radius).average().orElseThrow();
        double late = sequence.subList(sequence.size() - quarter, sequence.size()).stream().mapToDouble(CondenserGameTests::radius).average().orElseThrow();
        helper.assertTrue(early < late, "growth did not move outward: " + early + " then " + late);
        helper.succeed();
    }

    private static double radius(CloudLayout.Cell cell) {
        return Math.hypot(cell.x() + 0.5, cell.z() + 0.5);
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_budget_tiers", timeoutTicks = 600, skyAccess = true)
    public static void budgetTiers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        CloudCondenserBlockEntity condenser = condenser(level, platform.anchor());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SkyMachineMenu menu = (SkyMachineMenu) condenser.createMenu(0, player.getInventory(), player);
        helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND)), "the condenser takes items that are not upgrades");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(running(level, platform.anchor()), "the condenser never started"))
                .thenExecute(() -> platform.restoreGrowth(ALL))
                .thenWaitUntil(() -> helper.assertValueEqual(grownCells(platform, TIER), cells(platform), "cells with no upgrades"))
                .thenExecute(() -> {
                    condenser.setItem(0, expansion());
                    platform.restoreGrowth(ALL);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(grownCells(platform, 2 * TIER), cells(platform), "cells with one expansion"))
                .thenExecute(() -> {
                    condenser.setItem(1, expansion());
                    helper.assertFalse(menu.getSlot(2).mayPlace(expansion()), "a third expansion upgrade fits");
                    condenser.setItem(2, density());
                    condenser.setItem(3, density());
                    platform.restoreGrowth(ALL);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(grownCells(platform, 3 * TIER), cells(platform), "cells with two expansions"))
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_budgets_add", timeoutTicks = 600, skyAccess = true)
    public static void budgetsAdd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = CloudPlatforms.spawn(level, UUID.randomUUID(),
                new CloudLayout(List.of(new CloudLayout.Cell(0, 0), new CloudLayout.Cell(1, 0))), helper.absoluteVec(CLOUD).x, helper.absoluteVec(CLOUD).y, helper.absoluteVec(CLOUD).z);
        condenser(level, platform.anchor());
        condenser(level, platform.anchor().east(2));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(running(level, platform.anchor()) && running(level, platform.anchor().east(2)), "the condensers never started"))
                .thenExecute(() -> platform.restoreGrowth(ALL))
                .thenWaitUntil(() -> helper.assertValueEqual(grownCells(platform, 2 * TIER), cells(platform), "cells from two condensers"))
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_shrinks_on_removal", timeoutTicks = 600, skyAccess = true)
    public static void shrinksOnRemoval(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        BlockPos anchor = platform.anchor();
        condenser(level, anchor);
        BlockPos[] stone = new BlockPos[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(running(level, anchor), "the condenser never started"))
                .thenExecute(() -> platform.restoreGrowth(ALL))
                .thenWaitUntil(() -> helper.assertValueEqual(grownCells(platform, TIER), cells(platform), "cells before the removal"))
                .thenExecute(() -> {
                    CloudLayout.Cell grown = CloudCondensers.sequence(platform).get(0);
                    stone[0] = anchor.offset(grown.x() * 2, 0, grown.z() * 2);
                    level.setBlockAndUpdate(stone[0], Blocks.STONE.defaultBlockState());
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(stone[0]).is(Blocks.STONE), "stone on a grown cell fell while powered");
                    level.removeBlock(anchor, false);
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(CLOUD_ONLY, cells(platform), "cells once the condenser was removed");
                    helper.assertValueEqual(0, platform.grown(), "growth once the condenser was removed");
                    helper.assertFalse(level.getBlockState(stone[0]).is(Blocks.STONE), "stone on a removed cell stayed up");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_density", timeoutTicks = 600, skyAccess = true)
    public static void density(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        BlockPos anchor = platform.anchor();
        CloudCondenserBlockEntity condenser = condenser(level, anchor);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(running(level, anchor), "the condenser never started"))
                .thenExecute(() -> {
                    platform.restoreGrowth(ALL);
                    condenser.setItem(0, density());
                    condenser.setItem(1, density());
                    condenser.setItem(2, density());
                    helper.assertFalse(condenser.canPlaceItem(3, density()), "a fourth density upgrade fits");
                })
                .thenWaitUntil(() -> helper.assertValueEqual(3, platform.densityAt(new CloudLayout.Cell(0, 0)), "density on the root cell"))
                .thenExecute(() -> {
                    CloudLayout.Cell grown = CloudCondensers.sequence(platform).get(TIER - 1);
                    helper.assertValueEqual(3, platform.densityAt(grown), "density on the newest grown cell");
                    helper.assertValueEqual(8 + 3 * CloudCondensers.DENSITY_LIMIT_STEP, CloudGravity.blockLimit(level, anchor), "block limit on dense cloud");
                    helper.assertValueEqual(16 + 3 * CloudCondensers.DENSITY_LOAD_STEP, CloudGravity.columnLoad(level, anchor), "column load on dense cloud");
                    FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
                    CloudClaims.STREAM_CODEC.encode(buffer, platform.claims());
                    helper.assertValueEqual(platform.claims(), CloudClaims.STREAM_CODEC.decode(buffer), "claims after a network round trip");
                    for (int i = 0; i < CloudCondenserBlockEntity.SLOTS; i++) {
                        condenser.setItem(i, ItemStack.EMPTY);
                    }
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(0, platform.densityAt(new CloudLayout.Cell(0, 0)), "density once the upgrades came out");
                    helper.assertValueEqual(8, CloudGravity.blockLimit(level, anchor), "block limit once the upgrades came out");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_density_across_clouds", timeoutTicks = 600, skyAccess = true)
    public static void densityAcrossClouds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudLayout single = new CloudLayout(List.of(new CloudLayout.Cell(0, 0)));
        Vec3 at = helper.absoluteVec(CLOUD);
        CloudPlatformEntity dense = CloudPlatforms.spawn(level, UUID.randomUUID(), single, at.x, at.y, at.z);
        CloudPlatforms.spawn(level, UUID.randomUUID(), single, at.x + 6.0, at.y, at.z);
        BlockPos anchor = dense.anchor();
        CloudCondenserBlockEntity condenser = condenser(level, anchor, density(), density(), density());
        BlockPos start = anchor.east().above();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(3, dense.densityAt(new CloudLayout.Cell(0, 0)), "density on the first cloud"))
                .thenExecute(() -> {
                    level.setBlockAndUpdate(start.below(), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(start.east(5).below(), Blocks.STONE.defaultBlockState());
                    for (int i : new int[] {0, 5, 1, 2, 3, 4}) {
                        level.setBlockAndUpdate(start.east(i), Blocks.STONE.defaultBlockState());
                    }
                    for (int i = 1; i <= 4; i++) {
                        level.setBlockAndUpdate(start.east(i).above(), Blocks.OBSIDIAN.defaultBlockState());
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    for (int i = 0; i <= 5; i++) {
                        helper.assertTrue(level.getBlockState(start.east(i)).is(Blocks.STONE), "the platform fell while one cloud was dense, at " + i);
                    }
                    for (int i = 0; i < CloudCondenserBlockEntity.SLOTS; i++) {
                        condenser.setItem(i, ItemStack.EMPTY);
                    }
                })
                .thenWaitUntil(() -> helper.assertValueEqual(0, dense.densityAt(new CloudLayout.Cell(0, 0)), "density once the upgrades came out"))
                .thenIdle(60)
                .thenExecute(() -> {
                    for (int i : new int[] {0, 5}) {
                        helper.assertTrue(level.getBlockState(start.east(i)).is(Blocks.STONE), "too much of the platform fell, at " + i);
                    }
                    for (int i = 1; i <= 4; i++) {
                        helper.assertFalse(level.getBlockState(start.east(i)).is(Blocks.STONE), "the overloaded span is still hanging at " + i);
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.condenser_survives_dissolve", timeoutTicks = 600, skyAccess = true)
    public static void survivesDissolve(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        Vec3 spawnAt = helper.absoluteVec(WIDE_CLOUD);
        CloudPlatformEntity platform = CloudPlatforms.spawn(level, owner, new CloudLayout(List.of(new CloudLayout.Cell(0, 0))), spawnAt.x, spawnAt.y, spawnAt.z);
        BlockPos anchor = platform.anchor();
        condenser(level, anchor, expansion(), density());
        CloudPlatforms.Outcome[] placed = new CloudPlatforms.Outcome[1];
        CloudPlatforms.Outcome[] dissolved = new CloudPlatforms.Outcome[1];
        int[] expected = new int[1];
        int[] growth = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(running(level, anchor), "the condenser never started"))
                .thenExecute(() -> {
                    platform.restoreGrowth(ALL);
                    expected[0] = grownCells(platform, 2 * TIER);
                    growth[0] = Math.min(2 * TIER, CloudCondensers.sequence(platform).size());
                })
                .thenWaitUntil(() -> helper.assertValueEqual(expected[0], cells(platform), "cells before the dissolve"))
                .thenExecute(() -> {
                    dissolved[0] = CloudPlatforms.dissolve(platform, anchor.getY() - 1);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(dissolved[0].succeeded(), "dissolving was refused: " + dissolved[0]);
                    helper.assertFalse(IslandJobs.busy(owner), "the break has not finished");
                })
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(anchor).isAir(), "the condenser outlived the dissolve");
                    Vec3 at = helper.absoluteVec(WIDE_CLOUD);
                    placed[0] = CloudPlatforms.place(level, owner, new CloudLayout(List.of(new CloudLayout.Cell(5, 5))), at.x, at.y, at.z);
                    helper.assertTrue(placed[0].succeeded(), "placing the cloud was refused: " + placed[0]);
                    helper.assertValueEqual(CLOUD_ONLY, placed[0].platform().rootLayout().cells().size(), "the saved root layout grew");
                    helper.assertValueEqual(growth[0], placed[0].platform().grown(), "growth after the rebuild");
                })
                .thenWaitUntil(() -> helper.assertFalse(IslandJobs.busy(owner), "the build has not finished"))
                .thenWaitUntil(() -> {
                    helper.assertTrue(placed[0] != null && placed[0].succeeded(), "the cloud was not placed again");
                    BlockPos rebuilt = placed[0].platform().anchor();
                    helper.assertTrue(level.getBlockEntity(rebuilt) instanceof CloudCondenserBlockEntity condenser && condenser.expansions() == 1 && condenser.densities() == 1,
                            "the condenser came back without its upgrades");
                    helper.assertValueEqual(expected[0], cells(placed[0].platform()), "cells after the rebuild");
                    helper.assertValueEqual(1, placed[0].platform().densityAt(new CloudLayout.Cell(0, 0)), "density after the rebuild");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_islands_are_seeded", skyAccess = true)
    public static void islandsAreSeeded(GameTestHelper helper) {
        UUID owner = new UUID(5L, 6L);
        List<CloudGrowth.Island> islands = CloudGrowth.islands(42L, owner);
        helper.assertValueEqual(islands, CloudGrowth.islands(42L, owner), "the same seed placed islands differently");
        helper.assertFalse(islands.equals(CloudGrowth.islands(42L, new UUID(7L, 8L))), "a different player got the same islands");
        helper.assertValueEqual(CloudGrowth.ISLANDS, islands.size(), "island count");
        for (CloudGrowth.Island island : islands) {
            double distance = Math.hypot(island.offset().getX(), island.offset().getZ());
            helper.assertTrue(distance >= CloudGrowth.ISLAND_MIN_DISTANCE - 1 && distance <= CloudGrowth.ISLAND_MAX_DISTANCE + 1,
                    "island " + island.index() + " sits " + distance + " blocks out");
            helper.assertTrue(island.offset().getY() >= CloudGrowth.ISLAND_MIN_RISE && island.offset().getY() <= CloudGrowth.ISLAND_MAX_RISE,
                    "island " + island.index() + " rises " + island.offset().getY());
            helper.assertValueEqual(CloudGrowth.ISLAND_CELLS, island.cells().size(), "cells on island " + island.index());
            helper.assertValueEqual(new CloudLayout.Cell(0, 0), island.cells().get(0), "the first cell of island " + island.index());
            helper.assertValueEqual(island.cells().size(), new HashSet<>(island.cells()).size(), "a cell repeats on island " + island.index());
            helper.assertTrue(island.cells().stream().allMatch(CloudGrowth::withinIsland), "island " + island.index() + " spreads too far");
        }
        helper.succeed();
    }

    private static CloudPlatformEntity bigRoot(GameTestHelper helper, UUID owner, Vec3 where) {
        Vec3 at = helper.absoluteVec(where);
        return CloudPlatforms.spawn(helper.getLevel(), owner, new CloudLayout(List.of(new CloudLayout.Cell(-1, -1), new CloudLayout.Cell(0, -1),
                new CloudLayout.Cell(-1, 0), new CloudLayout.Cell(0, 0))), at.x, at.y, at.z);
    }

    private static List<BlockPos> condensers(ServerLevel level, CloudPlatformEntity platform, int count) {
        List<BlockPos> placed = new java.util.ArrayList<>();
        BlockPos anchor = platform.anchor();
        for (int i = 0; i < count; i++) {
            BlockPos pos = anchor.offset(i % 4 - 2, 0, i / 4 - 2);
            windless(level, pos, expansion(), expansion());
            placed.add(pos);
        }
        Set<BlockPos> around = new java.util.LinkedHashSet<>();
        for (BlockPos pos : placed) {
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                around.add(pos.relative(side));
            }
        }
        around.removeAll(placed);
        around.removeIf(pos -> !platform.covers(platform.cellAt(pos.getX(), pos.getZ())));
        around.stream().limit((count + 1) / 2).forEach(pos -> transformer(level, pos));
        return placed;
    }

    private static int condensersFor(CloudPlatformEntity platform, int growth) {
        return Math.min(16, (growth + FULL_CONDENSER - 1) / FULL_CONDENSER);
    }

    private static @org.jspecify.annotations.Nullable CloudPlatformEntity island(CloudPlatformEntity main, int index) {
        return main.islands().stream().filter(island -> island.islandIndex() == index).findFirst().orElse(null);
    }

    @GameTestCase(template = "huge_sky", batch = "sli.condenser_islands_grow_after_main", timeoutTicks = 1200, skyAccess = true)
    public static void islandsGrowAfterMain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity main = bigRoot(helper, UUID.randomUUID(), HUGE_CLOUD);
        int mainGrowth = CloudCondensers.sequence(main).size();
        List<BlockPos> placed = condensers(level, main, condensersFor(main, mainGrowth + CloudGrowth.ISLAND_CELLS + 1));
        int budget = placed.size() * FULL_CONDENSER;
        BlockPos[] stone = new BlockPos[1];
        helper.startSequence()
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, placed.stream().allMatch(pos -> running(level, pos)), "the condensers never started"))
                .thenExecute(() -> {
                    main.restoreGrowth(mainGrowth);
                    helper.assertValueEqual(0, CloudCondensers.islandCount(main, 0, mainGrowth), "an island grew before the main cloud was full");
                    main.restoreGrowth(ALL);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(island(main, 0) != null, "the first island never appeared");
                    for (int i = 0; i < CloudGrowth.ISLANDS; i++) {
                        int want = Math.clamp(budget - mainGrowth - i * CloudGrowth.ISLAND_CELLS, 0, CloudGrowth.ISLAND_CELLS);
                        CloudPlatformEntity found = island(main, i);
                        int expected = found == null ? want
                                : withHoles(found.rootLayout().cells(), CloudCondensers.islands(main).get(i).cells().subList(0, want));
                        helper.assertValueEqual(found == null ? 0 : cells(found), expected, "cells on island " + i);
                    }
                    helper.assertValueEqual(cells(main), withHoles(main.rootLayout().cells(), CloudCondensers.sequence(main).subList(0, mainGrowth)),
                            "cells on the main cloud");
                })
                .thenExecute(() -> {
                    CloudPlatformEntity one = island(main, 0);
                    CloudGrowth.Island seeded = CloudCondensers.islands(main).get(0);
                    helper.assertValueEqual(main.anchor().offset(seeded.offset()), one.anchor(), "the first island is not where its seed puts it");
                    stone[0] = one.anchor();
                    level.setBlockAndUpdate(stone[0], Blocks.STONE.defaultBlockState());
                    condenser(level, one.anchor().east());
                })
                .thenWaitUntil(() -> helper.assertValueEqual(budget + CloudCondensers.CELLS_PER_TIER, CloudCondensers.power(main).budget(),
                        "a condenser on an island does not count"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(stone[0]).is(Blocks.STONE), "stone on the island fell while it was powered");
                    placed.forEach(pos -> level.removeBlock(pos, false));
                })

                .thenWaitUntil(() -> {
                    helper.assertTrue(main.islands().isEmpty(), "islands outlived their condensers");
                    helper.assertValueEqual(4, cells(main), "cells on the main cloud once the condensers were removed");
                    helper.assertFalse(level.getBlockState(stone[0]).is(Blocks.STONE), "stone on a removed island stayed up");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "huge_sky", batch = "sli.condenser_islands_move", timeoutTicks = 1600, skyAccess = true)
    public static void islandsMoveToTheClouds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = CloudsDimension.get(level.getServer());
        net.minecraft.server.level.ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        CloudPlatformEntity main = bigRoot(helper, owner.getUUID(), HUGE_CLOUD);
        BlockPos anchor = main.anchor();
        owner.setNoGravity(true);
        owner.setPos(anchor.getX(), anchor.getY() + 3.0, anchor.getZ());
        List<BlockPos> placed = condensers(level, main, condensersFor(main, CloudCondensers.sequence(main).size() + CloudGrowth.ISLAND_CELLS));
        BlockPos[] winds = new BlockPos[1];
        BlockPos[] stone = new BlockPos[1];
        int[] grown = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, placed.stream().allMatch(pos -> running(level, pos)), "the condensers never started"))
                .thenExecute(() -> main.restoreGrowth(ALL))
                .thenWaitUntil(() -> helper.assertTrue(island(main, 0) != null && cells(island(main, 0)) > 1, "the first island never appeared"))
                .thenExecute(() -> {
                    stone[0] = island(main, 0).anchor();
                    level.setBlockAndUpdate(stone[0], Blocks.STONE.defaultBlockState());
                    winds[0] = BlockPos.betweenClosedStream(anchor.offset(-20, 0, 5), anchor.offset(20, 0, 20)).map(BlockPos::immutable)
                            .filter(pos -> java.util.stream.IntStream.range(0, 3).allMatch(i -> main.covers(main.cellAt(pos.getX() + i, pos.getZ()))))
                            .findFirst().orElseThrow();
                    CloudsGameTests.machines(level, winds[0], 2);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(placed.stream().allMatch(pos -> running(level, pos)), "a condenser stopped before moving");
                    grown[0] = main.grown();
                    helper.assertValueEqual(CloudMoves.start(owner, winds[0]).getString(), "", "refusal");
                })
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, owner.level() == clouds, "the cloud did not move"))
                .thenIdle(80)
                .thenExecute(() -> {
                    CloudPlatformEntity moved = CloudPlatforms.all(clouds).stream()
                            .filter(cloud -> cloud.owner().filter(owner.getUUID()::equals).isPresent()).findFirst().orElseThrow();
                    helper.assertValueEqual(moved.grown(), grown[0], "growth after moving");
                    helper.assertTrue(island(moved, 0) != null && island(moved, 0).anchor().equals(stone[0]), "the island did not move");
                    helper.assertTrue(clouds.getBlockState(stone[0]).is(Blocks.STONE), "the stone fell off the moved island");
                    helper.assertTrue(level.getBlockState(stone[0]).isAir(), "the stone was copied");
                    helper.assertTrue(placed.stream().allMatch(pos -> running(clouds, pos)), "a condenser stopped after moving");
                    BlockPos.betweenClosed(anchor.offset(-4, 0, -4), anchor.offset(9, 0, 4)).forEach(pos -> clouds.removeBlock(pos, false));
                    clouds.removeBlock(stone[0], false);
                    BlockPos.betweenClosed(winds[0], winds[0].east(2)).forEach(pos -> clouds.removeBlock(pos, false));
                    moved.discard();
                    owner.teleportTo(level, anchor.getX(), anchor.getY(), anchor.getZ(), java.util.Set.of(), 0.0F, 0.0F, true);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "huge_sky", batch = "sli.condenser_islands_survive_dissolve", timeoutTicks = 1600, skyAccess = true)
    public static void islandsSurviveDissolve(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity main = bigRoot(helper, owner, HUGE_CLOUD);
        BlockPos anchor = main.anchor();
        int mainGrowth = CloudCondensers.sequence(main).size();
        List<BlockPos> placed = condensers(level, main, condensersFor(main, mainGrowth + CloudGrowth.ISLAND_CELLS));
        int expected = Math.min(placed.size() * FULL_CONDENSER, CloudCondensers.maxGrowth(main));
        BlockPos[] stone = new BlockPos[1];
        CloudPlatforms.Outcome[] dissolved = new CloudPlatforms.Outcome[1];
        CloudPlatforms.Outcome[] rebuilt = new CloudPlatforms.Outcome[1];
        helper.startSequence()
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, placed.stream().allMatch(pos -> running(level, pos)), "the condensers never started"))
                .thenExecute(() -> main.restoreGrowth(ALL))
                .thenWaitUntil(() -> helper.assertTrue(island(main, 0) != null, "the first island never appeared"))
                .thenExecute(() -> {
                    stone[0] = island(main, 0).anchor();
                    level.setBlockAndUpdate(stone[0], Blocks.STONE.defaultBlockState());
                    dissolved[0] = CloudPlatforms.dissolve(main, anchor.getY() - 1);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(dissolved[0].succeeded(), "dissolving was refused: " + dissolved[0]);
                    helper.assertFalse(IslandJobs.busy(owner), "the break has not finished");
                })
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(stone[0]).isAir(), "stone on the island outlived the dissolve");
                    helper.assertTrue(main.isRemoved(), "the main cloud outlived the dissolve");
                    Vec3 at = helper.absoluteVec(HUGE_CLOUD);
                    rebuilt[0] = CloudPlatforms.place(level, owner, new CloudLayout(List.of(new CloudLayout.Cell(5, 5))), at.x, at.y, at.z);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(rebuilt[0].succeeded(), "placing the cloud was refused: " + rebuilt[0]);
                    helper.assertFalse(IslandJobs.busy(owner), "the build has not finished");
                })
                .thenWaitUntil(() -> {
                    CloudPlatformEntity again = rebuilt[0].platform();
                    helper.assertValueEqual(expected, again.grown(), "growth after the rebuild");
                    CloudPlatformEntity one = island(again, 0);
                    helper.assertTrue(one != null, "the first island did not come back");
                    helper.assertValueEqual(stone[0], one.anchor(), "the island came back somewhere else");
                    helper.assertTrue(level.getBlockState(stone[0]).is(Blocks.STONE), "stone on the island did not come back");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.condenser_growth_survives_reload", timeoutTicks = 400, skyAccess = true)
    public static void growthSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        BlockPos anchor = platform.anchor();
        condenser(level, anchor);
        CloudPlatformEntity[] loaded = new CloudPlatformEntity[1];
        int[] grown = new int[1];
        int[] cells = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(running(level, anchor), "the condenser never started"))
                .thenExecute(() -> platform.restoreGrowth(ALL))
                .thenWaitUntil(() -> helper.assertValueEqual(grownCells(platform, TIER), cells(platform), "cells before the reload"))
                .thenExecute(() -> {
                    grown[0] = platform.grown();
                    cells[0] = cells(platform);
                    TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                    platform.saveWithoutId(output);
                    platform.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    CloudCondensers.REGISTRY.remove(level, anchor);
                    ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult());
                    loaded[0] = (CloudPlatformEntity) EntityType.create(SliEntities.CLOUD_PLATFORM.get(), input, level, EntitySpawnReason.LOAD).orElseThrow();
                    level.addFreshEntity(loaded[0]);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(loaded[0].grown(), grown[0], "growth before the condenser loaded");
                    CloudCondensers.REGISTRY.add(level, anchor);
                })
                .thenIdle(CloudCondensers.GROWTH_TICKS + 20)
                .thenExecute(() -> {
                    helper.assertValueEqual(loaded[0].grown(), grown[0], "growth after the reload");
                    helper.assertValueEqual(cells(loaded[0]), cells[0], "cells after the reload");
                    loaded[0].discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.machine_recipes", timeoutTicks = 20)
    public static void recipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack bottle = new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get());
        ItemStack copper = new ItemStack(Items.COPPER_INGOT);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack string = new ItemStack(Items.STRING);
        ItemStack lapis = new ItemStack(Items.LAPIS_LAZULI);
        ItemStack glass = new ItemStack(Items.GLASS);
        assertCrafts(helper, level, "cloud_condenser", CraftingInput.of(3, 3, List.of(
                glass, bottle, glass,
                copper, new ItemStack(Items.CAULDRON), copper,
                glass, bottle, glass)));
        ItemStack bars = new ItemStack(Items.IRON_BARS);
        assertCrafts(helper, level, "breeze_transformer", CraftingInput.of(3, 3, List.of(
                copper, bars, copper,
                bars, bottle, bars,
                copper, bars, copper)));
        assertCrafts(helper, level, "cloud_expansion_upgrade", CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, string, ItemStack.EMPTY,
                string, bottle, string,
                ItemStack.EMPTY, string, ItemStack.EMPTY)));
        assertCrafts(helper, level, "cloud_density_upgrade", CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, lapis, ItemStack.EMPTY,
                iron, bottle, iron,
                ItemStack.EMPTY, lapis, ItemStack.EMPTY)));
        helper.succeed();
    }

    private static void assertCrafts(GameTestHelper helper, ServerLevel level, String id, CraftingInput input) {
        helper.assertTrue(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level)
                .filter(holder -> holder.id().identifier().equals(SkyLinealIndustry.id(id)))
                .isPresent(), "the " + id + " recipe did not match");
    }
}
