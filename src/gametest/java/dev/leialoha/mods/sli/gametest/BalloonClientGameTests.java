package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.balloon.Balloons;
import dev.leialoha.mods.sli.hook.Harness;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.silentsean.mod.testkit.ClientGameTests;
import dev.silentsean.mod.testkit.ClientSteps;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.TestCleanup;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

@ClientGameTests(SkyLinealIndustry.MOD_ID)
public final class BalloonClientGameTests {
    private static final DyeColor[] COLORS = {DyeColor.RED, DyeColor.YELLOW, DyeColor.LIGHT_BLUE, DyeColor.LIME, DyeColor.WHITE};
    private static final int ROPES = 2;

    private BalloonClientGameTests() {
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.balloon_click", timeoutTicks = 400)
    public static void clickPops(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        GameType mode = player.gameMode.getGameModeForPlayer();
        TestCleanup.after(helper, () -> {
            player.setData(SliData.BALLOONS, List.of());
            player.setGameMode(mode);
        });
        var sequence = helper.startSequence();
        sequence.thenExecute(() -> {
            player.setGameMode(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            ClientSteps.lookAt(helper, new BlockPos(8, 1, 8), Direction.UP, 2.5);
            Balloons.tie(player, DyeColor.RED);
        });
        sequence.thenIdle(50);
        ClientSteps.onClient(sequence, minecraft -> minecraft.player.setXRot(60.0F));
        sequence.thenIdle(2);
        ClientSteps.onClient(sequence, minecraft -> KeyMapping.click(minecraft.options.keyAttack.getKey()));
        sequence.thenIdle(15);
        sequence.thenExecute(() -> helper.assertValueEqual(Balloons.count(player), 1, "balloons after clicking away from it"));
        ClientSteps.onClient(sequence, minecraft -> minecraft.player.setXRot(-90.0F));
        sequence.thenIdle(5);
        ClientSteps.onClient(sequence, minecraft -> KeyMapping.click(minecraft.options.keyAttack.getKey()));
        sequence.thenWaitUntil(() -> helper.assertValueEqual(Balloons.count(player), 0, "balloons after clicking it"));
        sequence.thenSucceed();
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.balloon_patterns", timeoutTicks = 400)
    public static void patterns(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        List<ItemStack> hotbar = new ArrayList<>();
        for (int slot = 0; slot < 9; slot++) {
            hotbar.add(player.getInventory().getItem(slot).copy());
        }
        TestCleanup.after(helper, () -> {
            for (int slot = 0; slot < 9; slot++) {
                player.getInventory().setItem(slot, hotbar.get(slot));
            }
        });
        var sequence = helper.startSequence();
        sequence.thenExecute(() -> {
            for (int slot = 0; slot < 9; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Balloons.item(DyeColor.byId(slot))));
            }
            for (int i = 0; i < 8; i++) {
                ServerPlayer holder = helper.makeMockServerPlayerInLevel();
                Vec3 at = helper.absoluteVec(new Vec3(3.5 + i % 4 * 3.0, i < 4 ? 2.0 : 4.0, 12.5));
                holder.setPos(at.x, at.y, at.z);
                holder.setNoGravity(true);
                holder.setInvisible(true);
                Balloons.tie(holder, DyeColor.byId(i * 2));
                Balloons.tie(holder, DyeColor.byId(i * 2 + 1));
            }
            Vec3 feet = helper.absoluteVec(new Vec3(8.0, 4.0, 6.5));
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(helper.getLevel(), feet.x, feet.y, feet.z, java.util.Set.of(), 0.0F, 0.0F, true);
        });
        sequence.thenIdle(60);
        ClientSteps.screenshot(sequence, "balloon-patterns", true);
        sequence.thenSucceed();
    }

    @GameTestCase(template = "testkit/floor_16x16x16", batch = "sli.client.balloons", timeoutTicks = 600)
    public static void balloonFlight(GameTestHelper helper) {
        ServerPlayer player = ClientSteps.player(helper);
        GameType mode = player.gameMode.getGameModeForPlayer();
        ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST).copy();
        TestCleanup.after(helper, () -> {
            SkyHooks.unclip(player);
            player.setData(SliData.BALLOONS, java.util.List.of());
            player.setItemSlot(EquipmentSlot.CHEST, worn);
            player.setGameMode(mode);
        });
        TestCleanup.afterOnClient(helper, () -> ClientSteps.minecraft().options.setCameraType(CameraType.FIRST_PERSON));
        BlockPos support = new BlockPos(8, 9, 8);
        BlockPos hook = helper.absolutePos(support);
        helper.getLevel().setBlockAndUpdate(hook, SliBlocks.IRON_SKY_HOOK.get().defaultBlockState());
        double rope = Harness.length(ROPES);
        var sequence = helper.startSequence();
        ClientSteps.holdItem(sequence, helper, 0, new ItemStack(Balloons.item(DyeColor.RED)));
        sequence.thenExecute(() -> {
            player.setGameMode(GameType.SURVIVAL);
            ClientSteps.lookAt(helper, new BlockPos(8, 1, 8), Direction.UP, 2.5);
            Vec3 feet = helper.absoluteVec(new Vec3(8.5, 5.5, 8.5));
            player.teleportTo(feet.x, feet.y, feet.z);
            ItemStack harness = new ItemStack(SliItems.HARNESS.get());
            harness.set(SliData.ROPES.get(), ROPES);
            player.setItemSlot(EquipmentSlot.CHEST, harness);
            SkyHooks.use(player, hook);
            helper.assertTrue(SkyHooks.clipped(player), "did not clip on");
            for (DyeColor color : COLORS) {
                Balloons.tie(player, color);
            }
        });
        sequence.thenWaitUntil(() -> ClientSteps.checkOnClient(minecraft -> {
            helper.assertTrue(minecraft.player.mayFly(), "the client can't fly with 5 balloons");
            helper.assertTrue(minecraft.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) < 0.04, "the client's gravity is not lowered");
        }));
        ClientSteps.onClient(sequence, minecraft -> {
            minecraft.player.getAbilities().flying = true;
            minecraft.player.onUpdateAbilities();
        });
        for (int i = 0; i < 20; i++) {
            ClientSteps.onClient(sequence, minecraft -> minecraft.player.setDeltaMovement(0.8, 0.1, 0.0));
            sequence.thenIdle(1);
            ClientSteps.onClient(sequence, minecraft -> {
                double distance = SkyHooks.harnessPoint(minecraft.player).distanceTo(SkyHooks.anchor(hook));
                helper.assertTrue(distance <= rope + 0.01, "the client flew " + distance + " blocks on a rope of " + rope);
            });
        }
        sequence.thenExecute(() -> {
            helper.assertTrue(SkyHooks.clipped(player) && player.getAbilities().flying, "flying to the end of the rope let go");
            helper.assertTrue(SkyHooks.harnessPoint(player).distanceTo(SkyHooks.anchor(hook)) > rope - 1.0, "the player did not reach the end of the rope");
        });
        ClientSteps.onClient(sequence, minecraft -> {
            minecraft.player.setDeltaMovement(Vec3.ZERO);
            minecraft.player.setYRot(20.0F);
            minecraft.player.setXRot(-5.0F);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        sequence.thenIdle(50);
        ClientSteps.screenshot(sequence, "balloons-flying", false);
        ClientSteps.onClient(sequence, minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        ClientSteps.onClient(sequence, minecraft -> minecraft.player.setXRot(-70.0F));
        sequence.thenIdle(10);
        ClientSteps.screenshot(sequence, "balloons-above", true);
        ClientSteps.onClient(sequence, minecraft -> minecraft.player.setXRot(0.0F));
        sequence.thenIdle(10);
        ClientSteps.screenshot(sequence, "balloons-ahead", true);
        sequence.thenExecute(() -> helper.assertValueEqual(Balloons.count(player), 5, "balloons while flying"))
                .thenSucceed();
    }
}
