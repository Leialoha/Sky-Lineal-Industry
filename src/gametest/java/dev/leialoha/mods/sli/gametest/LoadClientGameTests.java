package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.client.PreviewOverlay;
import dev.leialoha.mods.sli.client.StressOverlay;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.weight.PreviewResult;
import dev.leialoha.mods.sli.weight.Structures;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class LoadClientGameTests {
    private LoadClientGameTests() {
    }

    @GameTestCase(template = "testkit/floor_24x12x12", batch = "sli.client.preview", timeoutTicks = 400)
    public static void placementPreview(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 origin = helper.absoluteVec(new Vec3(3.0, 4.75, 5.0));
        BlockPos edge = CloudPlatforms.spawn(level, UUID.randomUUID(), new CloudLayout(List.of(new CloudLayout.Cell(0, 0))), origin.x, origin.y, origin.z).anchor().east();
        extend(level, edge, 0, 4);
        var sequence = helper.startSequence();
        ClientSteps.holdItem(sequence, helper, 0, new ItemStack(Items.STONE_BRICKS));
        shootPreview(sequence, helper, edge.east(4), false, false, "preview-safe");
        sequence.thenExecute(() -> extend(level, edge, 5, 9));
        shootPreview(sequence, helper, edge.east(9), true, false, "preview-strained");
        sequence.thenExecute(() -> extend(level, edge, 10, 12));
        shootPreview(sequence, helper, edge.east(12), false, true, "preview-breaks");
        ClientSteps.holdItem(sequence, helper, 0, ItemStack.EMPTY);
        sequence.thenWaitUntil(() -> ClientSteps.checkOnClient(minecraft -> helper.assertTrue(PreviewOverlay.current() == null, "the preview stayed without a block in hand")))
                .thenSucceed();
    }

    private static void extend(ServerLevel level, BlockPos edge, int from, int to) {
        for (int i = from; i <= to; i++) {
            level.setBlockAndUpdate(edge.east(i), Blocks.STONE_BRICKS.defaultBlockState());
        }
    }

    private static void shootPreview(GameTestSequence sequence, GameTestHelper helper, BlockPos end, boolean strained, boolean breaks, String name) {
        BlockPos target = helper.relativePos(end);
        sequence.thenExecute(() -> ClientSteps.lookAt(helper, target, Direction.EAST, 3.5))
                .thenWaitUntil(ClientSteps.waitForCrosshair(helper, target))
                .thenWaitUntil(() -> ClientSteps.checkOnClient(minecraft -> {
                    PreviewResult result = PreviewOverlay.current();
                    helper.assertTrue(result != null && result.request().pos().equals(end.east()), "no preview for the end of the row");
                    helper.assertTrue(result.strained() == strained && result.breaks() == breaks, "the preview is wrong: " + result);
                }));
        ClientSteps.screenshot(sequence, name, false);
    }

    @GameTestCase(template = "testkit/floor_12x12x12", batch = "sli.client.load_stress", timeoutTicks = 400)
    public static void stressAndCracks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 origin = helper.absoluteVec(new Vec3(3.0, 4.75, 5.0));
        BlockPos anchor = CloudPlatforms.spawn(level, UUID.randomUUID(), new CloudLayout(List.of(new CloudLayout.Cell(0, 0))), origin.x, origin.y, origin.z).anchor();
        BlockPos light = anchor.above(2);
        for (int i = 0; i <= 4; i++) {
            level.setBlockAndUpdate(anchor.east(i), Blocks.STONE_BRICKS.defaultBlockState());
        }
        level.setBlockAndUpdate(anchor.above(), Blocks.STONE_BRICKS.defaultBlockState());
        for (int i = 0; i <= 3; i++) {
            level.setBlockAndUpdate(light.east(i), Blocks.STONE_BRICKS.defaultBlockState());
        }
        level.setBlockAndUpdate(anchor.east(3).above(), Blocks.DEEPSLATE.defaultBlockState());
        level.setBlockAndUpdate(anchor.east(4).above(), Blocks.DEEPSLATE.defaultBlockState());
        BlockPos middle = helper.relativePos(anchor.east(2));
        var sequence = helper.startSequence();
        ClientSteps.holdItem(sequence, helper, 0, new ItemStack(Items.SPYGLASS));
        sequence.thenExecute(() -> ClientSteps.lookAt(helper, middle, Direction.SOUTH, 5.0))
                .thenWaitUntil(() -> ClientSteps.checkOnClient(minecraft -> helper.assertTrue(StressOverlay.shown() > 0, "no stress reached the client")));
        ClientSteps.screenshot(sequence, "load-stress", false);
        sequence.thenExecute(() -> {
            SliServerConfig.WARNING_TICKS.set(400);
            level.setBlockAndUpdate(anchor.east(4).above(2), Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(anchor.east(4).above(3), Blocks.OBSIDIAN.defaultBlockState());
        }).thenIdle(230).thenExecute(() -> helper.assertTrue(Structures.cracking(level, anchor.east(2)), "the ledge is not cracking"));
        ClientSteps.holdItem(sequence, helper, 0, ItemStack.EMPTY);
        ClientSteps.screenshot(sequence, "load-cracks", false);
        sequence.thenExecute(() -> SliServerConfig.WARNING_TICKS.set(SliServerConfig.DEFAULT_WARNING_TICKS)).thenSucceed();
    }
}
