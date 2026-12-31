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
import dev.leialoha.mods.sli.visit.Visits;
import dev.leialoha.mods.sli.web.Strand;
import dev.leialoha.mods.sli.web.Web;
import dev.leialoha.mods.sli.web.WebAim;
import dev.leialoha.mods.sli.web.WebView;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.TestCleanup;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class WebClientGameTests {
    private WebClientGameTests() {
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, Block block) {
        BlockPos.betweenClosed(from, to).forEach(pos -> level.setBlock(pos, block.defaultBlockState(), 2));
    }

    private static void house(ServerLevel level, BlockPos anchor) {
        fill(level, anchor.offset(0, 0, 1), anchor.offset(5, 0, 5), Blocks.GRASS_BLOCK);
        fill(level, anchor.offset(1, 1, 2), anchor.offset(4, 3, 5), Blocks.OAK_PLANKS);
        fill(level, anchor.offset(2, 2, 2), anchor.offset(3, 2, 2), Blocks.GLASS);
        fill(level, anchor.offset(0, 4, 1), anchor.offset(5, 4, 5), Blocks.DARK_OAK_PLANKS);
        fill(level, anchor.offset(1, 5, 2), anchor.offset(4, 5, 4), Blocks.DARK_OAK_PLANKS);
        level.setBlock(anchor.offset(0, 1, 1), Blocks.CHEST.defaultBlockState(), 2);
        level.setBlock(anchor.offset(5, 1, 1), Blocks.POPPY.defaultBlockState(), 2);
    }

    private static void tree(ServerLevel level, BlockPos anchor) {
        fill(level, anchor.offset(0, 0, 1), anchor.offset(5, 0, 5), Blocks.MOSS_BLOCK);
        BlockPos.betweenClosed(anchor.offset(1, 4, 1), anchor.offset(5, 6, 5))
                .forEach(pos -> level.setBlock(pos, Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2));
        fill(level, anchor.offset(3, 1, 3), anchor.offset(3, 5, 3), Blocks.CHERRY_LOG);
        level.setBlock(anchor.offset(0, 0, 4), Blocks.WATER.defaultBlockState(), 2);
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.web", timeoutTicks = 700, skyAccess = true)
    public static void travelAlongTheWeb(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        GameType mode = player.gameMode.getGameModeForPlayer();
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = CloudsDimension.get(level.getServer());
        Vec3 back = player.position();
        Vec3 at = helper.absoluteVec(new Vec3(8.0, 8.0, 8.0));
        List<UUID> hosts = List.of(UUID.randomUUID(), UUID.randomUUID());
        level.getServer().services().nameToIdCache().add(new NameAndId(hosts.get(0), "Breezy"));
        level.getServer().services().nameToIdCache().add(new NameAndId(hosts.get(1), "Cumulus"));
        List<CloudPlatformEntity> spawned = new ArrayList<>();
        CloudPlatformEntity own = CloudPlatforms.spawn(level, player.getUUID(), CloudsGameTests.NINE, at.x, at.y - CloudLayout.THICKNESS, at.z);
        spawned.add(own);
        spawned.add(CloudPlatforms.spawn(clouds, hosts.get(0), CloudsGameTests.NINE, at.x - 40.0, 220.0, at.z + 300.0));
        spawned.add(CloudPlatforms.spawn(clouds, hosts.get(1), CloudsGameTests.NINE, at.x + 160.0, 220.0, at.z + 300.0));
        List<BlockPos> anchors = spawned.stream().map(CloudPlatformEntity::anchor).toList();
        for (BlockPos anchor : anchors.subList(1, 3)) {
            clouds.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(anchor), 2);
            clouds.getChunkAt(anchor);
            CloudsGameTests.machines(clouds, anchor, 1);
        }
        CloudsGameTests.machines(level, anchors.getFirst(), 1);
        house(clouds, anchors.get(1));
        tree(clouds, anchors.get(2));
        hosts.forEach(host -> CloudAccess.set(level.getServer(), host, new Guest(player.getUUID(), "guest", Access.VISIT)));
        TestCleanup.after(helper, () -> {
            Visits.end(player);
            player.getInventory().clearContent();
            hosts.forEach(host -> CloudAccess.set(level.getServer(), host, new Guest(player.getUUID(), "guest", Access.NONE)));
            for (int i = 0; i < anchors.size(); i++) {
                ServerLevel side = i == 0 ? level : clouds;
                UUID owner = i == 0 ? player.getUUID() : hosts.get(i - 1);
                fill(side, anchors.get(i), anchors.get(i).offset(5, 6, 5), Blocks.AIR);
                CloudPlatforms.all(side).stream().filter(cloud -> cloud.owner().filter(owner::equals).isPresent()).forEach(CloudPlatformEntity::discard);
            }
            player.teleportTo(level, back.x, back.y, back.z, Set.of(), 0.0F, 0.0F, true);
            player.setGameMode(mode);
            player.setHealth(player.getMaxHealth());
        });
        BlockPos home = anchors.getFirst();
        var sequence = helper.startSequence();
        sequence.thenExecute(() -> {
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(level, home.getX() + 3.0, home.getY(), home.getZ() + 3.0, Set.of(), -12.0F, -22.0F, true);
        });
        ClientSteps.holdItem(sequence, helper, 0, new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get(), 2));
        sequence.thenWaitUntil(() -> helper.assertValueEqual(Web.strands(player).size(), 2, "strands"))
                .thenIdle(40);
        ClientSteps.onClient(sequence, minecraft -> {
            helper.assertValueEqual(WebView.strands().size(), 2, "strands on the client");
            hosts.forEach(host -> helper.assertTrue(WebView.model(host) != null && WebView.model(host).model().count() > 20, "a copy did not arrive"));
        });
        ClientSteps.screenshot(sequence, "web-world", true);
        sequence.thenExecute(() -> {
            List<Strand> strands = Web.strands(player);
            Vec3 look = WebAim.place(strands).get(strands.stream().map(Strand::owner).toList().indexOf(hosts.getFirst()));
            player.teleportTo(level, home.getX() + 3.0, home.getY(), home.getZ() + 3.0, Set.of(),
                    (float) Math.toDegrees(Math.atan2(-look.x, look.z)), (float) -Math.toDegrees(Math.asin(look.y)), true);
        }).thenIdle(10);
        ClientSteps.screenshot(sequence, "web-aimed", true);
        ClientSteps.onClient(sequence, minecraft -> minecraft.gameMode.useItem(minecraft.player, net.minecraft.world.InteractionHand.MAIN_HAND));
        sequence.thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isPresent(), "the bottle did not launch the player"))
                .thenWaitUntil(() -> helper.assertTrue(player.level() == clouds, "the player did not arrive: " + player.position() + " " + CloudCreation.phase(player.getUUID())))
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(player.getUUID()).isEmpty(), "the player did not land: " + player.position() + " in " + player.level().dimension() + " " + player.onGround()))
                .thenWaitUntil(() -> helper.assertTrue(Web.strands(player).size() == 1 && Web.strands(player).getFirst().kind() == Strand.Kind.HOME, "there is no way home: " + player.position() + " " + Web.strands(player) + Visits.of(player)))
                .thenExecute(() -> {
                    helper.assertValueEqual(player.getInventory().countItem(SliItems.CLOUD_IN_A_BOTTLE.get()), 1, "bottles after the trip");
                    helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after the trip");
                    player.teleportTo(clouds, player.getX(), player.getY(), player.getZ(), Set.of(), Web.strands(player).getFirst().yaw() + 8.0F, -18.0F, true);
                }).thenIdle(30);
        ClientSteps.screenshot(sequence, "web-home", true);
        sequence.thenSucceed();
    }
}
