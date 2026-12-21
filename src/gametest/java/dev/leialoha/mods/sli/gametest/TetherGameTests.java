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
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.machine.SkyMachineBlock;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import dev.leialoha.mods.sli.tether.SkyTetherBlockEntity;
import dev.leialoha.mods.sli.tether.SkyTethers;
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
public final class TetherGameTests {
    private static final Vec3 CLOUD = new Vec3(12.0, 2.75, 12.0);
    private static final Vec3 WIDE_CLOUD = new Vec3(48.0, 6.75, 48.0);
    private static final Vec3 HUGE_CLOUD = new Vec3(100.0, 2.75, 100.0);
    private static final int FULL_CONDENSER = 3 * CloudCondensers.CELLS_PER_TIER;
    private static final int CLOUD_ONLY = 1;
    private static final int TIER = CloudCondensers.CELLS_PER_TIER;
    private static final int ALL = 10_000;

    private TetherGameTests() {
    }

    private static CloudPlatformEntity cloud(GameTestHelper helper, UUID owner) {
        Vec3 at = helper.absoluteVec(CLOUD);
        return CloudPlatforms.spawn(helper.getLevel(), owner, new CloudLayout(List.of(new CloudLayout.Cell(0, 0))), at.x, at.y, at.z);
    }

    private static SkyTetherBlockEntity tether(ServerLevel level, BlockPos pos, ItemStack... upgrades) {
        level.setBlockAndUpdate(pos, SliBlocks.SKY_TETHER.get().defaultBlockState());
        SkyTetherBlockEntity tether = (SkyTetherBlockEntity) level.getBlockEntity(pos);
        for (int i = 0; i < upgrades.length; i++) {
            tether.setItem(i, upgrades[i]);
        }
        return tether;
    }

    private static CloudCondenserBlockEntity condenser(ServerLevel level, BlockPos pos, ItemStack... upgrades) {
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

    private static int cells(CloudPlatformEntity platform) {
        return platform.layout().cells().size();
    }

    private static int capped(CloudPlatformEntity platform, int budget) {
        return Math.min(budget, CloudCondensers.sequence(platform).size());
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

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.tether_hover_when_running", timeoutTicks = 200, skyAccess = true)
    public static void hoverWhenRunning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        BlockPos anchor = platform.anchor();
        tether(level, anchor);
        ServerPlayer player = survivor(helper, anchor);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(running(level, anchor), "the tether never started"))
                .thenWaitUntil(() -> helper.assertTrue(SkyTethers.flying(player) && player.mayFly(), "no creative flight near a running tether"))
                .thenExecute(() -> {
                    helper.assertTrue(player.getEffect(MobEffects.LEVITATION) == null, "the tether used levitation");
                    helper.assertValueEqual(CLOUD_ONLY, cells(platform), "the tether grew the cloud");
                    player.setPos(anchor.getX() + 0.5, anchor.getY() + SkyTethers.BASE_RANGE + 4.0, anchor.getZ() + 0.5);
                })
                .thenWaitUntil(() -> helper.assertFalse(SkyTethers.flying(player) || player.mayFly(), "flight outlasted the 32-block link"))
                .thenExecute(() -> player.setPos(flightEdge(platform) + 1.5, anchor.getY() + 1.0, anchor.getZ() + 0.5))
                .thenIdle(3)
                .thenExecute(() -> helper.assertFalse(SkyTethers.flying(player), "flight reached past the flight area"))
                .thenExecute(() -> player.setPos(flightEdge(platform) - 1.5, anchor.getY() + 1.0, anchor.getZ() + 0.5))
                .thenWaitUntil(() -> helper.assertTrue(SkyTethers.flying(player), "no flight at the edge of the flight area"))
                .thenSucceed();
    }

