package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.hook.Clip;
import dev.leialoha.mods.sli.hook.Harness;
import dev.leialoha.mods.sli.hook.HookPhysics;
import dev.leialoha.mods.sli.hook.RopeItem;
import dev.leialoha.mods.sli.hook.SkyHookBlock;
import dev.leialoha.mods.sli.hook.SkyHookBlockEntity;
import dev.leialoha.mods.sli.hook.SkyHookTier;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.hook.TetheringCableItem;
import dev.leialoha.mods.sli.hook.ZiplineRide;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class HookGameTests {
    private static final float ROPE_EPSILON = 1.0E-3F;
    private static final double GRAVITY = 0.08;
    private HookGameTests() {
    }

    private static BlockPos hook(GameTestHelper helper, Block block, int x, int y, int z) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
        helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
        return pos;
    }

    private static SkyHookBlockEntity entity(ServerLevel level, BlockPos pos) {
        return (SkyHookBlockEntity) level.getBlockEntity(pos);
    }

    private static ServerPlayer player(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
        player.setPos(at.x, at.y, at.z);
        return player;
    }

    private static void wearHarness(ServerPlayer player) {
        wearHarness(player, Harness.MAX_ROPES);
    }

    private static void wearHarness(ServerPlayer player, int ropes) {
        ItemStack harness = new ItemStack(SliItems.HARNESS.get());
        harness.set(SliData.ROPES.get(), ropes);
        player.setItemSlot(EquipmentSlot.CHEST, harness);
    }

    private static void fall(ServerPlayer player) {
        player.move(MoverType.SELF, player.getDeltaMovement());
        player.setDeltaMovement(player.getDeltaMovement().add(0.0, -GRAVITY, 0.0));
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false);
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void tetherIsGone(GameTestHelper helper) {
        Identifier tether = SkyLinealIndustry.id("sky_tether");
        helper.assertFalse(BuiltInRegistries.BLOCK.containsKey(tether), "the Sky Tether block is still registered");
        helper.assertFalse(BuiltInRegistries.ITEM.containsKey(tether), "the Sky Tether item is still registered");
        helper.assertTrue(helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, tether)).isEmpty(),
                "the Sky Tether recipe is still loaded");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.hook_hanging", timeoutTicks = 100)
    public static void hanging(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 2, 5, 2);
        ServerPlayer player = player(helper, 2.5, 1.0, 2.5);
        SkyHooks.use(player, pos);
        helper.assertFalse(SkyHooks.clipped(player), "clipped on without a harness");
        wearHarness(player);
        SkyHooks.use(player, pos);
        Clip clip = SkyHooks.clip(player);
        helper.assertTrue(clip.hanging() && clip.hook().equals(pos), "the harness did not clip onto the hook");
        double expected = SkyHooks.harnessPoint(player).distanceTo(SkyHooks.anchor(pos));
        helper.assertTrue(Math.abs(clip.rope() - expected) < ROPE_EPSILON, "rope " + clip.rope() + " is not the distance " + expected);
        SkyHooks.setRope(player, 100.0F);
        helper.assertValueEqual(SkyHooks.clip(player).rope(), Harness.length(Harness.MAX_ROPES), "rope let out past the harness rope");
        SkyHooks.setRope(player, 0.0F);
        helper.assertValueEqual(SkyHooks.clip(player).rope(), SkyHooks.MIN_ROPE, "rope climbed past the minimum");
        SkyHooks.use(player, pos);
        helper.assertTrue(SkyHooks.clip(player).grabbing(), "using the hook again did not grab it");
        SkyHooks.release(player);
        helper.assertTrue(SkyHooks.clip(player).hanging(), "letting go of the hook did not hang from the rope");
        SkyHooks.unclip(player);
        Vec3 held = SkyHooks.constrain(new Vec3(0.0, -10.0, 0.0), Vec3.ZERO, 4.0);
        helper.assertTrue(held.distanceTo(new Vec3(0.0, -4.0, 0.0)) < 1.0E-6, "the rope did not hold the harness at its length");
        Vec3 slack = new Vec3(1.0, -2.0, 0.0);
        helper.assertTrue(SkyHooks.constrain(slack, Vec3.ZERO, 4.0) == slack, "a slack rope moved the harness");
        SkyHooks.use(player, pos);
        helper.startSequence()
                .thenExecute(() -> helper.assertTrue(SkyHooks.clipped(player), "clip lost before the release checks"))
                .thenExecute(() -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()))
                .thenWaitUntil(() -> helper.assertFalse(SkyHooks.clipped(player), "breaking the hook did not release the player"))
                .thenExecute(() -> {
                    level.setBlockAndUpdate(pos, SliBlocks.IRON_SKY_HOOK.get().defaultBlockState());
                    SkyHooks.use(player, pos);
                    helper.assertTrue(SkyHooks.clipped(player), "could not clip back on");
                    player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> helper.assertFalse(SkyHooks.clipped(player), "taking off the harness did not release the player"))
                .thenExecute(() -> {
                    wearHarness(player);
                    SkyHooks.use(player, pos);
                    SkyHooks.unclip(player);
                    helper.assertFalse(SkyHooks.clipped(player), "unclipping did not release the player");
                })
                .thenSucceed();
    }

    private static BlockPos place(GameTestHelper helper, ServerPlayer player, BlockPos against, Direction face) {
        ItemStack stack = new ItemStack(SliBlocks.IRON_SKY_HOOK.get());
        Vec3 at = Vec3.atCenterOf(against).relative(face, 0.5);
        stack.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(at, face, against, false)));
        return against.relative(face);
    }

    private static void assertSupport(GameTestHelper helper, BlockPos pos, Direction side) {
        BlockState state = helper.getLevel().getBlockState(pos);
        helper.assertTrue(state.is(SliBlocks.IRON_SKY_HOOK.get()), "no hook was placed at " + helper.relativePos(pos));
        helper.assertValueEqual(side, state.getValue(SkyHookBlock.SUPPORT), "the side the hook holds to");
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_support", timeoutTicks = 60)
    public static void needsSupport(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, 40.5, 1.0, 40.5);
        BlockPos stone = helper.absolutePos(new BlockPos(10, 6, 10));
        BlockPos fence = helper.absolutePos(new BlockPos(20, 6, 10));
        BlockPos chain = helper.absolutePos(new BlockPos(30, 6, 10));
        level.setBlockAndUpdate(stone, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(fence, Blocks.OAK_FENCE.defaultBlockState());
        level.setBlockAndUpdate(chain, Blocks.IRON_CHAIN.defaultBlockState());
        assertSupport(helper, place(helper, player, stone, Direction.DOWN), Direction.UP);
        for (Direction face : Direction.Plane.HORIZONTAL) {
            assertSupport(helper, place(helper, player, stone, face), face.getOpposite());
        }
        assertSupport(helper, place(helper, player, fence, Direction.DOWN), Direction.UP);
        assertSupport(helper, place(helper, player, chain, Direction.DOWN), Direction.UP);
        helper.assertTrue(level.getBlockState(place(helper, player, stone, Direction.UP)).isAir(), "a hook stands on top of a block");
        helper.assertTrue(level.getBlockState(place(helper, player, fence, Direction.EAST)).isAir(), "a hook holds to the side of a fence");

        BlockPos wall = helper.absolutePos(new BlockPos(10, 6, 30));
        BlockPos farWall = helper.absolutePos(new BlockPos(25, 6, 30));
        level.setBlockAndUpdate(wall, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(farWall, Blocks.BEDROCK.defaultBlockState());
        BlockPos hook = place(helper, player, wall, Direction.EAST);
        BlockPos far = place(helper, player, farWall, Direction.WEST);
        helper.assertValueEqual(SkyHooks.link(level, hook, far), SkyHooks.Link.LINKED, "link between two wall hooks");
        Vec3 under = SkyHooks.anchor(hook).subtract(0.0, 3.0, 0.0);
        player.setPos(under.x, under.y, under.z);
        wearHarness(player);
        SkyHooks.use(player, hook);
        helper.assertTrue(SkyHooks.clipped(player), "could not clip onto a wall hook");
        BlockPos floating = hook(helper, SliBlocks.COPPER_SKY_HOOK.get(), 40, 6, 30);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(floating).is(SliBlocks.COPPER_SKY_HOOK.get()), "an old floating hook fell without a change next to it");
                    level.setBlockAndUpdate(floating.north(), Blocks.BEDROCK.defaultBlockState());
                    helper.assertTrue(level.getBlockState(floating).isAir(), "a floating hook survived a change next to it");
                    level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
                    helper.assertTrue(level.getBlockState(hook).isAir(), "the hook survived losing its wall");
                    helper.assertTrue(entity(level, far).links().isEmpty(), "the far hook kept a link to the lost hook");
                    List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(hook).inflate(2.0));
                    helper.assertTrue(dropped.stream().anyMatch(item -> item.getItem().is(SliBlocks.IRON_SKY_HOOK.get().asItem())), "the hook did not drop");
                    helper.assertTrue(dropped.stream().anyMatch(item -> item.getItem().is(SliItems.TETHERING_CABLE.get())), "the cable did not drop");
                    dropped.forEach(ItemEntity::discard);
                })
                .thenWaitUntil(() -> helper.assertFalse(SkyHooks.clipped(player), "losing the hook did not release the player"))
                .thenSucceed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_linking", timeoutTicks = 100)
    public static void linking(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos copper = hook(helper, SliBlocks.COPPER_SKY_HOOK.get(), 2, 6, 2);
        BlockPos ironA = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 6, 6, 2);
        BlockPos ironB = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 16, 6, 2);
        BlockPos ironC = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 6, 6, 12);
        helper.assertValueEqual(SkyHooks.link(level, copper, ironA), SkyHooks.Link.COPPER, "copper link");
        helper.assertValueEqual(SkyHooks.link(level, ironA, ironB), SkyHooks.Link.LINKED, "iron link");
        helper.assertValueEqual(SkyHooks.link(level, ironB, ironA), SkyHooks.Link.ALREADY, "repeat link");
        helper.assertValueEqual(SkyHooks.link(level, ironA, ironC), SkyHooks.Link.FULL, "second link on an iron hook");

        BlockPos diamond = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 14, 6, 20);
        BlockPos diamondB = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 24, 6, 20);
        BlockPos diamondC = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 14, 6, 30);
        helper.assertValueEqual(SkyHooks.link(level, diamond, ironC), SkyHooks.Link.LINKED, "diamond to iron");
        helper.assertValueEqual(SkyHooks.link(level, diamond, diamondB), SkyHooks.Link.LINKED, "second diamond link");
        helper.assertValueEqual(SkyHooks.link(level, diamond, diamondC), SkyHooks.Link.FULL, "third link on a diamond hook");

        BlockPos farIronA = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 2, 6, 50);
        BlockPos farIronB = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 2 + SkyHookTier.IRON.span() + 1, 6, 50);
        helper.assertValueEqual(SkyHooks.link(level, farIronA, farIronB), SkyHooks.Link.TOO_FAR, "iron span limit");
        BlockPos farDiamondA = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 2, 6, 60);
        BlockPos farDiamondB = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 2 + SkyHookTier.IRON.span() + 1, 6, 60);
        helper.assertValueEqual(SkyHooks.link(level, farDiamondA, farDiamondB), SkyHooks.Link.LINKED, "diamond reaches past the iron span");
        BlockPos mixedIron = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 2, 6, 70);
        BlockPos mixedDiamond = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 2 + SkyHookTier.IRON.span() + 1, 6, 70);
        helper.assertValueEqual(SkyHooks.link(level, mixedIron, mixedDiamond), SkyHooks.Link.TOO_FAR, "a mixed link uses the lower span");

        BlockPos walledA = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 60, 6, 2);
        BlockPos walledB = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 70, 6, 2);
        level.setBlockAndUpdate(helper.absolutePos(new BlockPos(65, 6, 2)), Blocks.BEDROCK.defaultBlockState());
        helper.assertValueEqual(SkyHooks.link(level, walledA, walledB), SkyHooks.Link.BLOCKED, "link through a wall");

        ServerPlayer player = player(helper, 80.5, 1.0, 80.5);
        BlockPos cableA = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 80, 6, 80);
        BlockPos cableB = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 90, 6, 80);
        ItemStack cables = new ItemStack(SliItems.TETHERING_CABLE.get(), 2);
        helper.assertFalse(TetheringCableItem.attach(player, cables, copper), "a cable started on a copper hook");
        helper.assertTrue(TetheringCableItem.attach(player, cables, cableA), "the cable did not start");
        helper.assertTrue(TetheringCableItem.attach(player, cables, cableB), "the cable did not link");
        helper.assertValueEqual(cables.getCount(), 1, "cables left after a link");
        helper.assertTrue(SkyHooks.linked(level, cableA, cableB), "the cable left the hooks unlinked");
        helper.assertTrue(TetheringCableItem.attach(player, cables, walledA), "the second cable did not start");
        helper.assertFalse(TetheringCableItem.attach(player, cables, walledB), "a blocked cable linked");
        helper.assertValueEqual(cables.getCount(), 1, "cables left after a refused link");

        level.destroyBlock(ironA, false);
        helper.assertTrue(entity(level, ironB).links().isEmpty(), "the far hook kept a link to a broken hook");
        List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(ironA).inflate(2.0),
                item -> item.getItem().is(SliItems.TETHERING_CABLE.get()));
        helper.assertValueEqual(dropped.stream().mapToInt(item -> item.getItem().getCount()).sum(), 1, "cables dropped by the broken hook");
        dropped.forEach(ItemEntity::discard);
        helper.succeed();
    }

    private static ServerPlayer rider(GameTestHelper helper, BlockPos from, BlockPos to, double t, Vec3 motion) {
        Vec3 a = SkyHooks.anchor(from);
        Vec3 at = a.add(SkyHooks.anchor(to).subtract(a).scale(t)).subtract(0.0, SkyHooks.LINE_HANG, 0.0);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(at.x, at.y, at.z);
        player.setDeltaMovement(motion);
        wearHarness(player, 0);
        helper.assertTrue(SkyHooks.ride(player, from, to), "could not clip onto the cable");
        return player;
    }

    private static ZiplineRide ride(ServerPlayer player, ZiplineRide line, double push, int ticks, List<ZiplineRide> seen) {
        for (int i = 0; i < ticks; i++) {
            fall(player);
            ZiplineRide next = HookPhysics.ride(player, player.level(), line, Vec3.ZERO, push, SkyHooks.clip(player).rope());
            if (!next.same(line.from(), line.to())) {
                SkyHooks.ride(player, next.from(), next.to());
                seen.add(next);
            }
            line = next;
        }
        return line;
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_riding", timeoutTicks = 100)
    public static void riding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos top = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 10, 10, 10);
        BlockPos middle = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 25, 7, 10);
        BlockPos bottom = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 40, 4, 10);
        helper.assertValueEqual(SkyHooks.link(level, top, middle), SkyHooks.Link.LINKED, "upper cable");
        helper.assertValueEqual(SkyHooks.link(level, middle, bottom), SkyHooks.Link.LINKED, "lower cable");

        ServerPlayer sliding = rider(helper, top, middle, 0.05, Vec3.ZERO);
        List<ZiplineRide> seen = new ArrayList<>();
        double start = sliding.getX();
        ZiplineRide line = ride(sliding, new ZiplineRide(top, middle), 0.0, 400, seen);
        helper.assertTrue(sliding.getX() > start + 1.0, "the rider did not slide downhill");
        helper.assertTrue(seen.stream().anyMatch(next -> next.same(middle, bottom)), "the rider did not pass the diamond hook");
        helper.assertTrue(line.same(middle, bottom) && SkyHooks.clip(sliding).sameLine(middle, bottom), "the rider is not on the lower cable");
        helper.assertTrue(SkyHooks.harnessPoint(sliding).distanceTo(SkyHooks.anchor(bottom)) < HookPhysics.LINE_ROPE + 1.5,
                "the rider did not stop at the iron end: " + sliding.position());

        ServerPlayer stuck = rider(helper, bottom, middle, 0.0, Vec3.ZERO);
        Vec3 stuckStart = stuck.position();
        ride(stuck, new ZiplineRide(bottom, middle), 0.0, 60, new ArrayList<>());
        helper.assertTrue(stuck.getX() > stuckStart.x - 0.3, "the rider climbed without pushing: " + stuck.position());
        ServerPlayer climbing = rider(helper, bottom, middle, 0.0, Vec3.ZERO);
        double climbStart = climbing.getX();
        ride(climbing, new ZiplineRide(bottom, middle), 1.0, 60, new ArrayList<>());
        helper.assertTrue(climbing.getX() < climbStart - 0.5, "pushing did not crawl uphill: " + climbing.position());

        ServerPlayer player = player(helper, 32.5, 6.0 - SkyHooks.LINE_HANG, 10.5);
        helper.assertFalse(SkyHooks.ride(player, middle, bottom), "rode a cable without a harness");
        wearHarness(player, 0);
        helper.assertTrue(SkyHooks.ride(player, middle, bottom), "could not clip onto the cable with a bare harness");
        helper.assertFalse(SkyHooks.ride(player, top, bottom), "rode between hooks that are not linked");
        List.of(sliding, stuck, climbing, player).forEach(SkyHooks::unclip);
        helper.succeed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_ring", timeoutTicks = 100)
    public static void ringRide(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 20, 9, 20);
        BlockPos b = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 32, 9, 20);
        BlockPos c = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 32, 9, 32);
        BlockPos d = hook(helper, SliBlocks.DIAMOND_SKY_HOOK.get(), 20, 9, 32);
        helper.assertValueEqual(SkyHooks.link(level, a, b), SkyHooks.Link.LINKED, "ring cable a-b");
        helper.assertValueEqual(SkyHooks.link(level, b, c), SkyHooks.Link.LINKED, "ring cable b-c");
        helper.assertValueEqual(SkyHooks.link(level, c, d), SkyHooks.Link.LINKED, "ring cable c-d");
        helper.assertValueEqual(SkyHooks.link(level, d, a), SkyHooks.Link.LINKED, "ring cable d-a closes the ring");
        ServerPlayer player = rider(helper, a, b, 0.1, new Vec3(0.8, 0.0, 0.0));
        List<ZiplineRide> seen = new ArrayList<>();
        ride(player, new ZiplineRide(a, b), 1.0, 400, seen);
        helper.assertTrue(seen.stream().anyMatch(line -> line.same(b, c)) && seen.stream().anyMatch(line -> line.same(c, d))
                && seen.stream().anyMatch(line -> line.same(d, a)) && seen.stream().anyMatch(line -> line.same(a, b)),
                "the rider did not go all the way round the ring: " + seen);
        helper.assertTrue(SkyHooks.clipped(player), "the rider came off the ring");
        SkyHooks.unclip(player);
        helper.succeed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_switch", timeoutTicks = 60)
    public static void switchHooks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos first = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 10, 8, 10);
        BlockPos second = hook(helper, SliBlocks.COPPER_SKY_HOOK.get(), 12, 8, 10);
        BlockPos lineA = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 11, 8, 12);
        BlockPos lineB = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 25, 8, 12);
        helper.assertValueEqual(SkyHooks.link(level, lineA, lineB), SkyHooks.Link.LINKED, "zipline cable");
        ServerPlayer player = player(helper, 11.0, 5.0, 10.5);
        wearHarness(player);
        SkyHooks.use(player, first);
        helper.assertTrue(SkyHooks.clip(player).hanging() && SkyHooks.clip(player).hook().equals(first), "did not clip onto the first hook");
        SkyHooks.use(player, second);
        helper.assertTrue(SkyHooks.clip(player).hanging() && SkyHooks.clip(player).hook().equals(second), "did not switch to the second hook");
        SkyHooks.use(player, lineA);
        helper.assertTrue(SkyHooks.clip(player).sameLine(lineA, lineB), "did not switch onto the cable from a hook");
        SkyHooks.use(player, lineA);
        helper.assertTrue(SkyHooks.clip(player).grabbing() && SkyHooks.clip(player).hook().equals(lineA), "using a hook of the own cable did not grab it");
        SkyHooks.release(player);
        helper.assertTrue(SkyHooks.clip(player).hanging() && SkyHooks.clip(player).hook().equals(lineA), "letting go of a cable hook did not hang from it");
        SkyHooks.use(player, first);
        helper.assertTrue(SkyHooks.clip(player).hanging() && SkyHooks.clip(player).hook().equals(first), "did not switch from the cable to a hook");
        SkyHooks.unclip(player);

        ServerPlayer bare = player(helper, 11.0, 5.0, 10.5);
        wearHarness(bare, 0);
        SkyHooks.use(bare, lineA);
        helper.assertTrue(SkyHooks.clip(bare).riding(), "a bare harness did not ride the cable");
        SkyHooks.use(bare, first);
        helper.assertTrue(SkyHooks.clip(bare).riding(), "a bare harness let go of the cable for a hook it cannot hang from");
        SkyHooks.use(bare, lineA);
        helper.assertTrue(SkyHooks.clip(bare).grabbing(), "a bare harness could not grab a hook of its cable");
        SkyHooks.release(bare);
        helper.assertTrue(SkyHooks.clip(bare).sameLine(lineA, lineB), "a bare harness did not go back onto the cable after the grab");
        SkyHooks.unclip(bare);
        helper.succeed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_line_rope", timeoutTicks = 60)
    public static void lineRope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 10, 10, 10);
        BlockPos b = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 25, 10, 10);
        helper.assertValueEqual(SkyHooks.link(level, a, b), SkyHooks.Link.LINKED, "zipline cable");
        ServerPlayer player = player(helper, 17.5, 10.5 - SkyHooks.HARNESS_HEIGHT - 4.0, 10.5);
        wearHarness(player);
        helper.assertTrue(SkyHooks.ride(player, a, b), "could not clip onto the cable 4 blocks below it");
        helper.assertTrue(Math.abs(SkyHooks.clip(player).rope() - 4.0F) < ROPE_EPSILON, "the cable rope is not the distance: " + SkyHooks.clip(player).rope());
        SkyHooks.setRope(player, 100.0F);
        helper.assertValueEqual(SkyHooks.clip(player).rope(), Harness.length(Harness.MAX_ROPES), "cable rope let out past the harness rope");
        ServerPlayer far = player(helper, 17.5, 10.5 - SkyHooks.HARNESS_HEIGHT - 5.0, 10.5);
        wearHarness(far);
        helper.assertTrue(SkyHooks.ride(far, a, b), "could not clip onto the cable 5 blocks below it");
        SkyHooks.setRope(far, 12.0F);
        helper.assertTrue(SkyHooks.holds(far, SkyHooks.clip(far)), "a long cable rope let go");
        for (int i = 0; i < 40; i++) {
            fall(far);
            HookPhysics.ride(far, level, new ZiplineRide(a, b), Vec3.ZERO, 0.0, SkyHooks.clip(far).rope());
        }
        double hang = new ZiplineRide(a, b).point(SkyHooks.harnessPoint(far)).distanceTo(SkyHooks.harnessPoint(far));
        helper.assertTrue(hang <= 12.0 + 1.0E-3, "the rider fell past the cable rope: " + hang);
        ServerPlayer bare = player(helper, 17.5, 10.5 - SkyHooks.HARNESS_HEIGHT - 1.0, 10.5);
        wearHarness(bare, 0);
        SkyHooks.ride(bare, a, b);
        SkyHooks.setRope(bare, 100.0F);
        helper.assertValueEqual(SkyHooks.clip(bare).rope(), (float) HookPhysics.LINE_ROPE, "a bare harness rope on a cable");
        List.of(player, far, bare).forEach(SkyHooks::unclip);
        helper.succeed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_swing_limit", timeoutTicks = 60)
    public static void swingSettles(GameTestHelper helper) {
        BlockPos pos = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 20, 10, 20);
        ServerPlayer player = player(helper, 20.5, 10.5 - SkyHooks.HARNESS_HEIGHT - 5.0, 20.5);
        wearHarness(player);
        SkyHooks.use(player, pos);
        double highest = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 400; i++) {
            player.move(MoverType.SELF, player.getDeltaMovement());
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(new Vec3(v.x * 0.91, (v.y - GRAVITY) * 0.98, v.z * 0.91));
            player.setDeltaMovement(HookPhysics.undrag(player.getDeltaMovement()));
            HookPhysics.hang(player, SkyHooks.anchor(pos), SkyHooks.clip(player).rope(), new Vec3(1.0, 0.0, 0.0));
            highest = Math.max(highest, SkyHooks.harnessPoint(player).y);
        }
        helper.assertTrue(highest < SkyHooks.anchor(pos).y - 2.0, "holding one direction swung up near the hook: " + (highest - SkyHooks.anchor(pos).y));
        SkyHooks.unclip(player);
        helper.succeed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_cable_breaks", timeoutTicks = 100)
    public static void blockedCableBreaks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 10, 8, 10);
        BlockPos b = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 20, 8, 10);
        BlockPos c = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 10, 8, 20);
        BlockPos d = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 20, 8, 20);
        helper.assertValueEqual(SkyHooks.link(level, a, b), SkyHooks.Link.LINKED, "cable to break");
        helper.assertValueEqual(SkyHooks.link(level, c, d), SkyHooks.Link.LINKED, "cable to keep");
        BlockPos wall = helper.absolutePos(new BlockPos(15, 8, 10));
        level.setBlockAndUpdate(wall, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(helper.absolutePos(new BlockPos(15, 6, 20)), Blocks.BEDROCK.defaultBlockState());
        AABB around = new AABB(SkyHooks.anchor(a), SkyHooks.anchor(b)).inflate(2.0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertFalse(SkyHooks.linked(level, a, b), "a cable through a block did not break"))
                .thenExecute(() -> {
                    helper.assertTrue(entity(level, a).links().isEmpty() && entity(level, b).links().isEmpty(), "a broken cable left a link behind");
                    List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, around, item -> item.getItem().is(SliItems.TETHERING_CABLE.get()));
                    helper.assertValueEqual(dropped.stream().mapToInt(item -> item.getItem().getCount()).sum(), 1, "cables dropped by the broken cable");
                    helper.assertTrue(dropped.stream().allMatch(item -> level.noCollision(item, item.getBoundingBox())), "the cable dropped inside a block");
                    helper.assertTrue(SkyHooks.linked(level, c, d), "a cable with a block beside it broke");
                    dropped.forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.hook_detach", timeoutTicks = 60)
    public static void detachOnGround(GameTestHelper helper) {
        BlockPos pos = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 4, 6, 4);
        ServerPlayer player = player(helper, 4.5, 3.0, 4.5);
        wearHarness(player);
        SkyHooks.use(player, pos);
        helper.assertTrue(SkyHooks.clip(player).hanging(), "the harness did not clip on");
        player.setShiftKeyDown(true);
        player.setOnGround(false);
        helper.assertTrue(CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit(pos)).isCanceled(),
                "sneak-using the hook mid-air was not handled");
        helper.assertTrue(SkyHooks.clipped(player), "sneak-using the hook mid-air unclipped");
        player.setShiftKeyDown(false);
        SkyHooks.use(player, pos);
        helper.assertTrue(SkyHooks.clipped(player), "using the hook unclipped");
        SkyHooks.release(player);
        player.setPos(player.getX(), helper.absoluteVec(new Vec3(0.0, 1.0, 0.0)).y, player.getZ());
        player.setOnGround(true);
        player.setShiftKeyDown(true);
        BlockPos other = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 1, 6, 1);
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, other, hit(other));
        helper.assertTrue(SkyHooks.clipped(player), "sneak-using another hook unclipped");
        helper.assertTrue(CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit(pos)).isCanceled(),
                "sneak-using the hook on the ground was not handled");
        helper.assertFalse(SkyHooks.clipped(player), "sneak-using the hook on the ground did not unclip");
        player.setShiftKeyDown(false);
        helper.succeed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_grab", timeoutTicks = 200)
    public static void grabClimbs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 10, 8, 10);
        ServerPlayer player = player(helper, 10.5, 4.5, 10.5);
        wearHarness(player);
        SkyHooks.use(player, pos);
        SkyHooks.use(player, pos);
        helper.assertTrue(SkyHooks.clip(player).grabbing(), "using the hook while hanging did not grab it");
        Vec3 side = HookPhysics.side(0.0F);
        double[] heights = new double[3];
        float[] pitches = {0.0F, 45.0F, 90.0F};
        float progress = 0.0F;
        for (int p = 0; p < pitches.length; p++) {
            for (int i = 0; i < 60; i++) {
                progress = HookPhysics.grab(player, pos, progress, pitches[p], side);
                helper.assertTrue(level.noCollision(player, player.getBoundingBox()), "the climb went through a block at pitch " + pitches[p]);
            }
            heights[p] = player.getY();
            helper.assertTrue(level.noCollision(player, player.getBoundingBox()), "grabbing moved the player into a block at pitch " + pitches[p]);
        }
        helper.assertTrue(Math.abs(heights[0] - (pos.getY() - HookPhysics.GRAB_LOW)) < 0.05, "looking ahead did not hang below the hook: " + heights[0]);
        helper.assertTrue(heights[1] > heights[0] + 0.5 && heights[1] < heights[2] - 0.5, "looking down did not pull up part way: " + heights[1]);
        helper.assertTrue(Math.abs(heights[2] - (pos.getY() + 1.0)) < 0.05 && player.onGround(), "looking straight down did not climb onto the hook: " + heights[2]);
        helper.assertTrue(SkyHooks.holds(player, SkyHooks.clip(player)), "the grab let go at the top");

        BlockPos capped = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 30, 8, 10);
        level.setBlockAndUpdate(capped.above(), Blocks.BEDROCK.defaultBlockState());
        ServerPlayer blocked = player(helper, 30.5, 4.5, 10.5);
        wearHarness(blocked);
        SkyHooks.use(blocked, capped);
        SkyHooks.use(blocked, capped);
        float blockedProgress = 0.0F;
        for (int i = 0; i < 60; i++) {
            blockedProgress = HookPhysics.grab(blocked, capped, blockedProgress, 90.0F, side);
        }
        double offTop = Math.hypot(blocked.getX() - (capped.getX() + 0.5), blocked.getZ() - (capped.getZ() + 0.5));
        helper.assertTrue(offTop > 0.5 && level.noCollision(blocked, blocked.getBoundingBox()),
                "climbed onto a hook with a block above it: " + blocked.position());

        SkyHooks.release(player);
        helper.assertTrue(SkyHooks.clip(player).hanging(), "letting go of the grab did not hang from the rope");
        SkyHooks.unclip(player);
        SkyHooks.unclip(blocked);
        helper.succeed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.hook_walls", timeoutTicks = 60)
    public static void ropeStopsAtWalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 10, 8, 10);
        ServerPlayer player = player(helper, 10.5, 5.0, 10.5);
        wearHarness(player);
        SkyHooks.use(player, pos);
        SkyHooks.setRope(player, 2.0F);
        player.setPos(player.getX() + 4.0, player.getY(), player.getZ());
        Vec3 harness = SkyHooks.harnessPoint(player);
        Vec3 held = SkyHooks.constrain(harness, SkyHooks.anchor(pos), 2.0);
        Vec3 target = player.position().add(held.subtract(harness));
        BlockPos wall = BlockPos.containing(target.x - 0.6, target.y + 0.5, target.z);
        for (int y = -2; y <= 3; y++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlockAndUpdate(wall.offset(0, y, z), Blocks.BEDROCK.defaultBlockState());
            }
        }
        for (int i = 0; i < 20; i++) {
            fall(player);
            HookPhysics.hang(player, SkyHooks.anchor(pos), 2.0, Vec3.ZERO);
            helper.assertTrue(level.noCollision(player, player.getBoundingBox()), "the rope pulled the player into a block on tick " + i);
        }
        SkyHooks.unclip(player);
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.hook_rope", timeoutTicks = 60)
    public static void harnessRope(GameTestHelper helper) {
        BlockPos pos = hook(helper, SliBlocks.IRON_SKY_HOOK.get(), 2, 5, 2);
        ServerPlayer player = player(helper, 2.5, 1.0, 2.5);
        ItemStack rope = new ItemStack(SliItems.ROPE.get(), 10);
        helper.assertFalse(RopeItem.apply(player, rope, false), "rope went on without a harness");
        wearHarness(player, 0);
        SkyHooks.use(player, pos);
        helper.assertFalse(SkyHooks.clipped(player), "a harness with no rope hung from a hook");
        for (int i = 0; i < Harness.MAX_ROPES; i++) {
            helper.assertTrue(RopeItem.apply(player, rope, false), "rope " + (i + 1) + " did not go on");
        }
        helper.assertFalse(RopeItem.apply(player, rope, false), "rope went on past the limit");
        helper.assertValueEqual(rope.getCount(), 10 - Harness.MAX_ROPES, "rope items used");
        helper.assertValueEqual(Harness.length(player), 20.0F, "harness rope length at the limit");
        helper.assertValueEqual(Harness.length(1), Harness.ROPE_PER, "length of one rope");
        SkyHooks.use(player, pos);
        helper.assertTrue(SkyHooks.clipped(player), "a harness with rope did not hang");
        helper.assertFalse(RopeItem.apply(player, rope, true), "rope came off while clipped");
        SkyHooks.unclip(player);
        helper.assertTrue(RopeItem.apply(player, rope, true), "rope did not come off");
        helper.assertValueEqual(Harness.length(player), 20.0F - Harness.ROPE_PER, "harness rope after taking one off");
        helper.assertValueEqual(player.getInventory().countItem(SliItems.ROPE.get()), 1, "rope given back");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_25x8x25", batch = "sli.hook_cloud_falls", timeoutTicks = 40)
    public static void cloudSoftensFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 origin = helper.absoluteVec(new Vec3(12.0, 4.75, 12.0));
        CloudPlatformEntity platform = CloudPlatforms.spawn(level, UUID.randomUUID(),
                new CloudLayout(List.of(new CloudLayout.Cell(0, 0))), origin.x, origin.y, origin.z);
        ServerPlayer onCloud = helper.makeMockServerPlayerInLevel();
        onCloud.setGameMode(GameType.SURVIVAL);
        platform.configure(onCloud.getUUID(), platform.rootLayout());
        ServerPlayer onGround = player(helper, 3.5, 1.0, 3.5);
        ServerPlayer hanging = player(helper, 6.5, 3.0, 6.5);
        BlockPos hook = hook(helper, SliBlocks.COPPER_SKY_HOOK.get(), 6, 6, 6);
        wearHarness(hanging);
        SkyHooks.use(hanging, hook);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(SkyHooks.clipped(hanging), "the hanging player came off the hook");
                    onCloud.setPos(platform.getX() + 1.0, platform.surfaceY(), platform.getZ() + 1.0);
                    onCloud.setOnGround(true);
                    LivingFallEvent cloudFall = CommonHooks.onLivingFall(onCloud, 13.0, 1.0F);
                    LivingFallEvent groundFall = CommonHooks.onLivingFall(onGround, 13.0, 1.0F);
                    LivingFallEvent clippedFall = CommonHooks.onLivingFall(hanging, 13.0, 1.0F);
                    helper.assertFalse(cloudFall.isCanceled() || groundFall.isCanceled(), "an unclipped fall was cancelled");
                    helper.assertValueEqual(groundFall.getDamageMultiplier(), 1.0F, "fall damage multiplier on the ground");
                    helper.assertValueEqual(cloudFall.getDamageMultiplier(), SkyHooks.CLOUD_FALL_MULTIPLIER, "fall damage multiplier on a cloud");
                    helper.assertTrue(clippedFall.isCanceled(), "a fall while clipped was not cancelled");
                    SkyHooks.unclip(hanging);
                    platform.discard();
                })
                .thenSucceed();
    }
}
