package dev.leialoha.mods.sli.gametest;

import com.mojang.serialization.JsonOps;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.CloudGuests;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.bottle.ReturnPoint;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.leialoha.mods.sli.visit.CloudLinks;
import dev.leialoha.mods.sli.visit.Invites;
import dev.leialoha.mods.sli.visit.Visit;
import dev.leialoha.mods.sli.visit.Visits;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class VisitGameTests {
    private VisitGameTests() {
    }

    private static ServerPlayer survivor(GameTestHelper helper, double x) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.setPos(helper.absoluteVec(new Vec3(x, 2.0, 2.5)));
        return player;
    }

    private static CloudPlatformEntity cloud(GameTestHelper helper, ServerLevel level, UUID owner, int transformers) {
        Vec3 at = helper.absoluteVec(new Vec3(12.0, 8.0 - CloudLayout.THICKNESS, 12.0));
        CloudPlatformEntity cloud = CloudPlatforms.spawn(level, owner, CloudsGameTests.NINE, at.x, CloudsDimension.is(level) ? 220.0 : at.y, at.z);
        level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(cloud.anchor()), 2);
        CloudsGameTests.machines(level, cloud.anchor(), transformers);
        return cloud;
    }

    private static Optional<CloudPlatformEntity> find(ServerLevel level, UUID owner) {
        return CloudPlatforms.all(level).stream().filter(cloud -> !cloud.isRemoved() && cloud.owner().filter(owner::equals).isPresent()).findFirst();
    }

    private static boolean linked(ServerPlayer host) {
        return CloudLinks.get(host.level().getServer()).find(host.getUUID()).isPresent();
    }

    private static boolean give(ServerPlayer host, ServerPlayer guest) {
        ItemStack held = host.getItemInHand(InteractionHand.MAIN_HAND);
        return held.interactLivingEntity(host, guest, InteractionHand.MAIN_HAND).consumesAction();
    }

    private static void click(ServerPlayer guest, UUID host) {
        guest.level().getServer().getCommands().performPrefixedCommand(guest.createCommandSourceStack(), "sli visit " + host);
    }

    private static void rise(ServerPlayer guest) {
        if (CloudCreation.boosting(guest.getUUID())) {
            guest.setPos(guest.getX(), guest.getY() + 1.0, guest.getZ());
        }
    }

    private static Access access(ServerPlayer host, ServerPlayer guest) {
        return CloudGuests.get(host.level().getServer()).guard(host.getUUID()).accessOf(guest.getUUID());
    }

    private static int bottles(ServerPlayer host) {
        return host.getInventory().countItem(SliItems.WIND_IN_A_BOTTLE.get());
    }

    private static void clean(ServerLevel level, BlockPos anchor, UUID owner) {
        BlockPos.betweenClosed(anchor, anchor.offset(5, 2, 5)).forEach(pos -> level.removeBlock(pos, false));
        find(level, owner).ifPresent(CloudPlatformEntity::discard);
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.visit_far", timeoutTicks = 1600, skyAccess = true)
    public static void bottleReachesAFarCloudAndJumpingOffLeadsHome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = CloudsDimension.get(level.getServer());
        ServerPlayer host = survivor(helper, 3.5);
        ServerPlayer guest = survivor(helper, 5.5);
        UUID id = host.getUUID();
        BlockPos anchor = cloud(helper, clouds, id, 1).anchor();
        Vec3 start = guest.position();
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SliItems.WIND_IN_A_BOTTLE.get(), 2));
        helper.startSequence()
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, linked(host), "the cloud was never linked"))
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, find(clouds, id).isEmpty(), "the cloud stayed loaded"))
                .thenExecute(() -> {
                    helper.assertTrue(give(host, guest), "the bottle was refused");
                    helper.assertTrue(Invites.pending(id, guest.getUUID()), "there is no invite");
                    helper.assertValueEqual(bottles(host), 2, "bottles before accepting");
                    helper.assertValueEqual(access(host, guest), Access.NONE, "permission before accepting");
                    click(guest, id);
                })
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, CloudCreation.phase(guest.getUUID()).isPresent(), "the guest was never launched"))
                .thenExecute(() -> {
                    helper.assertValueEqual(bottles(host), 1, "bottles after accepting");
                    helper.assertValueEqual(access(host, guest), Access.VISIT, "permission after accepting");
                })
                .thenWaitUntil(() -> {
                    rise(guest);
                    helper.assertTrue(guest.level() == clouds, "the guest did not reach the cloud: " + guest.getY());
                })
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, find(clouds, id).isPresent(), "the cloud did not load"))
                .thenExecute(() -> {
                    helper.assertTrue(guest.getY() > anchor.getY() + 8.0, "the guest arrived too low");
                    helper.assertTrue(guest.hasEffect(MobEffects.SLOW_FALLING), "the guest falls fast");
                    guest.setPos(anchor.getX() + 3.5, anchor.getY(), anchor.getZ() + 3.5);
                    guest.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(guest.getUUID()).isEmpty(), "the trip did not end on the cloud"))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(guest.level() == clouds && Visits.visiting(guest, id), "the guest was sent home while on the cloud");
                    guest.setOnGround(false);
                    guest.setPos(guest.getX(), anchor.getY() - 10.0, guest.getZ());
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(guest.level() == clouds, "the guest was taken home too early");
                    guest.setPos(guest.getX(), anchor.getY() - 20.0, guest.getZ());
                })
                .thenWaitUntil(() -> helper.assertTrue(guest.level() == level, "the guest was not taken home"))
                .thenExecute(() -> {
                    helper.assertTrue(guest.position().distanceTo(start) < 0.01, "the guest came back to " + guest.position() + " instead of " + start);
                    helper.assertTrue(Visits.of(guest).isEmpty(), "the visit did not end");
                    helper.assertValueEqual(access(host, guest), Access.VISIT, "permission after leaving");
                    clean(clouds, anchor, id);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.visit_removed", timeoutTicks = 800, skyAccess = true)
    public static void removedVisitorsAreTakenHome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer host = survivor(helper, 3.5);
        ServerPlayer guest = survivor(helper, 5.5);
        UUID id = host.getUUID();
        BlockPos anchor = cloud(helper, level, id, 1).anchor();
        host.setPos(host.getX() + 60.0, host.getY(), host.getZ());
        guest.setPos(guest.getX() + 60.0, guest.getY(), guest.getZ());
        Vec3 start = guest.position();
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SliItems.WIND_IN_A_BOTTLE.get()));
        helper.startSequence()
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, linked(host), "the cloud was never linked"))
                .thenExecute(() -> {
                    helper.assertTrue(give(host, guest), "the bottle was refused");
                    click(guest, id);
                })
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, CloudCreation.phase(guest.getUUID()).isPresent(), "the guest was never launched"))
                .thenWaitUntil(() -> {
                    rise(guest);
                    helper.assertTrue(guest.position().distanceTo(Vec3.atLowerCornerOf(anchor)) < 24.0, "the guest did not reach the cloud: " + guest.position());
                })
                .thenExecute(() -> {
                    guest.setPos(anchor.getX() + 3.5, anchor.getY(), anchor.getZ() + 3.5);
                    guest.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(guest.getUUID()).isEmpty(), "the trip did not end on the cloud"))
                .thenExecute(() -> CloudAccess.set(level.getServer(), id, new Guest(guest.getUUID(), "guest", Access.NONE)))
                .thenWaitUntil(() -> helper.assertTrue(guest.position().distanceTo(start) < 0.01, "the removed guest was not taken home: " + guest.position()))
                .thenExecute(() -> {
                    helper.assertTrue(Visits.of(guest).isEmpty(), "the visit did not end");
                    clean(level, anchor, id);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.visit_refused", timeoutTicks = 1000, skyAccess = true)
    public static void invitesNeedWindABottleAndAnAnswer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer host = survivor(helper, 3.5);
        ServerPlayer guest = survivor(helper, 5.5);
        UUID id = host.getUUID();
        BlockPos anchor = cloud(helper, level, id, 0).anchor();
        host.setPos(host.getX() + 60.0, host.getY(), host.getZ());
        guest.setPos(guest.getX() + 60.0, guest.getY(), guest.getZ());
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SliItems.WIND_IN_A_BOTTLE.get()));
        helper.startSequence()
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertFalse(give(host, guest), "invited without wind");
                    helper.assertFalse(Invites.accept(guest, id), "accepted without an invite");
                    CondenserGameTests.transformer(level, anchor.east());
                })
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, linked(host), "the cloud was never linked"))
                .thenExecute(() -> {
                    helper.assertTrue(give(host, guest), "refused with wind");
                    helper.assertFalse(give(host, guest), "invited twice at once");
                    ItemStack bottle = host.getItemInHand(InteractionHand.MAIN_HAND);
                    host.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    helper.assertFalse(Invites.accept(guest, id), "accepted after the bottle was gone");
                    host.setItemInHand(InteractionHand.MAIN_HAND, bottle);
                    helper.assertTrue(Invites.accept(guest, id), "refused with the bottle back");
                    level.removeBlock(anchor, false);
                })
                .thenWaitUntil(() -> helper.assertFalse(Invites.pending(id, guest.getUUID()), "the invite outlived the block"))
                .thenExecute(() -> {
                    helper.assertTrue(CloudCreation.phase(guest.getUUID()).isEmpty(), "launched without Channeled Winds");
                    helper.assertValueEqual(bottles(host), 1, "bottles after a refused trip");
                    helper.assertValueEqual(access(host, guest), Access.NONE, "permission after a refused trip");
                    CloudsGameTests.machines(level, anchor, 1);
                })
                .thenWaitUntil(() -> CloudsGameTests.patient(helper, linked(host), "the cloud was not linked again"))
                .thenExecute(() -> helper.assertTrue(give(host, guest), "refused the second invite"))
                .thenIdle(Invites.VALID_TICKS + 2)
                .thenExecute(() -> {
                    helper.assertFalse(Invites.pending(id, guest.getUUID()), "the invite did not run out");
                    helper.assertFalse(Invites.accept(guest, id), "accepted after the invite ran out");
                    helper.assertValueEqual(bottles(host), 1, "bottles after an ignored invite");
                    clean(level, anchor, id);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void visitsAndLinksAreSaved(GameTestHelper helper) {
        UUID owner = UUID.randomUUID();
        CloudLinks.Link link = new CloudLinks.Link(CloudsDimension.LEVEL, new BlockPos(3, 200, -4), new BlockPos(1, 200, -3));
        CloudLinks links = new CloudLinks();
        links.record(owner, link);
        helper.assertTrue(links.isDirty(), "the link would not be saved");
        CloudLinks again = CloudLinks.CODEC.parse(JsonOps.INSTANCE, CloudLinks.CODEC.encodeStart(JsonOps.INSTANCE, links).getOrThrow()).getOrThrow();
        helper.assertValueEqual(again.find(owner), Optional.of(link), "link after saving and loading");
        Visit visit = new Visit(owner, new ReturnPoint(helper.getLevel().dimension(), new Vec3(1.5, 64.0, -2.5), 90.0F, 10.0F));
        Visit loaded = Visit.CODEC.codec().parse(JsonOps.INSTANCE, Visit.CODEC.codec().encodeStart(JsonOps.INSTANCE, visit).getOrThrow()).getOrThrow();
        helper.assertValueEqual(loaded, visit, "visit after saving and loading");
        helper.succeed();
    }
}
