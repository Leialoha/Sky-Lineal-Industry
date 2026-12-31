package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.hook.SkyHookBlock;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.weight.PlacementPreview;
import dev.leialoha.mods.sli.weight.PreviewRequest;
import dev.leialoha.mods.sli.weight.PreviewResult;
import dev.leialoha.mods.sli.weight.Structures;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class OverhangGameTests {
    private static final String TEMPLATE = "testkit/empty_12x18x5";
    private static final String WIDE_TEMPLATE = "testkit/empty_20x18x5";
    private static final Vec3 ORIGIN = new Vec3(1.0, 8.75, 1.0);
    private static final int SETTLE_TICKS = 30;
    private static final int BREAK_TICKS = 60;

    private OverhangGameTests() {
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangFoundationReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.STONE_BRICKS.defaultBlockState(), 12);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangDirtReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.DIRT.defaultBlockState(), 2);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangPlankReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.OAK_PLANKS.defaultBlockState(), 8);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangCobblestoneReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.COBBLESTONE.defaultBlockState(), 9);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangDeepslateReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.DEEPSLATE.defaultBlockState(), 6);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangCrossedLogReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), 8);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangMetalReach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = edge(helper);
        BlockPos edge = base.above();
        level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
        row(level, edge, Blocks.IRON_BLOCK.defaultBlockState(), 0, 16);
        helper.runAfterDelay(BREAK_TICKS, () -> {
            for (int i = 0; i <= 15; i++) {
                assertStands(helper, edge.east(i));
            }
            assertFell(helper, edge.east(16));
            helper.succeed();
        });
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangPlanksOnStoneFrame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        row(level, edge, Blocks.STONE.defaultBlockState(), 0, 1);
        row(level, edge, Blocks.OAK_PLANKS.defaultBlockState(), 2, 9);
        helper.startSequence()
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    for (int i = 0; i <= 9; i++) {
                        assertStands(helper, edge.east(i));
                    }
                    level.setBlockAndUpdate(edge.east(10), Blocks.OAK_PLANKS.defaultBlockState());
                })
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge);
                    assertFell(helper, edge.east(10));
                    assertFell(helper, edge.east(2));
                })
                .thenSucceed();
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangBridgeReachesFurther(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        level.setBlockAndUpdate(edge.east(13).below(), Blocks.BARRIER.defaultBlockState());
        level.setBlockAndUpdate(edge, Blocks.OAK_PLANKS.defaultBlockState());
        for (int i = 13; i >= 1; i--) {
            level.setBlockAndUpdate(edge.east(i), Blocks.OAK_PLANKS.defaultBlockState());
        }
        helper.startSequence()
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    for (int i = 0; i <= 13; i++) {
                        assertStands(helper, edge.east(i));
                    }
                    level.setBlockAndUpdate(edge.east(13).below(), Blocks.AIR.defaultBlockState());
                })
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge);
                    assertFell(helper, edge.east());
                })
                .thenSucceed();
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void previewJudgesPlacements(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockState stone = Blocks.STONE.defaultBlockState();
        row(level, edge, stone, 0, 8);
        assertPreview(helper, edge.east(9), stone, false, false);
        assertPreview(helper, edge.above(), stone, false, false);
        assertPreview(helper, edge.above(4), stone, false, true);
        assertPreview(helper, edge.south(), Blocks.OBSIDIAN.defaultBlockState(), false, true);
        row(level, edge, stone, 9, 9);
        assertPreview(helper, edge.east(10), stone, true, false);
        row(level, edge, stone, 10, 12);
        assertPreview(helper, edge.east(13), stone, false, true);
        helper.succeed();
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangLogReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 12);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangFenceReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.OAK_FENCE.defaultBlockState(), 6);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangStairsReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH), 12);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangBottomSlabReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.STONE_SLAB.defaultBlockState(), 4);
    }

    @GameTestCase(template = WIDE_TEMPLATE, timeoutTicks = 300)
    public static void overhangTopSlabReach(GameTestHelper helper) {
        assertRowReach(helper, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 4);
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void overhangSlabsShareWeight(GameTestHelper helper) {
        assertSharesWeight(helper, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 1);
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangSlabsNeedTheSameHalf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockPos other = edge.south();
        BlockState bottom = Blocks.STONE_SLAB.defaultBlockState();
        BlockState both = bottom.setValue(SlabBlock.TYPE, SlabType.DOUBLE);
        level.setBlockAndUpdate(edge, bottom);
        level.setBlockAndUpdate(edge.east(), bottom.setValue(SlabBlock.TYPE, SlabType.TOP));
        level.setBlockAndUpdate(other, both);
        level.setBlockAndUpdate(other.east(), both);
        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertStands(helper, edge);
            assertFell(helper, edge.east());
            assertStands(helper, other);
            assertFell(helper, other.east());
            helper.succeed();
        });
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangBracketStairs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockState bracket = upsideDown(Direction.WEST);
        helper.assertTrue(bracket.isFaceSturdy(level, edge, Direction.WEST), "the stairs do not have their back to the west");
        level.setBlockAndUpdate(edge, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(edge.east(), bracket);
        level.setBlockAndUpdate(edge.east(2), bracket);
        BlockPos beam = edge.south();
        for (int i = 0; i <= 3; i++) {
            level.setBlockAndUpdate(beam.east(i), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(beam.east(4), bracket);
        level.setBlockAndUpdate(beam.east(5), bracket);
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge.east());
                    assertFell(helper, edge.east(2));
                    assertStands(helper, beam.east(4));
                    assertFell(helper, beam.east(5));
                    level.setBlockAndUpdate(edge, Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(beam, Blocks.AIR.defaultBlockState());
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertFell(helper, edge.east());
                    for (int i = 1; i <= 4; i++) {
                        assertFell(helper, beam.east(i));
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangBracketNeedsItsBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockPos other = edge.south();
        level.setBlockAndUpdate(edge, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(edge.east(), Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
        level.setBlockAndUpdate(edge.east(2), Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
        level.setBlockAndUpdate(other, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(other.east(), upsideDown(Direction.EAST));
        level.setBlockAndUpdate(other.above(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(other.above().east(), Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertStands(helper, edge.east());
            assertFell(helper, edge.east(2));
            assertFell(helper, other.east());
            assertFell(helper, other.above().east());
            helper.succeed();
        });
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangTrapdoorHoldsByItsHinge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockPos other = edge.south();
        BlockState hinged = Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST);
        level.setBlockAndUpdate(edge, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(edge.east(), hinged);
        level.setBlockAndUpdate(edge.east(2), hinged);
        level.setBlockAndUpdate(other, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(other.east(), hinged.setValue(TrapDoorBlock.FACING, Direction.WEST));
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge.east());
                    assertFell(helper, edge.east(2));
                    assertFell(helper, other.east());
                    level.setBlockAndUpdate(edge.east(), hinged.setValue(TrapDoorBlock.OPEN, true));
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge.east());
                    level.setBlockAndUpdate(edge, Blocks.AIR.defaultBlockState());
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> assertFell(helper, edge.east()))
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void overhangBracketOverload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        level.setBlockAndUpdate(edge, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(edge.east(), upsideDown(Direction.WEST));
        for (int i = 1; i <= 5; i++) {
            level.setBlockAndUpdate(edge.east().above(i), Blocks.DEEPSLATE.defaultBlockState());
        }
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge.east());
                    level.setBlockAndUpdate(edge.east().above(6), Blocks.DEEPSLATE.defaultBlockState());
                })
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge);
                    assertFell(helper, edge.east());
                })
                .thenSucceed();
    }

    private static BlockState upsideDown(Direction back) {
        return Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, back).setValue(StairBlock.HALF, Half.TOP);
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangSignJoinsFences(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        level.setBlockAndUpdate(edge, Blocks.OAK_FENCE.defaultBlockState());
        level.setBlockAndUpdate(edge.east(), Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(edge.east(2), Blocks.OAK_FENCE.defaultBlockState());
        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertStands(helper, edge.east());
            assertStands(helper, edge.east(2));
            helper.succeed();
        });
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangUnjoinedFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        level.setBlockAndUpdate(edge, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(edge.east(), Blocks.GLASS.defaultBlockState());
        BlockPos second = edge.south();
        level.setBlockAndUpdate(second, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(second.east(), Blocks.CHEST.defaultBlockState());
        BlockPos third = edge.above();
        BlockState eastStairs = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        level.setBlockAndUpdate(third, eastStairs);
        level.setBlockAndUpdate(third.east(), eastStairs);
        BlockPos fourth = second.above();
        level.setBlockAndUpdate(fourth, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(fourth.east(), Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        helper.runAfterDelay(SETTLE_TICKS, () -> {
            for (BlockPos pos : List.of(edge, second, third, fourth)) {
                assertStands(helper, pos);
                assertFell(helper, pos.east());
            }
            helper.succeed();
        });
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangLosesItsSupport(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockPos post = edge.east(4).below();
        level.setBlockAndUpdate(post, Blocks.BARRIER.defaultBlockState());
        level.setBlockAndUpdate(edge, Blocks.STONE.defaultBlockState());
        for (int i = 1; i <= 7; i++) {
            level.setBlockAndUpdate(edge.east(i), Blocks.STONE.defaultBlockState());
        }
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    for (int i = 0; i <= 7; i++) {
                        assertStands(helper, edge.east(i));
                    }
                    level.setBlockAndUpdate(post, Blocks.AIR.defaultBlockState());
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    for (int i = 0; i <= 7; i++) {
                        assertStands(helper, edge.east(i));
                    }
                    level.setBlockAndUpdate(edge, Blocks.AIR.defaultBlockState());
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    for (int i = 1; i <= 7; i++) {
                        assertFell(helper, edge.east(i));
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void loadBreaksOnlyPastTheWeakLink(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lower = edge(helper);
        BlockPos edge = lower.above();
        row(level, lower, Blocks.STONE.defaultBlockState(), 0, 1);
        row(level, edge, Blocks.STONE.defaultBlockState(), 0, 3);
        stack(level, edge.east(3), 2);
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    assertStands(helper, edge.east(3));
                    helper.assertTrue(Structures.cracking(level, edge.east(2)), "the overloaded block is not cracking");
                    helper.assertFalse(Structures.cracking(level, edge.east()), "a block that is not overloaded is cracking");
                })
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    assertFell(helper, edge.east(3));
                    assertFell(helper, edge.east(2));
                    for (int i = 0; i <= 1; i++) {
                        assertStands(helper, edge.east(i));
                        assertStands(helper, lower.east(i));
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void loadPillarSavesCrackingBeam(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        row(level, edge, Blocks.STONE.defaultBlockState(), 0, 2);
        stack(level, edge.east(2), 2);
        helper.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertTrue(Structures.cracking(level, edge.east()), "the beam is not cracking");
                    level.setBlockAndUpdate(edge.east(2).below(), Blocks.BARRIER.defaultBlockState());
                })
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(Structures.cracking(level, edge.east()), "the beam is still cracking on its pillar");
                    for (int i = 0; i <= 2; i++) {
                        assertStands(helper, edge.east(i));
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void loadSecondRowStrengthensBeam(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockPos upper = edge.above();
        row(level, edge, Blocks.STONE.defaultBlockState(), 0, 2);
        row(level, upper, Blocks.STONE.defaultBlockState(), 0, 2);
        stack(level, upper.east(2), 2);
        helper.startSequence()
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge.east(2));
                    assertStands(helper, upper.east(2));
                    level.setBlockAndUpdate(edge.east(2), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(edge.east(), Blocks.AIR.defaultBlockState());
                })
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, upper);
                    assertFell(helper, upper.east(2));
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE)
    public static void loadHangingBlocksHoldNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockPos loose = edge.east(4);
        level.setBlockAndUpdate(loose.below(), Blocks.BARRIER.defaultBlockState());
        level.setBlockAndUpdate(loose, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(loose.above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(loose.above().east(), Blocks.STONE.defaultBlockState());
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, loose.above().east());
                    level.setBlockAndUpdate(loose.below(), Blocks.AIR.defaultBlockState());
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertFell(helper, loose);
                    assertFell(helper, loose.above());
                    assertFell(helper, loose.above().east());
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE)
    public static void tensionStone(GameTestHelper helper) {
        assertHangs(helper, Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState(), 1);
    }

    @GameTestCase(template = TEMPLATE)
    public static void tensionLogs(GameTestHelper helper) {
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        assertHangs(helper, log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), log, 4);
    }

    @GameTestCase(template = TEMPLATE)
    public static void tensionFences(GameTestHelper helper) {
        assertHangs(helper, Blocks.OAK_FENCE.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(), 4);
    }

    @GameTestCase(template = TEMPLATE)
    public static void tensionPlanks(GameTestHelper helper) {
        assertHangs(helper, Blocks.OAK_PLANKS.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState(), 2);
    }

    @GameTestCase(template = TEMPLATE)
    public static void tensionMetal(GameTestHelper helper) {
        assertHangs(helper, Blocks.IRON_BLOCK.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState(), 4);
    }

    @GameTestCase(template = TEMPLATE)
    public static void tensionDirtNone(GameTestHelper helper) {
        assertHangs(helper, Blocks.DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 0);
    }

    @GameTestCase(template = TEMPLATE)
    public static void tensionSlabsNone(GameTestHelper helper) {
        assertHangs(helper, Blocks.STONE_SLAB.defaultBlockState(), Blocks.STONE_SLAB.defaultBlockState(), 0);
    }

    private static void assertHangs(GameTestHelper helper, BlockState beam, BlockState hanging, int length) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        level.setBlockAndUpdate(edge, Blocks.STONE.defaultBlockState());
        row(level, edge.above(), beam, 0, 2);
        BlockPos top = edge.above().east(2);
        for (int i = 1; i <= length + 1; i++) {
            level.setBlockAndUpdate(top.below(i), hanging);
        }
        helper.runAfterDelay(8, () -> {
            for (int i = 0; i <= length; i++) {
                assertStands(helper, top.below(i));
            }
            assertFell(helper, top.below(length + 1));
            helper.succeed();
        });
    }

    @GameTestCase(template = TEMPLATE)
    public static void tensionChainHoldsPlatform(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        row(level, edge, Blocks.STONE.defaultBlockState(), 0, 3);
        BlockPos top = edge.east(3);
        for (int i = 1; i <= 3; i++) {
            level.setBlockAndUpdate(top.below(i), Blocks.IRON_CHAIN.defaultBlockState());
        }
        BlockPos platform = top.below(4);
        BlockState log = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        row(level, platform, log, 0, 4);
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    for (int i = 0; i <= 4; i++) {
                        assertStands(helper, platform.east(i));
                    }
                    level.setBlockAndUpdate(top.below(), Blocks.AIR.defaultBlockState());
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    assertStands(helper, top);
                    for (int i = 0; i <= 4; i++) {
                        assertFell(helper, platform.east(i));
                    }
                })
                .thenSucceed();
    }

    private static void row(ServerLevel level, BlockPos start, BlockState state, int from, int to) {
        for (int i = from; i <= to; i++) {
            level.setBlockAndUpdate(start.east(i), state);
        }
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void overhangFoundationsShareWeight(GameTestHelper helper) {
        assertSharesWeight(helper, Blocks.STONE.defaultBlockState(), 2);
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void overhangLogsShareWeight(GameTestHelper helper) {
        assertSharesWeight(helper, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 3);
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void overhangFencesShareWeight(GameTestHelper helper) {
        assertSharesWeight(helper, Blocks.OAK_FENCE.defaultBlockState(), 1);
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void overhangStairsShareWeight(GameTestHelper helper) {
        assertSharesWeight(helper, Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH), 2);
    }

    private static void assertSharesWeight(GameTestHelper helper, BlockState state, int stacked) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockPos post = edge.east(3).below();
        level.setBlockAndUpdate(post, Blocks.BARRIER.defaultBlockState());
        for (int i = 0; i <= 3; i++) {
            level.setBlockAndUpdate(edge.east(i), state);
        }
        stack(level, edge.east(), stacked);
        helper.startSequence()
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    for (int i = 0; i <= 3; i++) {
                        assertStands(helper, edge.east(i));
                    }
                    level.setBlockAndUpdate(post, Blocks.AIR.defaultBlockState());
                })
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge);
                    for (int i = 1; i <= 3; i++) {
                        assertFell(helper, edge.east(i));
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangHooksHoldNothingUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockState hook = SliBlocks.COPPER_SKY_HOOK.get().defaultBlockState();
        for (int i = 0; i <= 3; i++) {
            level.setBlockAndUpdate(edge.east(i), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(edge.east(2).below(), hook);
        BlockPos loose = edge.above(4).east(5);
        level.setBlockAndUpdate(loose.below(), hook);
        level.setBlockAndUpdate(loose, Blocks.STONE.defaultBlockState());
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge.east(2));
                    helper.assertTrue(level.getBlockState(edge.east(2).below()).is(SliBlocks.COPPER_SKY_HOOK.get()), "the hook fell off a standing platform");
                    assertFell(helper, loose);
                    assertFell(helper, loose.below());
                    level.setBlockAndUpdate(edge, Blocks.AIR.defaultBlockState());
                })
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    for (int i = 1; i <= 3; i++) {
                        assertFell(helper, edge.east(i));
                    }
                    assertFell(helper, edge.east(2).below());
                    helper.assertValueEqual(2, items(helper).stream().filter(item -> item.getItem().is(SliBlocks.COPPER_SKY_HOOK.get().asItem()))
                            .mapToInt(item -> item.getItem().getCount()).sum(), "hooks dropped by the falls");
                })
                .thenSucceed();
    }

    private static void stack(ServerLevel level, BlockPos base, int height) {
        for (int i = 1; i <= height; i++) {
            level.setBlockAndUpdate(base.above(i), Blocks.OBSIDIAN.defaultBlockState());
        }
    }

    @GameTestCase(template = TEMPLATE)
    public static void overhangStackedPlatforms(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        level.setBlockAndUpdate(edge, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(edge.east(), Blocks.STONE.defaultBlockState());
        BlockPos upper = edge.above();
        row(level, upper, Blocks.DIRT.defaultBlockState(), 0, 4);
        helper.runAfterDelay(BREAK_TICKS, () -> {
            assertStands(helper, edge.east());
            for (int i = 0; i <= 1; i++) {
                assertStands(helper, upper.east(i));
            }
            for (int i = 2; i <= 4; i++) {
                assertFell(helper, upper.east(i));
            }
            helper.succeed();
        });
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 400)
    public static void overhangIslandRoundTrip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity platform = spawn(helper, owner, ORIGIN);
        BlockPos edge = platform.anchor().east();
        for (int i = 0; i <= 3; i++) {
            level.setBlockAndUpdate(edge.east(i), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(edge.east(4), SliBlocks.IRON_SKY_HOOK.get().defaultBlockState().setValue(SkyHookBlock.SUPPORT, Direction.WEST));
        Vec3 elsewhere = helper.absoluteVec(ORIGIN.add(0.0, 2.0, 0.0));
        CloudPlatforms.Outcome[] placed = new CloudPlatforms.Outcome[1];
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    CloudPlatforms.Outcome dissolved = CloudPlatforms.dissolve(platform, platform.anchor().getY() - 1);
                    helper.assertTrue(dissolved.succeeded(), "dissolving was refused: " + dissolved);
                    helper.assertValueEqual(5, dissolved.islandBlocks(), "captured block count");
                })
                .thenWaitUntil(() -> helper.assertFalse(IslandJobs.busy(owner), "the break has not finished"))
                .thenExecute(() -> {
                    placed[0] = CloudPlatforms.place(level, owner, layout(), elsewhere.x, elsewhere.y, elsewhere.z);
                    helper.assertTrue(placed[0].succeeded(), "placing the cloud was refused: " + placed[0]);
                })
                .thenWaitUntil(() -> helper.assertFalse(IslandJobs.busy(owner), "the build has not finished"))
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    BlockPos moved = placed[0].platform().anchor().east();
                    for (int i = 0; i <= 3; i++) {
                        assertStands(helper, moved.east(i));
                    }
                    helper.assertTrue(level.getBlockState(moved.east(4)).is(SliBlocks.IRON_SKY_HOOK.get()), "the wall hook did not come back with the island");
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void collapseWithItsScaffolding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        spawn(helper, UUID.randomUUID(), ORIGIN);
        BlockPos foot = helper.absolutePos(new BlockPos(7, 1, 2));
        for (int i = 0; i < 7; i++) {
            level.setBlockAndUpdate(foot.above(i), Blocks.SCAFFOLDING.defaultBlockState());
        }
        BlockPos middle = foot.above(7);
        List<BlockPos> platform = new ArrayList<>(List.of(middle));
        BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1)).forEach(pos -> {
            if (!pos.equals(middle)) {
                platform.add(pos.immutable());
            }
        });
        for (BlockPos pos : platform) {
            level.setBlockAndUpdate(pos, Blocks.STONE_BRICKS.defaultBlockState());
        }
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    platform.forEach(pos -> assertStands(helper, pos));
                    level.destroyBlock(foot, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(middle).isAir(), "the platform never fell"))
                .thenWaitUntil(() -> helper.assertTrue(falling(helper).isEmpty(), "the platform is still falling"))
                .thenExecute(() -> {
                    for (BlockPos pos : platform) {
                        if (!pos.equals(middle)) {
                            helper.assertTrue(level.getBlockState(pos.below(7)).is(Blocks.STONE_BRICKS), "a brick did not fall to the floor at " + helper.relativePos(pos.below(7)));
                        }
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void collapseLeavesOneBlockOnPost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        spawn(helper, UUID.randomUUID(), ORIGIN);
        BlockPos start = helper.absolutePos(new BlockPos(5, 14, 2));
        BlockPos post = start.below(4);
        level.setBlockAndUpdate(post, Blocks.BARRIER.defaultBlockState());
        List<BlockPos> supports = List.of(start.below(), start.east(4).below());
        supports.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.BARRIER.defaultBlockState()));
        for (int i = 0; i <= 4; i++) {
            level.setBlockAndUpdate(start.east(i), Blocks.DIRT.defaultBlockState());
        }
        BlockPos caught = post.above();
        BlockPos floor = helper.absolutePos(new BlockPos(9, 1, 2));
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> supports.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())))
                .thenIdle(5)
                .thenExecute(() -> helper.assertValueEqual(5, falling(helper).size(), "falling blocks"))
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(floor).is(Blocks.DIRT), "the far end has not landed"))
                .thenWaitUntil(() -> helper.assertTrue(falling(helper).isEmpty(), "blocks are still falling"))
                .thenExecute(() -> {
                    assertStands(helper, caught);
                    for (int i = 1; i <= 4; i++) {
                        helper.assertTrue(level.getBlockState(caught.east(i)).isAir(), "the post held up a block beside it at " + i);
                        helper.assertTrue(level.getBlockState(floor.west(4 - i)).is(Blocks.DIRT), "a block did not reach the floor at " + i);
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void collapseKeepsStacksInOrder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        spawn(helper, UUID.randomUUID(), ORIGIN);
        BlockPos start = helper.absolutePos(new BlockPos(6, 9, 2));
        buildPair(level, start);
        level.setBlockAndUpdate(start.above(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(start.east().above(), Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(start.east().above())).setItem(4, new ItemStack(Items.DIAMOND, 7));
        BlockPos floor = helper.absolutePos(new BlockPos(6, 1, 2));
        level.setBlockAndUpdate(start.below(), Blocks.AIR.defaultBlockState());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(floor).is(Blocks.STONE) && falling(helper).isEmpty(), "the blocks have not landed"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(floor.east()).is(Blocks.STONE), "the second stone did not land beside the first");
                    helper.assertTrue(level.getBlockState(floor.above()).is(Blocks.OAK_PLANKS), "the planks did not come along");
                    helper.assertTrue(level.getBlockEntity(floor.east().above()) instanceof ChestBlockEntity chest
                            && chest.getItem(4).is(Items.DIAMOND) && chest.getItem(4).getCount() == 7, "the chest lost its contents");
                    helper.assertTrue(items(helper).isEmpty(), "the fall dropped items");
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void collapseLandsOnCloud(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        BlockPos start = edge.above(6);
        level.setBlockAndUpdate(start.east(2).below(), Blocks.BARRIER.defaultBlockState());
        for (int i = 0; i <= 2; i++) {
            level.setBlockAndUpdate(start.east(2 - i), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(start.east(2).below(), Blocks.AIR.defaultBlockState());
        helper.startSequence()
                .thenWaitUntil(() -> assertStands(helper, edge))
                .thenWaitUntil(() -> helper.assertTrue(falling(helper).isEmpty(), "blocks are still falling"))
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge);
                    int floor = helper.absolutePos(new BlockPos(0, 1, 0)).getY();
                    for (int i = 1; i <= 2; i++) {
                        assertFell(helper, edge.east(i));
                        helper.assertTrue(level.getBlockState(edge.east(i).atY(floor)).is(Blocks.STONE), "a block did not fall past the cloud at " + i);
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void collapseKeepsOccupiedSpots(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        spawn(helper, UUID.randomUUID(), ORIGIN);
        BlockPos start = helper.absolutePos(new BlockPos(6, 12, 2));
        BlockPos landing = start.below(6);
        level.setBlockAndUpdate(landing.below(), Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(landing.east().below(), Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(landing.east(), Blocks.TORCH.defaultBlockState());
        buildPair(level, start);
        level.setBlockAndUpdate(start.below(), Blocks.AIR.defaultBlockState());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(landing).is(Blocks.STONE) && falling(helper).isEmpty(), "the blocks have not landed"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(landing.east()).is(Blocks.TORCH), "the torch was replaced");
                    helper.assertTrue(items(helper).stream().anyMatch(item -> item.getItem().is(Items.STONE)), "the stone for the occupied spot did not drop");
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void collapseDropsChestWithContents(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        spawn(helper, UUID.randomUUID(), ORIGIN);
        BlockPos start = helper.absolutePos(new BlockPos(6, 12, 2));
        BlockPos torch = start.east().below(5);
        level.setBlockAndUpdate(torch.below(), Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(torch, Blocks.TORCH.defaultBlockState());
        level.setBlockAndUpdate(start.below(), Blocks.BARRIER.defaultBlockState());
        level.setBlockAndUpdate(start, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(start.east().below(), Blocks.BARRIER.defaultBlockState());
        level.setBlockAndUpdate(start.east(), Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(start.east())).setItem(4, new ItemStack(Items.DIAMOND, 7));
        level.setBlockAndUpdate(start.east().below(), Blocks.AIR.defaultBlockState());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(items(helper).stream().anyMatch(item -> item.getItem().is(Items.CHEST)), "the chest has not dropped"))
                .thenExecute(() -> {
                    ItemStack chest = items(helper).stream().map(ItemEntity::getItem).filter(item -> item.is(Items.CHEST)).findFirst().orElseThrow();
                    helper.assertTrue(chest.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream()
                            .anyMatch(item -> item.is(Items.DIAMOND) && item.getCount() == 7), "the dropped chest lost its contents");
                    helper.assertTrue(level.getBlockState(torch).is(Blocks.TORCH), "the torch was replaced");
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 300)
    public static void collapseSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        spawn(helper, UUID.randomUUID(), ORIGIN);
        BlockPos start = helper.absolutePos(new BlockPos(6, 15, 2));
        buildPair(level, start);
        level.setBlockAndUpdate(start.above(), Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(start.above())).setItem(0, new ItemStack(Items.DIAMOND, 2));
        level.setBlockAndUpdate(start.below(), Blocks.AIR.defaultBlockState());
        List<CompoundTag> saved = new ArrayList<>();
        BlockPos floor = helper.absolutePos(new BlockPos(6, 1, 2));
        helper.startSequence()
                .thenIdle(8)
                .thenExecute(() -> {
                    List<FallingBlockEntity> members = new ArrayList<>(falling(helper));
                    members.sort(Comparator.comparingDouble(FallingBlockEntity::getY));
                    helper.assertValueEqual(3, members.size(), "falling blocks before the reload");
                    for (FallingBlockEntity member : members) {
                        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                        member.save(output);
                        saved.add(output.buildResult());
                        member.discard();
                    }
                    load(level, saved);
                })
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(floor).is(Blocks.STONE) && falling(helper).isEmpty(), "the blocks have not landed"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(floor.east()).is(Blocks.STONE), "the second stone did not land after the reload");
                    helper.assertTrue(level.getBlockEntity(floor.above()) instanceof ChestBlockEntity chest && chest.getItem(0).getCount() == 2, "the chest lost its contents in the reload");
                })
                .thenSucceed();
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void debrisHurtsUnderCollapse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = helper.absolutePos(new BlockPos(6, 14, 2));
        Pig pig = pigUnderDebris(helper, start);
        buildPair(level, start);
        level.setBlockAndUpdate(start.below(), Blocks.AIR.defaultBlockState());
        assertDebrisHurts(helper, pig);
    }

    @GameTestCase(template = TEMPLATE, timeoutTicks = 200)
    public static void debrisHurtsUnderSingleBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = helper.absolutePos(new BlockPos(6, 14, 2));
        Pig pig = pigUnderDebris(helper, start);
        level.setBlockAndUpdate(start, Blocks.STONE.defaultBlockState());
        assertDebrisHurts(helper, pig);
    }

    @GameTestCase(template = TEMPLATE, batch = "sli.debris_off", timeoutTicks = 200)
    public static void debrisDamageSwitch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SliServerConfig.DEBRIS_DAMAGE.set(false);
        BlockPos start = helper.absolutePos(new BlockPos(6, 14, 2));
        Pig pig = pigUnderDebris(helper, start);
        buildPair(level, start);
        level.setBlockAndUpdate(start.below(), Blocks.AIR.defaultBlockState());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(6, 2, 2))).is(Blocks.STONE), "the blocks have not landed"))
                .thenExecute(() -> {
                    SliServerConfig.DEBRIS_DAMAGE.set(true);
                    helper.assertFalse(pig.getLastDamageSource() != null && pig.getLastDamageSource().is(DamageTypes.FALLING_BLOCK), "debris hurt the pig with the switch off");
                })
                .thenSucceed();
    }

    private static Pig pigUnderDebris(GameTestHelper helper, BlockPos start) {
        spawn(helper, UUID.randomUUID(), ORIGIN);
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.GLASS);
        helper.setBlock(new BlockPos(7, 1, 2), Blocks.GLASS);
        return helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 2, 2));
    }

    private static void assertDebrisHurts(GameTestHelper helper, Pig pig) {
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "the debris has not hit the pig"))
                .thenExecute(() -> {
                    helper.assertTrue(pig.getLastDamageSource().is(DamageTypes.FALLING_BLOCK), "something else hurt the pig: " + pig.getLastDamageSource());
                    helper.assertTrue(pig.getHealth() <= pig.getMaxHealth() - 6.0F, "the debris barely hurt the pig: " + pig.getHealth());
                })
                .thenWaitUntil(() -> helper.assertBlockPresent(Blocks.STONE, new BlockPos(6, 2, 2)))
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.GLASS, new BlockPos(6, 1, 2));
                    helper.assertBlockPresent(Blocks.GLASS, new BlockPos(7, 1, 2));
                })
                .thenSucceed();
    }

    private static void load(ServerLevel level, List<CompoundTag> tags) {
        EntityType.loadEntitiesRecursive(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tags), level, EntitySpawnReason.LOAD)
                .forEach(level::addFreshEntity);
    }

    private static void buildPair(ServerLevel level, BlockPos start) {
        level.setBlockAndUpdate(start.below(), Blocks.BARRIER.defaultBlockState());
        level.setBlockAndUpdate(start, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(start.east(), Blocks.STONE.defaultBlockState());
    }

    private static AABB area(GameTestHelper helper) {
        return AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(11, 18, 4)));
    }

    private static List<FallingBlockEntity> falling(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(FallingBlockEntity.class, area(helper));
    }

    private static List<ItemEntity> items(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper));
    }

    private static void assertPreview(GameTestHelper helper, BlockPos pos, BlockState state, boolean strained, boolean breaks) {
        PreviewResult result = PlacementPreview.judge(helper.getLevel(), new PreviewRequest(pos, state));
        helper.assertValueEqual(strained, result.strained(), "strained at " + helper.relativePos(pos));
        helper.assertValueEqual(breaks, result.breaks(), "breaks at " + helper.relativePos(pos));
    }

    private static void assertRowReach(GameTestHelper helper, BlockState state, int reach) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = edge(helper);
        row(level, edge, state, 0, reach);
        helper.startSequence()
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    for (int i = 0; i <= reach; i++) {
                        assertStands(helper, edge.east(i));
                    }
                    level.setBlockAndUpdate(edge.east(reach + 1), state);
                })
                .thenIdle(BREAK_TICKS)
                .thenExecute(() -> {
                    assertStands(helper, edge);
                    for (int i = 1; i <= reach + 1; i++) {
                        assertFell(helper, edge.east(i));
                    }
                })
                .thenSucceed();
    }

    private static void assertStands(GameTestHelper helper, BlockPos pos) {
        helper.assertFalse(helper.getLevel().getBlockState(pos).isAir(), "the block at " + helper.relativePos(pos) + " fell");
    }

    private static void assertFell(GameTestHelper helper, BlockPos pos) {
        helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "the block at " + helper.relativePos(pos) + " is still hanging");
    }

    private static BlockPos edge(GameTestHelper helper) {
        return spawn(helper, UUID.randomUUID(), ORIGIN).anchor().east();
    }

    private static CloudPlatformEntity spawn(GameTestHelper helper, UUID owner, Vec3 relative) {
        Vec3 origin = helper.absoluteVec(relative);
        return CloudPlatforms.spawn(helper.getLevel(), owner, layout(), origin.x, origin.y, origin.z);
    }

    private static CloudLayout layout() {
        return new CloudLayout(List.of(new CloudLayout.Cell(0, 0)));
    }
}
