package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.platform.CloudCellPart;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.platform.CloudSupport;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SkyLinealIndustry.MOD_ID)
public final class SliGameTests {
    private static final UUID OWNER_A = UUID.fromString("5f1c3a2e-8b7d-4e21-9c4f-0a1b2c3d4e5f");
    private static final UUID OWNER_B = UUID.fromString("a9e8d7c6-b5a4-4321-8fed-cba987654321");
    private static final Vec3 PLATFORM_ORIGIN = new Vec3(2.0, 1.5, 2.0);
    private static final Vec3 ABOVE_CENTER_CELL = new Vec3(3.0, 3.5, 3.0);
    private static final Vec3 BELOW_CENTER_CELL = new Vec3(3.0, 0.0, 3.0);

    private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, SkyLinealIndustry.MOD_ID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOD_LOADS =
            TEST_FUNCTIONS.register("mod_loads", () -> SliGameTests::modLoads);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LAYOUT_DETERMINISTIC =
            TEST_FUNCTIONS.register("cloud_layout_deterministic", () -> SliGameTests::layoutDeterministic);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_HOLDS_ITEM =
            TEST_FUNCTIONS.register("cloud_platform_holds_item", () -> SliGameTests::platformHoldsItem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_HOLDS_MOB =
            TEST_FUNCTIONS.register("cloud_platform_holds_mob", () -> SliGameTests::platformHoldsMob);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_IGNORES_PROJECTILES =
            TEST_FUNCTIONS.register("cloud_platform_ignores_projectiles", () -> SliGameTests::platformIgnoresProjectiles);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_DISSOLVES =
            TEST_FUNCTIONS.register("cloud_platform_dissolves", () -> SliGameTests::platformDissolves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_ONE_WAY_ITEM =
            TEST_FUNCTIONS.register("cloud_platform_one_way_item", () -> SliGameTests::platformOneWayItem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATFORM_ONE_WAY_MOB =
            TEST_FUNCTIONS.register("cloud_platform_one_way_mob", () -> SliGameTests::platformOneWayMob);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILDING_TOP =
            TEST_FUNCTIONS.register("cloud_building_top", () -> SliGameTests::buildingTop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILDING_SIDE =
            TEST_FUNCTIONS.register("cloud_building_side", () -> SliGameTests::buildingSide);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUPPORT_MARKS_PLAYER =
            TEST_FUNCTIONS.register("cloud_support_marks_player", () -> SliGameTests::supportMarksPlayer);

    public SliGameTests(IEventBus modBus) {
        TEST_FUNCTIONS.register(modBus);
    }

    private static void modLoads(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded(SkyLinealIndustry.MOD_ID), "sli is not loaded");
        helper.succeed();
    }

    private static void layoutDeterministic(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed();
        CloudLayout first = CloudLayout.generate(seed, OWNER_A);
        CloudLayout second = CloudLayout.generate(seed, OWNER_A);
        CloudLayout other = CloudLayout.generate(seed, OWNER_B);
        CloudLayout otherWorld = CloudLayout.generate(seed + 1, OWNER_A);
        helper.assertTrue(first.equals(second), "same seed and owner produced different layouts");
        helper.assertFalse(first.equals(other), "different owners produced the same layout");
        helper.assertFalse(first.equals(otherWorld), "different world seeds produced the same layout");
        helper.assertTrue(first.cells().contains(new CloudLayout.Cell(0, 0)), "core cell (0, 0) is missing");
        helper.assertTrue(first.cells().size() <= CloudLayout.MAX_CELLS, "layout exceeds MAX_CELLS");
        helper.succeed();
    }

    private static void platformHoldsItem(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ItemEntity item = helper.spawnItem(Items.DIAMOND, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> assertResting(helper, item, platform));
    }

    private static void platformHoldsMob(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> assertResting(helper, pig, platform));
    }

    private static void platformIgnoresProjectiles(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Arrow arrow = helper.spawn(EntityTypes.ARROW, ABOVE_CENTER_CELL);
        arrow.setDeltaMovement(0.0, -1.0, 0.0);
        helper.succeedWhen(() -> helper.assertTrue(
                arrow.getY() < platform.getY() - 1.0,
                "arrow at y=" + arrow.getY() + " did not pass through the platform at y=" + platform.getY()));
    }

    private static void platformDissolves(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        platform.discard();
        ItemEntity item = helper.spawnItem(Items.DIAMOND, ABOVE_CENTER_CELL);
        helper.succeedWhen(() -> helper.assertTrue(
                item.getY() < platform.surfaceY() - 1.0,
                "item at y=" + item.getY() + " is still held by a dissolved platform"));
    }

    private static void platformOneWayItem(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ItemEntity item = helper.spawnItem(Items.DIAMOND, BELOW_CENTER_CELL);
        item.setDeltaMovement(0.0, 0.5, 0.0);
        helper.succeedWhen(() -> assertResting(helper, item, platform));
    }

    private static void platformOneWayMob(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, BELOW_CENTER_CELL);
        pig.setDeltaMovement(0.0, 0.75, 0.0);
        helper.succeedWhen(() -> assertResting(helper, pig, platform));
    }

    private static void buildingTop(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        CloudCellPart part = part(helper, platform, new CloudLayout.Cell(0, 0));
        ServerPlayer player = builder(helper);
        InteractionResult result = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(0.3, CloudLayout.THICKNESS, 0.3));
        BlockPos expected = BlockPos.containing(part.getX() + 0.3, platform.surfaceY(), part.getZ() + 0.3);
        helper.assertTrue(result.consumesAction(), "placing on the cloud top was not handled: " + result);
        helper.assertTrue(helper.getLevel().getBlockState(expected).is(Blocks.STONE), "no stone on top of the cloud at " + expected);
        helper.succeed();
    }

