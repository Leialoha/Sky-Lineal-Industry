package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.leialoha.mods.sli.sky.CloudMoves;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.TestCleanup;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class CloudsClientGameTests {
    private CloudsClientGameTests() {
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.clouds", timeoutTicks = 1200)
    public static void rideToTheClouds(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        GameType mode = player.gameMode.getGameModeForPlayer();
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = CloudsDimension.get(level.getServer());
        Vec3 at = helper.absoluteVec(new Vec3(6.0, 8.0 - CloudLayout.THICKNESS, 6.0));
        CloudPlatformEntity cloud = CloudPlatforms.spawn(level, player.getUUID(), CloudsGameTests.NINE, at.x, at.y, at.z);
        BlockPos anchor = cloud.anchor();
        CloudsGameTests.machines(level, anchor, 2);
        level.setBlockAndUpdate(anchor.offset(0, 0, 4), Blocks.OAK_LOG.defaultBlockState());
        Vec3 back = player.position();
        TestCleanup.after(helper, () -> {
            CloudMoves.cancel(player.getUUID());
            player.closeContainer();
            for (ServerLevel side : List.of(level, clouds)) {
                BlockPos.betweenClosed(anchor, anchor.offset(5, 2, 5)).forEach(pos -> side.removeBlock(pos, false));
                CloudPlatforms.all(side).stream().filter(found -> found.owner().filter(player.getUUID()::equals).isPresent()).forEach(CloudPlatformEntity::discard);
            }
            player.teleportTo(level, back.x, back.y, back.z, Set.of(), 0.0F, 0.0F, true);
            player.setGameMode(mode);
            player.setHealth(player.getMaxHealth());
        });
        var sequence = helper.startSequence();
        sequence.thenExecute(() -> {
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(level, anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 2.8, Set.of(), 180.0F, 40.0F, true);
        }).thenWaitUntil(ClientSteps.waitForCrosshair(helper, helper.relativePos(anchor))).thenIdle(30);
        ClientSteps.onClient(sequence, ClientSteps::useCrosshair);
        sequence.thenIdle(10);
        ClientSteps.screenshot(sequence, "move-screen", true);
        ClientSteps.onClient(sequence, minecraft -> ClientSteps.clickWidget(minecraft, widget -> widget.getMessage().getString().equals("Move to the clouds")));
        sequence.thenIdle(30);
        ClientSteps.screenshot(sequence, "move-countdown", true);
        ClientSteps.onClient(sequence, minecraft -> ClientSteps.openMenu(minecraft, dev.leialoha.mods.sli.registry.SliBlocks.CHANNELED_WINDS_MENU.get()));
        sequence.thenWaitUntil(() -> helper.assertTrue(player.level() == clouds, "the player did not ride along"))
                .thenWaitUntil(() -> helper.assertTrue(player.connection.hasClientLoaded(), "the client is still loading"))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(player.level() == clouds && Math.abs(player.getY() - anchor.getY()) < 0.05, "the player fell off: " + (player.getY() - anchor.getY()));
                    player.teleportTo(clouds, anchor.getX() + 5.0, anchor.getY(), anchor.getZ() + 5.0, Set.of(), 100.0F, 8.0F, true);
                }).thenIdle(20);
        ClientSteps.onClient(sequence, minecraft -> helper.assertTrue(CloudsDimension.is(minecraft.level), "the client is not in the clouds"));
        ClientSteps.screenshot(sequence, "clouds-sunset", false);
        sequence.thenExecute(() -> player.teleportTo(clouds, anchor.getX() + 5.0, anchor.getY(), anchor.getZ() + 5.0, Set.of(), -45.0F, 45.0F, true)).thenIdle(10);
        ClientSteps.screenshot(sequence, "clouds-below", false);
        sequence.thenExecute(() -> {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40));
            player.teleportTo(clouds, anchor.getX() + 5.0, 206.0, anchor.getZ() + 5.0, Set.of(), 60.0F, 14.0F, true);
        }).thenIdle(12);
        ClientSteps.screenshot(sequence, "clouds-high", false);
        sequence.thenExecute(() -> player.teleportTo(clouds, anchor.getX() + 20.0, clouds.getMinY() + 6.0, anchor.getZ() + 20.0, Set.of(), 0.0F, 0.0F, true))
                .thenWaitUntil(() -> helper.assertTrue(player.level() == level, "the player did not fall into the Overworld"));
        sequence.thenExecute(() -> helper.assertTrue(player.getY() > level.getMaxY() - 40.0, "fell in at " + player.getY())).thenSucceed();
    }
}