    private static double flightEdge(CloudPlatformEntity platform) {
        int maxX = platform.layout().cells().stream().filter(cell -> cell.z() == 0).mapToInt(CloudLayout.Cell::x).max().orElseThrow();
        return platform.getX() + (maxX + 1) * CloudLayout.CELL_SIZE + SkyTethers.FLIGHT_MARGIN;
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.tether_stopped_under_cover", timeoutTicks = 200, skyAccess = true)
    public static void stoppedUnderCover(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = CloudPlatforms.spawn(level, UUID.randomUUID(),
                new CloudLayout(List.of(new CloudLayout.Cell(0, 0), new CloudLayout.Cell(1, 0))), helper.absoluteVec(CLOUD).x, helper.absoluteVec(CLOUD).y, helper.absoluteVec(CLOUD).z);
        BlockPos anchor = platform.anchor();
        BlockPos condenserAt = anchor.east(2);
        tether(level, anchor);
        condenser(level, condenserAt);
        level.setBlockAndUpdate(anchor.above(), Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(condenserAt.above(), Blocks.GLASS.defaultBlockState());
        ServerPlayer player = survivor(helper, anchor);
        helper.runAfterDelay(CloudCondensers.GROWTH_TICKS + 20, () -> {
            helper.assertFalse(running(level, anchor), "a covered tether is running");
            helper.assertFalse(running(level, condenserAt), "a covered condenser is running");
            helper.assertFalse(SkyTethers.flying(player), "a covered tether gives flight");
            helper.assertValueEqual(0, platform.grown(), "a covered condenser grew the cloud");
            level.setBlockAndUpdate(anchor.above(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(condenserAt.above(), Blocks.AIR.defaultBlockState());
            helper.succeedWhen(() -> {
                helper.assertTrue(running(level, anchor) && running(level, condenserAt), "the machines did not start once uncovered");
                helper.assertTrue(SkyTethers.flying(player), "no flight once uncovered");
                helper.assertTrue(platform.grown() > 0, "no growth once uncovered");
            });
        });
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.tether_range_upgrades", timeoutTicks = 600, skyAccess = true)
    public static void rangeUpgrades(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        BlockPos anchor = platform.anchor();
        SkyTetherBlockEntity tether = tether(level, anchor);
        ServerPlayer player = survivor(helper, anchor);
        SkyMachineMenu menu = (SkyMachineMenu) tether.createMenu(0, player.getInventory(), player);
        helper.assertValueEqual(SkyTetherBlockEntity.SLOTS, menu.machineSlots(), "tether slots");
        helper.assertFalse(menu.getSlot(0).mayPlace(density()), "the tether takes density upgrades");
        helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND)), "the tether takes items that are not upgrades");
        double far = anchor.getY() + SkyTethers.BASE_RANGE + SkyTethers.RANGE_STEP / 2.0;
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(SkyTethers.flying(player), "no flight near the tether"))
                .thenExecute(() -> player.setPos(anchor.getX() + 0.5, far, anchor.getZ() + 0.5))
                .thenWaitUntil(() -> helper.assertFalse(SkyTethers.flying(player), "flight past the base range"))
                .thenExecute(() -> {
                    tether.setItem(0, expansion());
                    helper.assertValueEqual(SkyTethers.BASE_RANGE + SkyTethers.RANGE_STEP, tether.range(), "range with one expansion");
                })
                .thenWaitUntil(() -> helper.assertTrue(SkyTethers.flying(player), "no flight within the expanded range"))
                .thenExecute(() -> {
                    tether.setItem(1, expansion());
                    helper.assertValueEqual(SkyTethers.MAX_RANGE, tether.range(), "range with two expansions");
                    player.setPos(anchor.getX() + 0.5, anchor.getY() + SkyTethers.MAX_RANGE + 4.0, anchor.getZ() + 0.5);
                })
                .thenWaitUntil(() -> helper.assertFalse(SkyTethers.flying(player), "flight past the largest range"))
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.tether_unconnected_falls", skyAccess = true)
    public static void unconnectedFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        BlockPos stray = platform.anchor().east(6);
        BlockPos strayCondenser = platform.anchor().west(6);
        tether(level, stray);
        condenser(level, strayCondenser);
        helper.runAfterDelay(CloudCondensers.GROWTH_TICKS + 20, () -> {
            helper.assertValueEqual(CLOUD_ONLY, cells(platform), "cells after unconnected machines");
            helper.assertFalse(level.getBlockState(stray).is(SliBlocks.SKY_TETHER.get()), "the unconnected tether is still hanging");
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
        double early = sequence.subList(0, quarter).stream().mapToDouble(TetherGameTests::radius).average().orElseThrow();
        double late = sequence.subList(sequence.size() - quarter, sequence.size()).stream().mapToDouble(TetherGameTests::radius).average().orElseThrow();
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
                .thenWaitUntil(() -> helper.assertValueEqual(CLOUD_ONLY + capped(platform, TIER), cells(platform), "cells with no upgrades"))
                .thenExecute(() -> {
                    condenser.setItem(0, expansion());
                    platform.restoreGrowth(ALL);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(CLOUD_ONLY + capped(platform, 2 * TIER), cells(platform), "cells with one expansion"))
                .thenExecute(() -> {
                    condenser.setItem(1, expansion());
                    helper.assertFalse(menu.getSlot(2).mayPlace(expansion()), "a third expansion upgrade fits");
                    condenser.setItem(2, density());
                    condenser.setItem(3, density());
                    platform.restoreGrowth(ALL);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(CLOUD_ONLY + capped(platform, 3 * TIER), cells(platform), "cells with two expansions"))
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
                .thenWaitUntil(() -> helper.assertValueEqual(2 + capped(platform, 2 * TIER), cells(platform), "cells from two condensers"))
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
                .thenWaitUntil(() -> helper.assertValueEqual(CLOUD_ONLY + capped(platform, TIER), cells(platform), "cells before the removal"))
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
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(running(level, anchor), "the condenser never started"))
                .thenExecute(() -> {
                    platform.restoreGrowth(ALL);
                    expected[0] = capped(platform, 2 * TIER);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(CLOUD_ONLY + expected[0], cells(platform), "cells before the dissolve"))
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
                    helper.assertValueEqual(expected[0], placed[0].platform().grown(), "growth after the rebuild");
                })
                .thenWaitUntil(() -> helper.assertFalse(IslandJobs.busy(owner), "the build has not finished"))
                .thenWaitUntil(() -> {
                    helper.assertTrue(placed[0] != null && placed[0].succeeded(), "the cloud was not placed again");
                    BlockPos rebuilt = placed[0].platform().anchor();
                    helper.assertTrue(level.getBlockEntity(rebuilt) instanceof CloudCondenserBlockEntity condenser && condenser.expansions() == 1 && condenser.densities() == 1,
                            "the condenser came back without its upgrades");
                    helper.assertValueEqual(CLOUD_ONLY + expected[0], cells(placed[0].platform()), "cells after the rebuild");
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
            condenser(level, pos, expansion(), expansion());
            placed.add(pos);
        }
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
                .thenWaitUntil(() -> helper.assertTrue(placed.stream().allMatch(pos -> running(level, pos)), "the condensers never started"))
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
                        helper.assertValueEqual(want, found == null ? 0 : cells(found), "cells on island " + i);
                    }
                    helper.assertValueEqual(4 + mainGrowth, cells(main), "cells on the main cloud");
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
                .thenWaitUntil(() -> helper.assertTrue(placed.stream().allMatch(pos -> running(level, pos)), "the condensers never started"))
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

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.tether_flight_boots_save", timeoutTicks = 400, skyAccess = true)
    public static void flightBootsSave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CloudPlatformEntity platform = cloud(helper, UUID.randomUUID());
        BlockPos anchor = platform.anchor();
        tether(level, anchor);
        ServerPlayer player = survivor(helper, anchor);
        ItemStack boots = new ItemStack(SliItems.CLOUD_BOOTS.get());
        player.setItemSlot(EquipmentSlot.FEET, boots);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(SkyTethers.flying(player) && player.mayFly(), "no creative flight near a running tether"))
                .thenExecute(() -> {
                    player.setOnGround(false);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    player.setPos(anchor.getX() + 0.5, anchor.getY() + 6.0, anchor.getZ() + 0.5);
                })
                .thenIdle(3)
                .thenExecute(() -> player.setPos(flightEdge(platform) + 2.5, anchor.getY() + 1.0, anchor.getZ() + 0.5))
                .thenWaitUntil(() -> helper.assertFalse(SkyTethers.flying(player) || player.getAbilities().flying, "tether flight outlasted the flight area"))
                .thenExecute(() -> {
                    float health = player.getHealth();
                    helper.assertFalse(player.causeFallDamage(40.0, 1.0F, level.damageSources().fall()), "the boots did not save a fall out of tether flight");
                    helper.assertTrue(player.getHealth() == health, "the saved fall took health");
                    helper.assertValueEqual(boots.getDamageValue(), CloudBoots.saveCost(boots), "boots durability after the save");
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
                .thenWaitUntil(() -> helper.assertValueEqual(CLOUD_ONLY + capped(platform, TIER), cells(platform), "cells before the reload"))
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

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.tether_recipes", timeoutTicks = 20)
    public static void recipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack bottle = new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get());
        ItemStack copper = new ItemStack(Items.COPPER_INGOT);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack string = new ItemStack(Items.STRING);
        ItemStack lapis = new ItemStack(Items.LAPIS_LAZULI);
        ItemStack glass = new ItemStack(Items.GLASS);
        assertCrafts(helper, level, "sky_tether", CraftingInput.of(3, 3, List.of(
                copper, bottle, copper,
                iron, new ItemStack(Items.IRON_BLOCK), iron,
                copper, bottle, copper)));
        assertCrafts(helper, level, "cloud_condenser", CraftingInput.of(3, 3, List.of(
                glass, bottle, glass,
                copper, new ItemStack(Items.CAULDRON), copper,
                glass, bottle, glass)));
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
