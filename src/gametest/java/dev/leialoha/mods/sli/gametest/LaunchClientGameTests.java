package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.TestCleanup;
import java.util.Set;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class LaunchClientGameTests {
    private LaunchClientGameTests() {
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.launch", timeoutTicks = 400, skyAccess = true)
    public static void lettingGoStopsDrifting(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        GameType mode = player.gameMode.getGameModeForPlayer();
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = CloudsDimension.get(level.getServer());
        Vec3 start = helper.absoluteVec(new Vec3(8.5, 2.0, 8.5));
        Vec3 back = player.position();
        int skyHeight = SliServerConfig.skyHeight();
        TestCleanup.after(helper, () -> {
            SliServerConfig.SKY_HEIGHT.set(skyHeight);
            player.teleportTo(level, back.x, back.y, back.z, Set.of(), 0.0F, 0.0F, true);
            player.setGameMode(mode);
        });
        var sequence = helper.startSequence();
        sequence.thenExecute(() -> {
            SliServerConfig.SKY_HEIGHT.set(SliServerConfig.DEFAULT_SKY_HEIGHT);
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(level, start.x, start.y, start.z, Set.of(), 0.0F, 0.0F, true);
        }).thenIdle(20).thenExecute(() -> helper.assertTrue(CloudCreation.startWithoutBottle(player), "the launch was refused"));
        ClientSteps.onClient(sequence, minecraft -> minecraft.options.keyUp.setDown(true));
        sequence.thenIdle(25);
        ClientSteps.onClient(sequence, minecraft -> {
            double speed = minecraft.player.getDeltaMovement().horizontalDistance();
            minecraft.options.keyUp.setDown(false);
            helper.assertTrue(speed > 0.05, "holding forward does not steer the launch: " + speed);
        });
        sequence.thenIdle(40).thenExecute(() -> helper.assertTrue(CloudCreation.boosting(player.getUUID()), "the boost ended early"));
        ClientSteps.onClient(sequence, minecraft -> {
            Vec3 motion = minecraft.player.getDeltaMovement();
            helper.assertTrue(motion.y > 0.7, "the player stopped rising: " + motion.y);
            helper.assertTrue(motion.horizontalDistance() < 0.02, "the player still drifts at " + motion.horizontalDistance());
        });
        sequence.thenExecute(() -> player.teleportTo(clouds, start.x, 200.0, start.z, Set.of(), 0.0F, 0.0F, true)).thenIdle(3)
                .thenExecute(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "the launch did not end")).thenSucceed();
    }
}
