package dev.leialoha.mods.sli.gametest;

import com.mojang.serialization.JsonOps;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.BlockPuffs;
import dev.leialoha.mods.sli.access.ChanneledWindsBlock;
import dev.leialoha.mods.sli.access.ChanneledWindsMenu;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.CloudGuests;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.wind.WindNetworks;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class AccessGameTests {
    private static final CloudLayout FOUR = new CloudLayout(List.of(new CloudLayout.Cell(0, 0), new CloudLayout.Cell(1, 0), new CloudLayout.Cell(0, 1), new CloudLayout.Cell(1, 1)));

    private AccessGameTests() {
    }

    private static CloudPlatformEntity cloud(GameTestHelper helper, UUID owner) {
        Vec3 at = helper.absoluteVec(new Vec3(6.0, 8.0 - CloudLayout.THICKNESS, 6.0));
        return CloudPlatforms.spawn(helper.getLevel(), owner, FOUR, at.x, at.y, at.z);
    }

    private static ServerPlayer survivor(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        return player;
    }

    private static void allow(GameTestHelper helper, UUID owner, ServerPlayer player, Access access) {
        CloudAccess.set(helper.getLevel().getServer(), owner, new Guest(player.getUUID(), "guest", access));
    }

    private static double drop(ServerPlayer player, BlockPos on) {
        player.setPos(on.getX() + 0.5, on.getY() + 0.5, on.getZ() + 0.5);
        player.move(MoverType.SELF, new Vec3(0.0, -2.0, 0.0));
        return player.getY() - on.getY();
    }

    private static boolean use(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        return player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND, hit).consumesAction();
    }

    @GameTestCase(template = "testkit/empty_16x16x16", batch = "sli.access_solid")
    public static void strangersFallThroughTheCloud(GameTestHelper helper) {
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity cloud = cloud(helper, owner);
        ServerPlayer stranger = survivor(helper);
        ServerPlayer visitor = survivor(helper);
        ServerPlayer builder = survivor(helper);
        allow(helper, owner, visitor, Access.VISIT);
        allow(helper, owner, builder, Access.BUILD);
        BlockPos on = cloud.anchor();
        helper.assertTrue(drop(stranger, on) < -1.0, "a stranger stood on the cloud");
        helper.assertTrue(Math.abs(drop(visitor, on)) < 0.01, "a visitor fell through the cloud");
        helper.assertTrue(Math.abs(drop(builder, on)) < 0.01, "a builder fell through the cloud");
        allow(helper, owner, visitor, Access.NONE);
        helper.assertTrue(drop(visitor, on) < -1.0, "a removed visitor still stood on the cloud");
        cloud.discard();
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_16x16x16", batch = "sli.access_puff", timeoutTicks = 100)
    public static void blocksPuffForStrangers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity cloud = cloud(helper, owner);
        BlockPos chest = cloud.anchor();
        BlockPos wall = chest.offset(2, 0, 0);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND));
        ServerPlayer visitor = survivor(helper);
        allow(helper, owner, visitor, Access.VISIT);
        ServerPlayer stranger = survivor(helper);
        helper.assertTrue(drop(visitor, chest) < 0.45, "the visitor did not move");
        visitor.setPos(wall.getX() + 0.5, wall.getY() + 1.5, wall.getZ() + 0.5);
        visitor.move(MoverType.SELF, new Vec3(0.0, -2.0, 0.0));
        helper.assertTrue(Math.abs(visitor.getY() - wall.getY() - 1.0) < 0.01, "a visitor fell through a block");
        stranger.setPos(wall.getX() - 0.5, wall.getY(), wall.getZ() + 0.5);
        stranger.move(MoverType.SELF, new Vec3(1.0, 0.0, 0.0));
        helper.assertTrue(stranger.getX() < wall.getX(), "a stranger walked through a wall");
        stranger.setPos(chest.getX() + 0.5, chest.getY() + 0.875, chest.getZ() + 0.5);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    stranger.doTick();
                    helper.assertTrue(BlockPuffs.isGoneFor(stranger, chest), "the chest did not puff away");
                })
                .thenExecute(() -> {
                    helper.assertFalse(BlockPuffs.isGoneFor(visitor, chest), "the chest puffed away for the visitor");
                    stranger.move(MoverType.SELF, new Vec3(0.0, -3.0, 0.0));
                    helper.assertTrue(stranger.getY() < chest.getY() - 1.0, "the stranger did not fall through the chest");
                    helper.assertTrue(level.getBlockEntity(chest) instanceof ChestBlockEntity kept && kept.getItem(0).is(Items.DIAMOND), "the chest left the world");
                })
                .thenWaitUntil(() -> {
                    stranger.doTick();
                    helper.assertFalse(BlockPuffs.isGoneFor(stranger, chest), "the chest did not form back");
                })
                .thenExecute(() -> {
                    level.removeBlock(chest, false);
                    level.removeBlock(wall, false);
                    cloud.discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_16x16x16", batch = "sli.access_use")
    public static void permissionsDecideWhatYouCanDo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity cloud = cloud(helper, owner);
        BlockPos floor = cloud.anchor();
        BlockPos chest = floor.offset(1, 0, 0);
        BlockPos lever = floor.offset(2, 0, 0);
        level.setBlockAndUpdate(floor, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(lever.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        ServerPlayer player = survivor(helper);
        for (Access access : List.of(Access.NONE, Access.VISIT, Access.BUILD)) {
            allow(helper, owner, player, access);
            boolean builds = access == Access.BUILD;
            boolean before = level.getBlockState(lever).getValue(LeverBlock.POWERED);
            use(player, lever, ItemStack.EMPTY);
            helper.assertValueEqual(level.getBlockState(lever).getValue(LeverBlock.POWERED) != before, access != Access.NONE, access + " uses a lever");
            use(player, chest, ItemStack.EMPTY);
            helper.assertValueEqual(player.containerMenu instanceof ChestMenu, builds, access + " opens a chest");
            player.closeContainer();
            use(player, floor, new ItemStack(Items.COBBLESTONE));
            helper.assertValueEqual(level.getBlockState(floor.above()).is(Blocks.COBBLESTONE), builds, access + " places a block");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.destroyBlock(floor);
            helper.assertValueEqual(level.getBlockState(floor).isAir(), builds, access + " breaks a block");
        }
        for (BlockPos pos : List.of(floor.above(), lever, lever.below(), chest)) {
            level.removeBlock(pos, false);
        }
        cloud.discard();
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_16x16x16", batch = "sli.access_removed")
    public static void removingAVisitorSlowsTheFall(GameTestHelper helper) {
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity cloud = cloud(helper, owner);
        ServerPlayer visitor = survivor(helper);
        allow(helper, owner, visitor, Access.VISIT);
        drop(visitor, cloud.anchor());
        allow(helper, owner, visitor, Access.BUILD);
        helper.assertFalse(visitor.hasEffect(MobEffects.SLOW_FALLING), "changing a permission slowed the fall");
        allow(helper, owner, visitor, Access.NONE);
        helper.assertTrue(visitor.hasEffect(MobEffects.SLOW_FALLING), "a removed visitor got no Slow Falling");
        cloud.discard();
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void guestsAreSaved(GameTestHelper helper) {
        UUID owner = UUID.randomUUID();
        Guest guest = new Guest(UUID.randomUUID(), "Friend", Access.BUILD);
        CloudAccess.set(helper.getLevel().getServer(), owner, guest);
        CloudGuests guests = CloudGuests.get(helper.getLevel().getServer());
        CloudGuests again = CloudGuests.CODEC.parse(JsonOps.INSTANCE, CloudGuests.CODEC.encodeStart(JsonOps.INSTANCE, guests).getOrThrow()).getOrThrow();
        helper.assertValueEqual(again.list(owner), List.of(guest), "guests after saving and loading");
        helper.assertTrue(guests.isDirty(), "the guests would not be saved");
        CloudAccess.set(helper.getLevel().getServer(), owner, new Guest(guest.id(), guest.name(), Access.NONE));
        helper.assertTrue(guests.list(owner).isEmpty(), "a removed guest is still listed");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/empty_16x16x16", batch = "sli.access_block", timeoutTicks = 100)
    public static void channeledWindsNeedsWindAndItsOwner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = survivor(helper);
        ServerPlayer builder = survivor(helper);
        CloudPlatformEntity cloud = cloud(helper, owner.getUUID());
        allow(helper, owner.getUUID(), builder, Access.BUILD);
        BlockPos winds = cloud.anchor();
        level.setBlockAndUpdate(winds, SliBlocks.CHANNELED_WINDS.get().defaultBlockState());
        use(builder, winds, ItemStack.EMPTY);
        helper.assertFalse(builder.containerMenu instanceof ChanneledWindsMenu, "a builder opened the owner's screen");
        use(owner, winds, ItemStack.EMPTY);
        helper.assertTrue(owner.containerMenu instanceof ChanneledWindsMenu, "the owner could not open the screen");
        owner.closeContainer();
        helper.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertFalse(level.getBlockState(winds).getValue(ChanneledWindsBlock.RUNNING), "runs without wind");
                    CondenserGameTests.transformer(level, winds.east());
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(winds).getValue(ChanneledWindsBlock.RUNNING), "does not run with wind");
                    helper.assertValueEqual(WindNetworks.network(level, winds).used(), 1, "wind used");
                    level.removeBlock(winds.east(), false);
                    level.removeBlock(winds, false);
                    cloud.discard();
                })
                .thenSucceed();
    }
}
