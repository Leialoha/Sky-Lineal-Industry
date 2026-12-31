package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.AddGuestPayload;
import dev.leialoha.mods.sli.access.ChanneledWindsMenu;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.CloudGuests;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.access.SetGuestPayload;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.TestCleanup;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class AccessClientGameTests {
    private static final CloudLayout FOUR = new CloudLayout(List.of(new CloudLayout.Cell(0, 0), new CloudLayout.Cell(1, 0), new CloudLayout.Cell(0, 1), new CloudLayout.Cell(1, 1)));

    private AccessClientGameTests() {
    }

    private static CloudPlatformEntity cloud(GameTestHelper helper, UUID owner, double y) {
        Vec3 at = helper.absoluteVec(new Vec3(6.0, y - CloudLayout.THICKNESS, 6.0));
        return CloudPlatforms.spawn(helper.getLevel(), owner, FOUR, at.x, at.y, at.z);
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.access_screen", timeoutTicks = 400)
    public static void guestScreen(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        CloudPlatformEntity cloud = cloud(helper, player.getUUID(), 2.0);
        BlockPos at = new BlockPos(7, 2, 7);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(at), SliBlocks.CHANNELED_WINDS.get().defaultBlockState());
        CondenserGameTests.transformer(helper.getLevel(), helper.absolutePos(at.east()));
        var server = helper.getLevel().getServer();
        Guest first = new Guest(UUID.randomUUID(), "Breezy", Access.VISIT);
        Guest second = new Guest(UUID.randomUUID(), "Cumulus", Access.BUILD);
        Guest third = new Guest(UUID.randomUUID(), "SixteenLettersXX", Access.VISIT);
        List.of(first, second, third).forEach(guest -> CloudAccess.set(server, player.getUUID(), guest));
        TestCleanup.after(helper, () -> {
            player.closeContainer();
            List.of(first, second, third).forEach(guest -> CloudAccess.set(server, player.getUUID(), new Guest(guest.id(), guest.name(), Access.NONE)));
            cloud.discard();
        });
        var sequence = helper.startSequence();
        sequence.thenExecute(() -> ClientSteps.lookAt(helper, at, Direction.SOUTH, 2.2))
                .thenWaitUntil(ClientSteps.waitForCrosshair(helper, at)).thenIdle(30);
        ClientSteps.screenshot(sequence, "winds-world", true);
        ClientSteps.onClient(sequence, ClientSteps::useCrosshair);
        sequence.thenWaitUntil(() -> ClientSteps.checkOnClient(minecraft -> {
            ChanneledWindsMenu menu = ClientSteps.openMenu(minecraft, SliBlocks.CHANNELED_WINDS_MENU.get());
            helper.assertValueEqual(menu.guests().size(), 3, "guests on the client");
        })).thenIdle(5);
        ClientSteps.onClient(sequence, minecraft -> minecraft.getConnection().send(new SetGuestPayload(minecraft.player.containerMenu.containerId, first.id(), Access.BUILD)));
        ClientSteps.onClient(sequence, minecraft -> minecraft.getConnection().send(new AddGuestPayload(minecraft.player.containerMenu.containerId, minecraft.player.getGameProfile().name())));
        sequence.thenIdle(10);
        ClientSteps.screenshot(sequence, "winds-screen", true);
        ClientSteps.onClient(sequence, minecraft -> minecraft.getConnection().send(new SetGuestPayload(minecraft.player.containerMenu.containerId, second.id(), Access.NONE)));
        sequence.thenIdle(10).thenExecute(() -> {
            List<Guest> guests = CloudGuests.get(server).list(player.getUUID());
            helper.assertValueEqual(guests, List.of(new Guest(first.id(), first.name(), Access.BUILD), third), "guests after editing");
        });
        ClientSteps.onClient(sequence, minecraft -> ClientSteps.typeInto(minecraft, box -> true, "e"));
        sequence.thenIdle(3);
        ClientSteps.onClient(sequence, minecraft -> ClientSteps.openMenu(minecraft, SliBlocks.CHANNELED_WINDS_MENU.get()));
        sequence.thenSucceed();
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.access_fall", timeoutTicks = 400)
    public static void strangerFalls(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        GameType mode = player.gameMode.getGameModeForPlayer();
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity cloud = cloud(helper, owner, 10.0);
        BlockPos anchor = cloud.anchor();
        for (BlockPos pos : BlockPos.betweenClosed(anchor, anchor.offset(3, 1, 3))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        }
        BlockPos chest = anchor.offset(1, 1, 1);
        helper.getLevel().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        CloudAccess.set(helper.getLevel().getServer(), owner, new Guest(player.getUUID(), "guest", Access.VISIT));
        TestCleanup.after(helper, () -> {
            cloud.discard();
            player.setGameMode(mode);
            player.setHealth(player.getMaxHealth());
        });
        var sequence = helper.startSequence();
        sequence.thenExecute(() -> {
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(helper.getLevel(), anchor.getX() + 1.5, anchor.getY() + 2.0, anchor.getZ() + 1.5, Set.of(), 0.0F, 60.0F, true);
        }).thenIdle(30).thenExecute(() -> helper.assertTrue(player.getY() > anchor.getY() + 1.8, "a visitor fell: " + (player.getY() - anchor.getY())));
        ClientSteps.screenshot(sequence, "stranger-before", false);
        sequence.thenExecute(() -> CloudAccess.set(helper.getLevel().getServer(), owner, new Guest(player.getUUID(), "guest", Access.NONE)));
        sequence.thenIdle(6);
        ClientSteps.screenshot(sequence, "stranger-falling", false);
        sequence.thenWaitUntil(() -> helper.assertTrue(player.getY() < anchor.getY() - 2.0, "the stranger did not fall: " + (player.getY() - anchor.getY())));
        sequence.thenIdle(30);
        ClientSteps.onClient(sequence, minecraft -> {
            helper.assertTrue(minecraft.player.getY() < anchor.getY() - 2.0, "the client did not fall");
            helper.assertTrue(minecraft.level.getBlockState(chest).is(Blocks.CHEST), "the chest did not form back on the client");
            helper.assertTrue(minecraft.level.getBlockState(anchor.offset(1, 0, 1)).is(Blocks.OAK_PLANKS), "the planks did not form back on the client");
        });
        sequence.thenExecute(() -> helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after falling through")).thenSucceed();
    }
}
