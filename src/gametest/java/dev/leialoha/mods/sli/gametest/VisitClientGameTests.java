package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.leialoha.mods.sli.visit.CloudLinks;
import dev.leialoha.mods.sli.visit.Invites;
import dev.leialoha.mods.sli.visit.Visits;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.TestCleanup;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class VisitClientGameTests {
    private VisitClientGameTests() {
    }

    private static void chat(GameTestSequence sequence, ChatVisiblity visibility) {
        ClientSteps.onClient(sequence, minecraft -> {
            minecraft.options.chatVisibility().set(visibility);
            minecraft.options.broadcastOptions();
        });
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.visit", timeoutTicks = 1600, skyAccess = true)
    public static void acceptAnInvite(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        GameType mode = player.gameMode.getGameModeForPlayer();
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = CloudsDimension.get(level.getServer());
        ServerPlayer host = helper.makeMockServerPlayerInLevel();
        UUID id = host.getUUID();
        Vec3 start = helper.absoluteVec(new Vec3(8.5, 2.0, 8.5));
        Vec3 back = player.position();
        CloudPlatformEntity cloud = CloudPlatforms.spawn(clouds, id, CloudsGameTests.NINE, start.x, 220.0, start.z);
        BlockPos anchor = cloud.anchor();
        clouds.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(anchor), 2);
        CloudsGameTests.machines(clouds, anchor, 1);
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SliItems.WIND_IN_A_BOTTLE.get()));
        TestCleanup.after(helper, () -> {
            Visits.end(player);
            CloudAccess.set(level.getServer(), id, new Guest(player.getUUID(), "guest", Access.NONE));
            BlockPos.betweenClosed(anchor, anchor.offset(5, 2, 5)).forEach(pos -> clouds.removeBlock(pos, false));
            CloudPlatforms.all(clouds).stream().filter(found -> found.owner().filter(id::equals).isPresent()).forEach(CloudPlatformEntity::discard);
            player.teleportTo(level, back.x, back.y, back.z, Set.of(), 0.0F, 0.0F, true);
            player.setGameMode(mode);
            player.setHealth(player.getMaxHealth());
        });
        var sequence = helper.startSequence();
        chat(sequence, ChatVisiblity.FULL);
        sequence.thenExecute(() -> {
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(level, start.x, start.y, start.z, Set.of(), 0.0F, 0.0F, true);
        }).thenWaitUntil(() -> helper.assertTrue(CloudLinks.get(level.getServer()).find(id).isPresent(), "the cloud was never linked"))
                .thenIdle(20)
                .thenExecute(() -> helper.assertTrue(Invites.invite(host, player), "the invite was refused")).thenIdle(10);
        ClientSteps.screenshot(sequence, "visit-invite", true);
        chat(sequence, ChatVisiblity.HIDDEN);
        ClientSteps.onClient(sequence, minecraft -> minecraft.getConnection().sendUnattendedCommand("sli visit " + id, null));
        sequence.thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isPresent(), "clicking did not launch the player"))
                .thenWaitUntil(() -> helper.assertTrue(player.level() == clouds, "the player did not arrive"))
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "the player did not land"))
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertTrue(player.level() == clouds && Math.abs(player.getY() - anchor.getY()) < 1.05, "the player is not on the cloud: " + (player.getY() - anchor.getY()));
                    helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after landing");
                });
        ClientSteps.screenshot(sequence, "visit-landed", false);
        ClientSteps.onClient(sequence, minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        sequence.thenExecute(() -> player.teleportTo(clouds, anchor.getX() + 14.0, anchor.getY() - 4.0, anchor.getZ() + 3.0, Set.of(), 0.0F, 0.0F, true))
                .thenWaitUntil(() -> helper.assertTrue(player.getY() < anchor.getY() - CloudAccess.BELOW, "the player did not fall"));
        ClientSteps.screenshot(sequence, "visit-puff", false);
        sequence.thenWaitUntil(() -> helper.assertTrue(player.level() == level, "the player was not taken home"));
        ClientSteps.onClient(sequence, minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        sequence.thenWaitUntil(() -> helper.assertTrue(player.connection.hasClientLoaded(), "the client is still loading"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(player.position().distanceTo(start) < 0.6, "the player came back to " + player.position() + " instead of " + start);
                    helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after coming home");
                }).thenSucceed();
    }
}
