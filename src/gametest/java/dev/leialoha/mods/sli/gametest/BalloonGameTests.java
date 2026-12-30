package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.balloon.BalloonEntity;
import dev.leialoha.mods.sli.balloon.Balloons;
import dev.leialoha.mods.sli.flight.SkyFlight;
import dev.leialoha.mods.sli.hook.Harness;
import dev.leialoha.mods.sli.hook.HookPhysics;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.hook.ZiplineRide;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class BalloonGameTests {
    private static final double GRAVITY = 0.08;
    private static final double EPSILON = 1.0E-3;
    private static final double[] LIFTED = {0.0, 0.0, 0.15, 0.35, 0.6, 0.6};

    private BalloonGameTests() {
    }

    private static ServerPlayer player(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
        player.setPos(at.x, at.y, at.z);
        return player;
    }

    private static void wearHarness(ServerPlayer player) {
        ItemStack harness = new ItemStack(SliItems.HARNESS.get());
        harness.set(SliData.ROPES.get(), Harness.MAX_ROPES);
        player.setItemSlot(EquipmentSlot.CHEST, harness);
    }

    private static BlockPos hook(GameTestHelper helper, Block block, int x, int y, int z) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
        helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
        return pos;
    }

    private static void tie(ServerPlayer player, int count) {
        for (int i = 0; i < count; i++) {
            Balloons.tie(player, DyeColor.byId(i));
        }
    }

    private static boolean flight(ServerPlayer player) {
        return SkyFlight.has(player, Balloons.LIFT);
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.balloon_tie")
    public static void tying(GameTestHelper helper) {
        ServerPlayer player = player(helper, 4.5, 2.0, 4.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Balloons.item(DyeColor.RED), 6));
        for (int i = 1; i <= Balloons.MAX; i++) {
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            helper.assertValueEqual(Balloons.count(player), i, "balloons held");
            helper.assertValueEqual(Balloons.entities(player).size(), i, "balloon entities");
        }
        player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(Balloons.count(player), Balloons.MAX, "balloons after a sixth");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "balloon items left");
        BalloonEntity balloon = Balloons.entities(player).getFirst();
        helper.assertTrue(balloon.color() == DyeColor.RED && balloon.owner() == player, "the balloon has the wrong colour or owner");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_9x12x9", batch = "sli.balloon_gravity")
    public static void gravity(GameTestHelper helper) {
        BlockPos pos = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 4, 10, 4);
        ServerPlayer player = player(helper, 4.5, 3.0, 4.5);
        wearHarness(player);
        SkyHooks.use(player, pos);
        double base = player.getAttributeValue(Attributes.GRAVITY);
        for (int count = 1; count <= Balloons.MAX; count++) {
            Balloons.tie(player, DyeColor.WHITE);
            double expected = base * (1.0 - LIFTED[count]);
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.GRAVITY) - expected) < 1.0E-9,
                    "gravity with " + count + " balloons is " + player.getAttributeValue(Attributes.GRAVITY) + ", not " + expected);
            helper.assertTrue(flight(player) == (count == Balloons.MAX), "flight is wrong with " + count + " balloons");
        }
        helper.succeed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.balloon_pop", timeoutTicks = 200)
    public static void popping(GameTestHelper helper) {
        ServerPlayer player = player(helper, 4.5, 2.0, 4.5);
        tie(player, Balloons.MAX);
        helper.assertFalse(flight(player), "creative flight without a hook");
        helper.startSequence()
                .thenIdle(15)
                .thenExecute(() -> helper.assertValueEqual(Balloons.count(player), 5, "balloons before a second passed"))
                .thenIdle(10)
                .thenExecute(() -> helper.assertValueEqual(Balloons.count(player), 4, "balloons after one second"))
                .thenIdle(20)
                .thenExecute(() -> helper.assertValueEqual(Balloons.count(player), 3, "balloons after two seconds"))
                .thenIdle(20)
                .thenExecute(() -> helper.assertValueEqual(Balloons.count(player), 2, "balloons after three seconds"))
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertValueEqual(Balloons.held(player), List.of(DyeColor.byId(0), DyeColor.byId(1)), "balloons kept");
                    helper.assertValueEqual(Balloons.entities(player).size(), 2, "balloon entities kept");
                    Balloons.tie(player, DyeColor.RED);
                })
                .thenIdle(25)
                .thenExecute(() -> helper.assertValueEqual(Balloons.count(player), 2, "balloons after tying a third unhooked"))
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_16x16x16", batch = "sli.balloon_hooked", timeoutTicks = 200)
    public static void hookedKeepsBalloons(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos first = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 5, 13, 8);
        BlockPos second = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 11, 13, 8);
        ServerPlayer player = player(helper, 8.5, 6.0, 8.5);
        wearHarness(player);
        SkyHooks.use(player, first);
        tie(player, Balloons.MAX);
        helper.startSequence()
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertValueEqual(Balloons.count(player), 5, "balloons while hooked");
                    helper.assertTrue(flight(player), "no flight with 5 balloons on a hook");
                    SkyHooks.use(player, second);
                    helper.assertTrue(SkyHooks.clip(player).hook().equals(second), "did not switch hooks");
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(flight(player), "switching hooks ended flight"))
                .thenIdle(48)
                .thenExecute(() -> {
                    helper.assertValueEqual(Balloons.count(player), 5, "balloons after switching hooks");
                    player.getAbilities().flying = true;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertValueEqual(SkyHooks.clip(player).rope(), Harness.length(Harness.MAX_ROPES), "rope while flying");
                    level.setBlockAndUpdate(second, Blocks.AIR.defaultBlockState());
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertFalse(SkyHooks.clipped(player), "still clipped to a broken hook");
                    helper.assertFalse(flight(player) || player.getAbilities().flying, "still flying after unhooking");
                    helper.assertValueEqual(Balloons.count(player), 5, "balloons right after unhooking");
                    player.fallDistance = 30.0;
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(player.fallDistance == 0.0, "fall damage built up with 5 balloons"))
                .thenWaitUntil(() -> helper.assertValueEqual(Balloons.count(player), 2, "balloons popped down to two"))
                .thenExecute(() -> player.fallDistance = 30.0)
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(player.fallDistance > 0.0, "two balloons still stop fall damage"))
                .thenSucceed();
    }

    @GameTestCase(template = "huge_sky", batch = "sli.balloon_flight")
    public static void flightStaysInRope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 25, 20, 30);
        BlockPos b = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 35, 20, 30);
        BlockPos c = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 35, 20, 40);
        helper.assertValueEqual(SkyHooks.link(level, a, b), SkyHooks.Link.LINKED, "first cable");
        helper.assertValueEqual(SkyHooks.link(level, b, c), SkyHooks.Link.LINKED, "second cable");
        double rope = 6.0;
        ServerPlayer player = player(helper, 25.5, 18.0, 30.5);
        for (int i = 0; i < 60; i++) {
            player.setDeltaMovement(0.5, 0.5, 0.0);
            player.move(MoverType.SELF, player.getDeltaMovement());
            HookPhysics.tether(player, SkyHooks.anchor(a), rope);
            double distance = SkyHooks.harnessPoint(player).distanceTo(SkyHooks.anchor(a));
            helper.assertTrue(distance <= rope + EPSILON, "flew " + distance + " blocks from the hook");
        }
        helper.assertTrue(SkyHooks.harnessPoint(player).y > SkyHooks.anchor(a).y, "could not fly above the hook");
        ZiplineRide line = new ZiplineRide(a, b);
        for (int i = 0; i < 80; i++) {
            Vec3 motion = i < 40 ? new Vec3(0.5, -0.2, 0.0) : new Vec3(0.0, 0.0, 0.5);
            player.setDeltaMovement(motion);
            player.move(MoverType.SELF, motion);
            line = HookPhysics.fly(player, level, line, rope);
            double distance = line.point(SkyHooks.harnessPoint(player)).distanceTo(SkyHooks.harnessPoint(player));
            helper.assertTrue(distance <= rope + EPSILON, "flew " + distance + " blocks from the cable");
        }
        helper.assertTrue(line.same(b, c), "flight did not carry on along the second cable");
        helper.assertTrue(SkyHooks.harnessPoint(player).z > SkyHooks.anchor(c).z, "flight did not follow the second cable to its end");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/floor_12x12x12", batch = "sli.balloon_projectile", timeoutTicks = 200)
    public static void projectilesPop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, 6.5, 2.0, 6.5);
        tie(player, 2);
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> shoot(level, new Arrow(level, 0.0, 0.0, 0.0, new ItemStack(Items.ARROW), null), Balloons.entities(player).getFirst()))
                .thenWaitUntil(() -> helper.assertValueEqual(Balloons.held(player), List.of(DyeColor.byId(1)), "balloons after an arrow"))
                .thenIdle(30)
                .thenExecute(() -> shoot(level, new Snowball(level, 0.0, 0.0, 0.0, new ItemStack(Items.SNOWBALL)), Balloons.entities(player).getFirst()))
                .thenWaitUntil(() -> helper.assertValueEqual(Balloons.count(player), 0, "balloons after a snowball"))
                .thenExecute(() -> helper.assertTrue(level.getEntitiesOfClass(BalloonEntity.class, player.getBoundingBox().inflate(6.0)).isEmpty(), "a popped balloon is still there"))
                .thenSucceed();
    }

    private static void shoot(ServerLevel level, Projectile projectile, BalloonEntity balloon) {
        Vec3 at = balloon.getBoundingBox().getCenter().add(0.0, 0.0, -3.0);
        projectile.setPos(at);
        projectile.setNoGravity(true);
        projectile.setDeltaMovement(0.0, 0.0, 1.0);
        level.addFreshEntity(projectile);
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.balloon_punch")
    public static void punchingPops(GameTestHelper helper) {
        ServerPlayer player = player(helper, 4.5, 2.0, 4.5);
        ServerPlayer other = player(helper, 3.5, 2.0, 4.5);
        tie(player, 2);
        BalloonEntity first = Balloons.entities(player).getFirst();
        player.attack(first);
        helper.assertTrue(first.isRemoved(), "the punched balloon is still there");
        helper.assertValueEqual(Balloons.held(player), List.of(DyeColor.byId(1)), "balloons after punching your own");
        other.attack(Balloons.entities(player).getFirst());
        helper.assertValueEqual(Balloons.count(player), 0, "balloons after someone else punched one");
        for (ServerPlayer near : List.of(player, other)) {
            for (int i = 0; i < 2; i++) {
                helper.assertFalse(near.getInventory().contains(new ItemStack(Balloons.item(DyeColor.byId(i)))), "a punched balloon came back as an item");
            }
        }
        helper.succeed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.balloon_untie")
    public static void untying(GameTestHelper helper) {
        ServerPlayer player = player(helper, 4.5, 2.0, 4.5);
        ServerPlayer other = player(helper, 3.5, 2.0, 4.5);
        tie(player, 2);
        BalloonEntity balloon = Balloons.entities(player).getFirst();
        balloon.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertValueEqual(Balloons.count(player), 2, "balloons after using one without sneaking");
        other.setShiftKeyDown(true);
        balloon.interact(other, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertValueEqual(Balloons.count(player), 2, "balloons after someone else untied one");
        player.setShiftKeyDown(true);
        balloon.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertValueEqual(Balloons.held(player), List.of(DyeColor.byId(1)), "balloons after untying the first");
        helper.assertTrue(balloon.isRemoved(), "the untied balloon is still there");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Balloons.item(DyeColor.byId(0)))), "the untied balloon did not come back as an item");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.balloon_keep", timeoutTicks = 200)
    public static void keptThenDropped(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, 4.5, 2.0, 4.5);
        tie(player, 2);
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        player.saveWithoutId(output);
        ServerPlayer loaded = player(helper, 2.5, 2.0, 2.5);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
        helper.assertValueEqual(Balloons.held(loaded), Balloons.held(player), "balloons after a save and load");
        loaded.setData(SliData.BALLOONS, List.of());
        player.die(level.damageSources().generic());
        helper.assertValueEqual(Balloons.count(player), 0, "balloons after dying");
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4.0));
        for (int i = 0; i < 2; i++) {
            ItemStack balloon = new ItemStack(Balloons.item(DyeColor.byId(i)));
            helper.assertTrue(drops.stream().anyMatch(drop -> ItemStack.isSameItem(drop.getItem(), balloon)), "a balloon did not drop on death");
        }
        helper.succeed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.balloon_dimension", timeoutTicks = 200)
    public static void followsAcrossDimensions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        ServerPlayer player = player(helper, 4.5, 2.0, 4.5);
        Vec3 home = player.position();
        tie(player, 2);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> player.teleport(new TeleportTransition(nether, new Vec3(0.5, 200.0, 0.5), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING)))
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(player.level() == nether, "the player did not change dimension");
                    helper.assertValueEqual(Balloons.entities(player).size(), 2, "balloons in the other dimension");
                    helper.assertTrue(Balloons.entities(player).stream().allMatch(balloon -> balloon.level() == nether && !balloon.isRemoved()), "a balloon stayed behind");
                    helper.assertTrue(level.getEntitiesOfClass(BalloonEntity.class, new AABB(home, home).inflate(6.0)).isEmpty(), "a balloon was left at home");
                    player.teleport(new TeleportTransition(level, home, Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/floor_12x12x12", batch = "sli.balloon_float", timeoutTicks = 200)
    public static void floating(GameTestHelper helper) {
        ServerPlayer player = player(helper, 3.5, 2.0, 6.5);
        tie(player, 1);
        BalloonEntity balloon = Balloons.entities(player).getFirst();
        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    double above = balloon.getY() - player.getY();
                    helper.assertTrue(above > 2.6 && above < 3.2, "the balloon floats " + above + " blocks up");
                    for (int x = 7; x <= 10; x++) {
                        for (int z = 5; z <= 8; z++) {
                            helper.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
                        }
                    }
                    Vec3 at = helper.absoluteVec(new Vec3(8.5, 2.0, 6.5));
                    player.setPos(at.x, at.y, at.z);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    double ceiling = helper.absoluteVec(new Vec3(0.0, 5.0, 0.0)).y;
                    boolean blocked = balloon.getBoundingBox().maxY <= ceiling + EPSILON || balloon.getX() < helper.absoluteVec(new Vec3(7.0, 0.0, 0.0)).x;
                    helper.assertTrue(blocked, "the balloon went through the ceiling");
                })
                .thenSucceed();
    }
}