    private static void buildingSide(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        CloudCellPart part = part(helper, platform, new CloudLayout.Cell(0, 0));
        ServerPlayer player = builder(helper);
        InteractionResult result = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(1.0, 0.1, 0.4));
        BlockPos expected = BlockPos.containing(part.getBoundingBox().maxX + 0.5, platform.surfaceY() - 0.5, part.getZ() + 0.4);
        helper.assertTrue(result.consumesAction(), "placing on the cloud side was not handled: " + result);
        helper.assertTrue(helper.getLevel().getBlockState(expected).is(Blocks.STONE), "no stone beside the cloud at " + expected);
        InteractionResult below = part.interact(player, InteractionHand.MAIN_HAND, new Vec3(0.2, 0.0, 0.2));
        helper.assertFalse(below.consumesAction(), "placing on the cloud underside should be ignored");
        helper.succeed();
    }

    private static void supportMarksPlayer(GameTestHelper helper) {
        CloudPlatformEntity platform = spawnPlatform(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 standing = helper.absoluteVec(new Vec3(3.0, 0.0, 3.0));
        player.setPos(standing.x, platform.surfaceY(), standing.z);
        player.verticalCollisionBelow = false;
        CloudSupport.markSupported(player);
        helper.assertTrue(player.verticalCollisionBelow, "a player standing on a cloud is still treated as floating");
        player.setPos(standing.x, platform.surfaceY() + 1.0, standing.z);
        player.verticalCollisionBelow = false;
        CloudSupport.markSupported(player);
        helper.assertFalse(player.verticalCollisionBelow, "a player above the cloud was marked as standing on it");
        helper.succeed();
    }

    private static CloudCellPart part(GameTestHelper helper, CloudPlatformEntity platform, CloudLayout.Cell cell) {
        int index = platform.layout().cells().indexOf(cell);
        helper.assertTrue(index >= 0, "layout has no cell " + cell);
        return (CloudCellPart) platform.getParts()[index];
    }

    private static ServerPlayer builder(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 4));
        return player;
    }

    private static CloudPlatformEntity spawnPlatform(GameTestHelper helper) {
        Vec3 origin = helper.absoluteVec(PLATFORM_ORIGIN);
        CloudLayout layout = CloudLayout.generate(helper.getLevel().getSeed(), OWNER_A);
        return CloudPlatforms.spawn(helper.getLevel(), OWNER_A, layout, origin.x, origin.y, origin.z);
    }

    private static void assertResting(GameTestHelper helper, Entity entity, CloudPlatformEntity platform) {
        helper.assertTrue(entity.onGround(), entity.getType().getDescriptionId() + " has not landed");
        helper.assertTrue(
                Math.abs(entity.getY() - platform.surfaceY()) < 0.01,
                entity.getType().getDescriptionId() + " rests at y=" + entity.getY() + ", platform surface is y=" + platform.surfaceY());
    }
}
