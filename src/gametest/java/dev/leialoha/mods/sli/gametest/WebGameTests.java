package dev.leialoha.mods.sli.gametest;

import static dev.leialoha.mods.sli.gametest.CloudsGameTests.patient;
import static dev.leialoha.mods.sli.gametest.VisitGameTests.clean;
import static dev.leialoha.mods.sli.gametest.VisitGameTests.cloud;
import static dev.leialoha.mods.sli.gametest.VisitGameTests.find;
import static dev.leialoha.mods.sli.gametest.VisitGameTests.linked;
import static dev.leialoha.mods.sli.gametest.VisitGameTests.rise;
import static dev.leialoha.mods.sli.gametest.VisitGameTests.survivor;

import com.mojang.serialization.JsonOps;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.leialoha.mods.sli.visit.Visits;
import dev.leialoha.mods.sli.web.CloudModel;
import dev.leialoha.mods.sli.web.Strand;
import dev.leialoha.mods.sli.web.Web;
import dev.leialoha.mods.sli.web.WebAim;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class WebGameTests {
    private WebGameTests() {
    }

    private static void stand(ServerPlayer player, BlockPos anchor) {
        player.setPos(anchor.getX() + 3.5, anchor.getY(), anchor.getZ() + 3.5);
        player.setOnGround(true);
    }

    private static void face(ServerPlayer player, int strand) {
        Vec3 look = WebAim.place(Web.strands(player)).get(strand);
        player.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
        player.setXRot((float) -Math.toDegrees(Math.asin(look.y)));
    }

    private static boolean use(ServerPlayer player) {
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        return held.use(player.level(), player, InteractionHand.MAIN_HAND).consumesAction();
    }

    private static int bottles(ServerPlayer player) {
        return player.getInventory().countItem(SliItems.CLOUD_IN_A_BOTTLE.get());
    }

    private static void allow(ServerPlayer host, ServerPlayer guest, Access access) {
        CloudAccess.set(host.level().getServer(), host.getUUID(), new Guest(guest.getUUID(), "guest", access));
    }

    private static Strand only(GameTestHelper helper, ServerPlayer player, UUID owner, Strand.Kind kind) {
        List<Strand> strands = Web.strands(player);
        helper.assertTrue(strands.size() == 1 && strands.getFirst().owner().equals(owner) && strands.getFirst().kind() == kind,
                "expected one " + kind + " strand but found " + strands);
        return strands.getFirst();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.web_trip", timeoutTicks = 2000, skyAccess = true)
    public static void theWebLeadsToAFriendAndBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = CloudsDimension.get(level.getServer());
        ServerPlayer host = survivor(helper, 3.5);
        ServerPlayer guest = survivor(helper, 5.5);
        UUID hostId = host.getUUID();
        UUID id = guest.getUUID();
        BlockPos far = cloud(helper, clouds, hostId, 1).anchor();
        BlockPos own = cloud(helper, level, id, 1).anchor();
        allow(host, guest, Access.VISIT);
        stand(guest, own);
        guest.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get(), 3));
        helper.startSequence()
                .thenWaitUntil(() -> patient(helper, linked(host) && linked(guest), "the clouds were never linked"))
                .thenWaitUntil(() -> patient(helper, find(clouds, hostId).isEmpty(), "the far cloud stayed loaded"))
                .thenWaitUntil(() -> {
                    Strand strand = only(helper, guest, hostId, Strand.Kind.CLOUD);
                    helper.assertTrue(strand.revision() > 0, "the unloaded cloud has no copy");
                })
                .thenExecute(() -> {
                    helper.assertTrue(Web.strands(host).isEmpty(), "a player beside a cloud sees the web");
                    guest.setXRot(80.0F);
                    helper.assertFalse(use(guest), "travelled without aiming");
                    face(guest, 0);
                    helper.assertTrue(use(guest), "the bottle was refused");
                    helper.assertFalse(use(guest), "travelled twice at once");
                    helper.assertValueEqual(bottles(guest), 3, "bottles before the far cloud answered");
                })
                .thenWaitUntil(() -> patient(helper, CloudCreation.phase(id).isPresent(), "the guest was never launched"))
                .thenExecute(() -> helper.assertValueEqual(bottles(guest), 2, "bottles after leaving"))
                .thenWaitUntil(() -> {
                    rise(guest);
                    helper.assertTrue(guest.level() == clouds, "the guest did not reach the far cloud");
                })
                .thenWaitUntil(() -> patient(helper, find(clouds, hostId).isPresent(), "the far cloud did not load"))
                .thenExecute(() -> stand(guest, far))
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(id).isEmpty(), "the trip did not end on the cloud"))
                .thenWaitUntil(() -> only(helper, guest, id, Strand.Kind.HOME))
                .thenExecute(() -> {
                    helper.assertTrue(Visits.visiting(guest, hostId), "the trip did not count as a visit");
                    face(guest, 0);
                    helper.assertTrue(use(guest), "the way home was refused");
                })
                .thenWaitUntil(() -> patient(helper, CloudCreation.phase(id).isPresent(), "the guest was not launched home"))
                .thenWaitUntil(() -> {
                    rise(guest);
                    helper.assertTrue(guest.level() == level, "the guest did not get home");
                })
                .thenWaitUntil(() -> patient(helper, find(level, id).isPresent(), "the own cloud did not load"))
                .thenExecute(() -> stand(guest, own))
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(id).isEmpty(), "the way home did not end"))
                .thenExecute(() -> {
                    helper.assertTrue(Visits.of(guest).isEmpty(), "the visit went on at home");
                    helper.assertValueEqual(bottles(guest), 1, "bottles after both trips");
                    helper.assertValueEqual(guest.getInventory().countItem(Items.GLASS_BOTTLE), 2, "glass bottles after both trips");
                    clean(level, own, id);
                    clean(clouds, far, hostId);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.web_refused", timeoutTicks = 1200, skyAccess = true)
    public static void theWebNeedsWindPermissionAndBothBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = CloudsDimension.get(level.getServer());
        ServerPlayer host = survivor(helper, 3.5);
        ServerPlayer guest = survivor(helper, 5.5);
        UUID hostId = host.getUUID();
        UUID id = guest.getUUID();
        BlockPos far = cloud(helper, clouds, hostId, 1).anchor();
        BlockPos own = cloud(helper, level, id, 1).anchor();
        stand(guest, own);
        guest.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get()));
        ItemStack boots = new ItemStack(SliItems.CLOUD_BOOTS.get());
        guest.setItemSlot(EquipmentSlot.FEET, boots);
        List<BlockPos> drains = IntStream.range(0, 4).mapToObj(i -> own.offset(0, 0, 1 + i)).toList();
        helper.startSequence()
                .thenWaitUntil(() -> patient(helper, linked(host) && linked(guest), "the clouds were never linked"))
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertTrue(Web.strands(guest).isEmpty(), "a cloud without permission shows");
                    allow(host, guest, Access.VISIT);
                })
                .thenWaitUntil(() -> only(helper, guest, hostId, Strand.Kind.CLOUD))
                .thenExecute(() -> drains.forEach(pos -> level.setBlockAndUpdate(pos, SliBlocks.CHANNELED_WINDS.get().defaultBlockState())))
                .thenIdle(25)
                .thenExecute(() -> {
                    only(helper, guest, hostId, Strand.Kind.CLOUD);
                    face(guest, 0);
                    helper.assertFalse(use(guest), "travelled with 3 spare wind");
                    level.removeBlock(drains.getFirst(), false);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(use(guest), "refused with 4 spare wind");
                    allow(host, guest, Access.NONE);
                })
                .thenWaitUntil(() -> helper.assertFalse(Web.travelling(id), "the trip outlived the permission"))
                .thenExecute(() -> {
                    helper.assertTrue(CloudCreation.phase(id).isEmpty(), "launched without permission");
                    helper.assertValueEqual(bottles(guest), 1, "bottles after a refused trip");
                    allow(host, guest, Access.BUILD);
                })
                .thenWaitUntil(() -> only(helper, guest, hostId, Strand.Kind.CLOUD))
                .thenExecute(() -> CloudBoots.chargeStart(guest))
                .thenIdle(CloudBoots.CHARGE_TICKS)
                .thenExecute(() -> {
                    guest.setXRot(80.0F);
                    helper.assertFalse(CloudBoots.chargeRelease(guest), "the boots launched without aiming");
                    CloudBoots.chargeStart(guest);
                })
                .thenIdle(CloudBoots.CHARGE_TICKS)
                .thenExecute(() -> {
                    face(guest, 0);
                    helper.assertTrue(CloudBoots.chargeRelease(guest), "the boots were refused");
                })
                .thenWaitUntil(() -> patient(helper, CloudCreation.phase(id).isPresent(), "the boots never launched"))
                .thenExecute(() -> {
                    helper.assertValueEqual(boots.getDamageValue(), CloudBoots.JUMP_COST, "boots damage");
                    helper.assertValueEqual(bottles(guest), 1, "bottles after a boots trip");
                })
                .thenWaitUntil(() -> {
                    rise(guest);
                    helper.assertTrue(guest.level() == clouds, "the boots did not reach the far cloud");
                })
                .thenExecute(() -> {
                    Visits.end(guest);
                    Vec3 back = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
                    guest.teleportTo(level, back.x, back.y, back.z, java.util.Set.of(), 0.0F, 0.0F, true);
                    stand(guest, own);
                })
                .thenWaitUntil(() -> only(helper, guest, hostId, Strand.Kind.CLOUD))
                .thenExecute(() -> {
                    clouds.getChunkAt(far);
                    clouds.removeBlock(far, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(Web.strands(guest).isEmpty(), "the link outlived the far block"))
                .thenExecute(() -> {
                    clean(level, own, id);
                    clean(clouds, far, hostId);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.web_spot", timeoutTicks = 800, skyAccess = true)
    public static void withoutACloudTheWayBackLeadsToTheSpot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer host = survivor(helper, 3.5);
        ServerPlayer guest = survivor(helper, 5.5);
        UUID hostId = host.getUUID();
        UUID id = guest.getUUID();
        BlockPos anchor = cloud(helper, level, hostId, 1).anchor();
        Vec3 start = guest.position();
        allow(host, guest, Access.VISIT);
        Visits.begin(guest, hostId);
        stand(guest, anchor);
        guest.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get()));
        helper.startSequence()
                .thenWaitUntil(() -> patient(helper, linked(host), "the cloud was never linked"))
                .thenWaitUntil(() -> only(helper, guest, id, Strand.Kind.SPOT))
                .thenExecute(() -> {
                    face(guest, 0);
                    helper.assertTrue(use(guest), "the way back was refused");
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.phase(id).isPresent(), "the guest was never launched"))
                .thenWaitUntil(() -> {
                    rise(guest);
                    helper.assertTrue(guest.position().distanceTo(start) < 0.01, "the guest is not back: " + guest.position());
                })
                .thenExecute(() -> {
                    helper.assertTrue(Visits.of(guest).isEmpty(), "the visit did not end");
                    helper.assertValueEqual(bottles(guest), 0, "bottles after the way back");
                    clean(level, anchor, hostId);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.web_copy")
    public static void copiesHoldTheCloudAndItsBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        var platform = cloud(helper, level, owner, 0);
        BlockPos anchor = platform.anchor();
        BlockPos.betweenClosed(anchor, anchor.offset(2, 2, 2)).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        level.setBlockAndUpdate(anchor.offset(1, 3, 1), Blocks.OAK_LOG.defaultBlockState());
        CloudModel model = CloudModel.capture(level, platform);
        helper.assertValueEqual(model.puffs().size(), platform.layout().cells().size(), "cells in the copy");
        helper.assertValueEqual(model.count(), 26, "blocks in the copy, without the two hidden ones");
        int log = IntStream.range(0, model.count()).filter(i -> model.state(i).is(Blocks.OAK_LOG)).findFirst().orElseThrow();
        helper.assertValueEqual(model.offset(log), new BlockPos(1, 3, 1), "place of the log");
        helper.assertTrue(model.hidden(log, Direction.DOWN) && !model.hidden(log, Direction.UP), "sides of the log");
        CloudModel saved = CloudModel.CODEC.parse(JsonOps.INSTANCE, CloudModel.CODEC.encodeStart(JsonOps.INSTANCE, model).getOrThrow()).getOrThrow();
        helper.assertValueEqual(saved, model, "copy after saving and loading");
        ByteBuf buffer = Unpooled.buffer();
        CloudModel.STREAM_CODEC.encode(buffer, model);
        helper.assertValueEqual(CloudModel.STREAM_CODEC.decode(buffer), model, "copy after sending");
        clean(level, anchor, owner);
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void strandsPointTheRightWayAndStayApart(GameTestHelper helper) {
        helper.assertValueEqual(Math.round(WebAim.yaw(0, 5)), 0, "yaw to the south");
        helper.assertValueEqual(Math.round(WebAim.yaw(-5, 0)), 90, "yaw to the west");
        List<Strand> strands = new ArrayList<>();
        for (int i = 0; i < Web.MAX_STRANDS; i++) {
            strands.add(new Strand(UUID.randomUUID(), "friend", Strand.Kind.CLOUD, 30.0F, 0));
        }
        List<Vec3> places = WebAim.place(strands);
        for (int i = 0; i < places.size(); i++) {
            helper.assertValueEqual(WebAim.aimed(strands, places.get(i)), Optional.of(strands.get(i)), "strand aimed at");
        }
        helper.succeed();
    }
}
