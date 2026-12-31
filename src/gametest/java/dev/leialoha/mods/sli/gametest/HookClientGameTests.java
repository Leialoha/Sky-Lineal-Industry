package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.hook.SkyHookBlock;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class HookClientGameTests {
    private HookClientGameTests() {
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.client.hook_mounts", timeoutTicks = 400)
    public static void hookMounts(GameTestHelper helper) {
        BlockPos middle = new BlockPos(4, 4, 4);
        BlockPos wallHook = middle.south();
        for (int x = 2; x <= 6; x++) {
            helper.setBlock(new BlockPos(x, 4, 4), Blocks.STONE);
        }
        BlockState copper = SliBlocks.COPPER_SKY_HOOK.get().defaultBlockState();
        BlockState diamond = SliBlocks.DIAMOND_SKY_HOOK.get().defaultBlockState();
        helper.setBlock(new BlockPos(3, 3, 4), copper);
        helper.setBlock(new BlockPos(5, 3, 4), diamond);
        helper.setBlock(new BlockPos(2, 4, 5), copper.setValue(SkyHookBlock.SUPPORT, Direction.NORTH));
        helper.setBlock(new BlockPos(6, 4, 5), diamond.setValue(SkyHookBlock.SUPPORT, Direction.NORTH));
        helper.setBlock(new BlockPos(1, 4, 4), copper.setValue(SkyHookBlock.SUPPORT, Direction.EAST));
        helper.setBlock(new BlockPos(7, 4, 4), diamond.setValue(SkyHookBlock.SUPPORT, Direction.WEST));
        var sequence = helper.startSequence();
        ClientSteps.holdItem(sequence, helper, 0, new ItemStack(SliBlocks.IRON_SKY_HOOK.get()));
        sequence.thenExecute(() -> ClientSteps.lookAt(helper, middle, Direction.SOUTH, 3.0))
                .thenWaitUntil(ClientSteps.waitForCrosshair(helper, middle));
        ClientSteps.onClient(sequence, ClientSteps::useCrosshair);
        sequence.thenWaitUntil(() -> {
            BlockState state = helper.getBlockState(wallHook);
            helper.assertTrue(state.is(SliBlocks.IRON_SKY_HOOK.get()) && state.getValue(SkyHookBlock.SUPPORT) == Direction.NORTH, "the click did not place a wall hook");
        });
        ClientSteps.screenshot(sequence, "hook-mounts", false);
        sequence.thenSucceed();
    }
}
