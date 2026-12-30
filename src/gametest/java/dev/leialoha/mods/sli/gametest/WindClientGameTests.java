package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.wind.BreezeTransformerBlockEntity;
import dev.leialoha.mods.sli.wind.BreezeTransformerItem;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class WindClientGameTests {
    private WindClientGameTests() {
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.client.wind", timeoutTicks = 400)
    public static void transformerLooks(GameTestHelper helper) {
        BlockPos filled = new BlockPos(5, 2, 4);
        helper.setBlock(new BlockPos(3, 2, 4), SliBlocks.BREEZE_TRANSFORMER.get());
        CondenserGameTests.transformer(helper.getLevel(), helper.absolutePos(filled));
        ItemStack boots = new ItemStack(SliItems.CLOUD_BOOTS.get());
        CloudBoots.addCharge(boots, 40);
        ((BreezeTransformerBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(filled))).setItem(0, boots);
        List<ItemStack> items = List.of(BreezeTransformerItem.stack(false), BreezeTransformerItem.stack(true), new ItemStack(SliItems.HARNESS.get()),
                new ItemStack(SliItems.ROPE.get()), new ItemStack(SliItems.TETHERING_CABLE.get()), new ItemStack(SliItems.COPPER_SKY_HOOK.get()),
                new ItemStack(SliItems.IRON_SKY_HOOK.get()), new ItemStack(SliItems.DIAMOND_SKY_HOOK.get()), new ItemStack(SliItems.CLOUD_CONDENSER.get()));
        var sequence = helper.startSequence();
        sequence.thenExecute(() -> {
            ServerPlayer player = ClientSteps.player(helper);
            for (int i = 0; i < items.size(); i++) {
                player.getInventory().setItem(i, items.get(i));
            }
            ClientSteps.lookAt(helper, filled, Direction.SOUTH, 2.2);
        }).thenWaitUntil(ClientSteps.waitForCrosshair(helper, filled)).thenIdle(30);
        ClientSteps.screenshot(sequence, "transformer-world", true);
        ClientSteps.onClient(sequence, ClientSteps::useCrosshair);
        sequence.thenIdle(10);
        ClientSteps.onClient(sequence, minecraft -> ClientSteps.openMenu(minecraft, SliBlocks.BREEZE_TRANSFORMER_MENU.get()));
        ClientSteps.screenshot(sequence, "transformer-screen", true);
        sequence.thenExecute(() -> {
            ClientSteps.player(helper).closeContainer();
            ClientSteps.player(helper).getInventory().clearContent();
        }).thenSucceed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.client.wind_countdown", timeoutTicks = 400, skyAccess = true)
    public static void countdownLooks(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 2, 4);
        Vec3 origin = helper.absoluteVec(new Vec3(4.0, 2.0 - CloudLayout.THICKNESS, 4.0));
        CloudPlatformEntity platform = CloudPlatforms.spawn(helper.getLevel(), ClientSteps.player(helper).getUUID(),
                new CloudLayout(List.of(new CloudLayout.Cell(0, 0))), origin.x, origin.y, origin.z);
        CondenserGameTests.windless(helper.getLevel(), helper.absolutePos(at));
        var sequence = helper.startSequence();
        sequence.thenIdle(5).thenExecute(() -> platform.restoreGrowth(5));
        sequence.thenExecute(() -> ClientSteps.lookAt(helper, at, Direction.SOUTH, 2.2))
                .thenWaitUntil(ClientSteps.waitForCrosshair(helper, at))
                .thenWaitUntil(() -> helper.assertTrue(platform.showsCountdownTo(ClientSteps.player(helper)), "the owner does not see the countdown"))
                .thenIdle(30);
        sequence.thenWaitUntil(() -> helper.assertTrue(platform.tickCount % 20 == 8, "waiting for the red part of the second"));
        ClientSteps.screenshot(sequence, "countdown-bar", true);
        sequence.thenWaitUntil(() -> helper.assertTrue(platform.tickCount % 20 == 1, "waiting for the white part of the second"));
        ClientSteps.screenshot(sequence, "countdown-blink", true);
        ClientSteps.onClient(sequence, ClientSteps::useCrosshair);
        sequence.thenIdle(10);
        ClientSteps.onClient(sequence, minecraft -> ClientSteps.openMenu(minecraft, SliBlocks.CLOUD_CONDENSER_MENU.get()));
        ClientSteps.screenshot(sequence, "countdown-screen", true);
        sequence.thenExecute(() -> {
            ClientSteps.player(helper).closeContainer();
            platform.discard();
        }).thenSucceed();
    }
}
