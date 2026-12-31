package dev.leialoha.mods.sli.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.sky.CloudHomes;
import dev.leialoha.mods.sli.sky.CloudMoves;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class CloudsGameTests {
    static final CloudLayout NINE = new CloudLayout(List.of(
            new CloudLayout.Cell(0, 0), new CloudLayout.Cell(1, 0), new CloudLayout.Cell(2, 0),
            new CloudLayout.Cell(0, 1), new CloudLayout.Cell(1, 1), new CloudLayout.Cell(2, 1),
            new CloudLayout.Cell(0, 2), new CloudLayout.Cell(1, 2), new CloudLayout.Cell(2, 2)));

    private static final long LOADING_MILLIS = 10L;
    private static final double FAR = 1000.0;

    private CloudsGameTests() {
    }

    private static ServerLevel clouds(GameTestHelper helper) {
        ServerLevel clouds = CloudsDimension.get(helper.getLevel().getServer());
        helper.assertTrue(clouds != null, "the clouds dimension does not exist");
        return clouds;
    }

    private static CloudPlatformEntity spawn(GameTestHelper helper, ServerLevel level, UUID owner) {
        Vec3 at = helper.absoluteVec(new Vec3(12.0, 8.0 - CloudLayout.THICKNESS, 12.0));
        return CloudPlatforms.spawn(level, owner, NINE, at.x, at.y, at.z);
    }

    private static Optional<CloudPlatformEntity> find(ServerLevel level, UUID owner) {
        return CloudPlatforms.all(level).stream().filter(cloud -> !cloud.isRemoved() && cloud.owner().filter(owner::equals).isPresent()).findFirst();
    }

    private static ServerPlayer survivor(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        return player;
    }

    static void machines(ServerLevel level, BlockPos anchor, int transformers) {
        level.setBlockAndUpdate(anchor, SliBlocks.CHANNELED_WINDS.get().defaultBlockState());
        for (int i = 1; i <= transformers; i++) {
            CondenserGameTests.transformer(level, anchor.east(i));
        }
    }

    static void patient(GameTestHelper helper, boolean ready, String message) {
        if (!ready) {
            try {
                Thread.sleep(LOADING_MILLIS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
        helper.assertTrue(ready, message);
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, java.util.Set.of(), 0.0F, 0.0F, true);
    }

    private static void clear(ServerLevel level, BlockPos anchor) {
        for (BlockPos pos : BlockPos.betweenClosed(anchor, anchor.offset(5, 3, 5))) {
            level.removeBlock(pos, false);
        }
    }

    private static String key(net.minecraft.network.chat.Component message) {
        return message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents contents ? contents.getKey() : "";
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.clouds_move", timeoutTicks = 800, skyAccess = true)
    public static void cloudMovesThereAndBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = clouds(helper);
        ServerPlayer owner = survivor(helper);
        ServerPlayer visitor = survivor(helper);
        ServerPlayer stranger = survivor(helper);
        UUID id = owner.getUUID();
        CloudAccess.set(level.getServer(), id, new Guest(visitor.getUUID(), "guest", Access.VISIT));
        CloudPlatformEntity cloud = spawn(helper, level, id);
        BlockPos anchor = cloud.anchor();
        machines(level, anchor, 1);
        BlockPos chest = anchor.offset(4, 0, 4);
        BlockPos torch = anchor.offset(0, 1, 4);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(3, new ItemStack(Items.DIAMOND, 5));
        level.setBlockAndUpdate(torch.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(torch, Blocks.TORCH.defaultBlockState());
        Vec3 stand = new Vec3(anchor.getX() + 3.5, anchor.getY(), anchor.getZ() + 3.5);
        List.of(owner, visitor, stranger).forEach(player -> player.setPos(stand));
        helper.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertValueEqual(key(CloudMoves.start(owner, anchor)), "sli.move.no_wind", "refusal with 7 spare wind");
                    machines(level, anchor, 2);
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertValueEqual(key(CloudMoves.start(owner, anchor)), "", "refusal with 15 spare wind");
                    helper.assertValueEqual(CloudMoves.secondsLeft(id), 10, "seconds left");
                })
                .thenWaitUntil(() -> patient(helper, find(clouds, id).isPresent(), "the cloud did not arrive, countdown at " + CloudMoves.secondsLeft(id)))
                .thenExecute(() -> {
                    CloudPlatformEntity moved = find(clouds, id).orElseThrow();
                    helper.assertValueEqual(moved.anchor(), anchor, "anchor");
                    helper.assertValueEqual(moved.rootLayout(), NINE, "layout");
                    helper.assertTrue(moved.guard().accessOf(visitor.getUUID()) == Access.VISIT, "the guests were lost");
                    helper.assertTrue(find(level, id).isEmpty(), "the old cloud is still there");
                    helper.assertTrue(level.getBlockState(chest).isAir() && level.getBlockState(torch).isAir(), "blocks stayed behind");
                    helper.assertTrue(clouds.getBlockState(torch).is(Blocks.TORCH), "the torch did not arrive");
                    helper.assertTrue(clouds.getBlockEntity(chest) instanceof ChestBlockEntity kept && kept.getItem(3).is(Items.DIAMOND) && kept.getItem(3).getCount() == 5, "the chest lost its items");
                    helper.assertTrue(owner.level() == clouds && visitor.level() == clouds, "a rider stayed behind");
                    helper.assertTrue(owner.position().distanceTo(stand) < 0.01, "the owner moved on the cloud: " + owner.position());
                    helper.assertTrue(stranger.level() == level, "a stranger came along");
                    helper.assertValueEqual(CloudHomes.get(level.getServer()).find(id), Optional.of(new CloudHomes.Home(CloudsDimension.LEVEL, anchor)), "remembered place");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(clouds.getBlockState(torch).is(Blocks.TORCH) && clouds.getBlockState(chest).is(Blocks.CHEST), "blocks fell after arriving");
                    helper.assertValueEqual(key(CloudMoves.start(owner, anchor)), "", "refusal on the way back");
                })
                .thenWaitUntil(() -> patient(helper, find(level, id).isPresent(), "the cloud did not come back"))
                .thenExecute(() -> {
                    helper.assertTrue(find(clouds, id).isEmpty(), "a cloud stayed in the clouds");
                    helper.assertTrue(level.getBlockEntity(chest) instanceof ChestBlockEntity kept && kept.getItem(3).getCount() == 5, "the chest came back without its items");
                    helper.assertTrue(clouds.getBlockState(chest).isAir(), "the chest was copied");
                    helper.assertTrue(owner.level() == level && visitor.level() == level, "a rider did not come back");
                    helper.assertValueEqual(CloudHomes.get(level.getServer()).find(id), Optional.of(new CloudHomes.Home(level.dimension(), anchor)), "remembered place after coming back");
                    clear(level, anchor);
                    find(level, id).ifPresent(CloudPlatformEntity::discard);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.clouds_move", timeoutTicks = 500, skyAccess = true)
    public static void moveKeepsGrowthAndDensity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = clouds(helper);
        ServerPlayer owner = survivor(helper);
        UUID id = owner.getUUID();
        CloudPlatformEntity cloud = spawn(helper, level, id);
        BlockPos anchor = cloud.anchor();
        machines(level, anchor, 4);
        CondenserGameTests.windless(level, anchor.south(), new ItemStack(SliItems.CLOUD_EXPANSION.get()), new ItemStack(SliItems.CLOUD_DENSITY.get()));
        cloud.restoreGrowth(4);
        cloud.restoreDensity(1);
        owner.setPos(anchor.getX() + 3.5, anchor.getY(), anchor.getZ() + 3.5);
        int[] grown = new int[2];
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> helper.assertValueEqual(key(CloudMoves.start(owner, anchor)), "", "refusal"))
                .thenWaitUntil(() -> {
                    if (!cloud.isRemoved()) {
                        grown[0] = cloud.grown();
                        grown[1] = cloud.familyDensity();
                    }
                    patient(helper, find(clouds, id).isPresent(), "the cloud did not arrive, countdown at " + CloudMoves.secondsLeft(id));
                })
                .thenExecute(() -> {
                    CloudPlatformEntity moved = find(clouds, id).orElseThrow();
                    helper.assertTrue(grown[0] >= 4 && grown[1] >= 1, "the cloud never grew: " + grown[0] + ", " + grown[1]);
                    helper.assertTrue(moved.grown() >= grown[0] && moved.grown() <= grown[0] + 1, "growth " + moved.grown() + " instead of " + grown[0]);
                    helper.assertValueEqual(moved.familyDensity(), grown[1], "density");
                    helper.assertTrue(moved.layout().cells().size() >= NINE.cells().size() + 4, "the grown cells are missing");
                    clear(clouds, anchor);
                    moved.discard();
                    leave(helper, owner);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.clouds_move", timeoutTicks = 500, skyAccess = true)
    public static void moveStopsWhenItCannotHappen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = clouds(helper);
        ServerPlayer owner = survivor(helper);
        UUID id = owner.getUUID();
        CloudPlatformEntity cloud = spawn(helper, level, id);
        BlockPos anchor = cloud.anchor();
        BlockPos stone = anchor.offset(1, 0, 0);
        machines(level, anchor, 2);
        owner.setPos(anchor.getX() + 3.5, anchor.getY(), anchor.getZ() + 3.5);
        helper.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    CloudMoves.start(owner, anchor);
                    CloudMoves.cancel(id);
                    helper.assertValueEqual(CloudMoves.secondsLeft(id), 0, "seconds left after cancelling");
                    helper.assertValueEqual(key(CloudMoves.start(owner, anchor)), "", "refusal after cancelling");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(CloudMoves.secondsLeft(id) > 0, "the countdown stopped by itself");
                    level.removeBlock(anchor.east(2), false);
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertValueEqual(CloudMoves.secondsLeft(id), 0, "seconds left without wind");
                    CondenserGameTests.transformer(level, anchor.east(2));
                    clouds.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
                })
                .thenIdle(25)
                .thenExecute(() -> CloudMoves.start(owner, anchor))
                .thenWaitUntil(() -> patient(helper, CloudMoves.secondsLeft(id) == 0, "the countdown went on with something in the way"))
                .thenExecute(() -> {
                    helper.assertTrue(!cloud.isRemoved() && find(clouds, id).isEmpty() && owner.level() == level, "the cloud moved into a block");
                    helper.assertTrue(level.getBlockState(anchor).is(SliBlocks.CHANNELED_WINDS.get()), "a refused move changed the island");
                    clouds.removeBlock(stone, false);
                    clear(level, anchor);
                    cloud.discard();
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.clouds_launch", timeoutTicks = 900, skyAccess = true)
    public static void launchReachesAnUnloadedCloud(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel clouds = clouds(helper);
        ServerPlayer owner = survivor(helper);
        UUID id = owner.getUUID();
        CloudPlatformEntity cloud = spawn(helper, clouds, id);
        BlockPos anchor = cloud.anchor();
        Vec3 start = helper.absoluteVec(new Vec3(3.5, 2.0, 3.5));
        owner.setPos(start);
        helper.startSequence()
                .thenWaitUntil(() -> patient(helper, find(clouds, id).isEmpty(), "the cloud stayed loaded"))
                .thenExecute(() -> {
                    helper.assertValueEqual(CloudHomes.get(level.getServer()).find(id), Optional.of(new CloudHomes.Home(CloudsDimension.LEVEL, anchor)), "remembered place of an unloaded cloud");
                    helper.assertTrue(CloudCreation.startWithoutBottle(owner), "the launch was refused");
                    helper.assertValueEqual(CloudCreation.mode(id), Optional.of(CloudCreation.Mode.TRAVEL), "launch");
                })
                .thenWaitUntil(() -> {
                    if (owner.level() == level) {
                        owner.setPos(owner.getX(), owner.getY() + 1.0, owner.getZ());
                    }
                    helper.assertTrue(owner.level() == clouds, "the launch did not reach the clouds: " + owner.getY());
                })
                .thenExecute(() -> {
                    helper.assertTrue(owner.getY() > anchor.getY() + 8.0, "the player arrived too low");
                    helper.assertTrue(cloud.anchor().distManhattan(owner.blockPosition()) < 24, "the player arrived away from the cloud");
                    helper.assertTrue(owner.hasEffect(MobEffects.SLOW_FALLING), "the player falls fast");
                    helper.assertTrue(find(level, id).isEmpty(), "the launch made a second cloud");
                })
                .thenWaitUntil(() -> patient(helper, find(clouds, id).isPresent(), "the cloud did not load again"))
                .thenExecute(() -> {
                    helper.assertValueEqual(find(clouds, id).orElseThrow().rootLayout(), NINE, "layout after loading");
                    owner.setPos(anchor.getX() + 1.0, anchor.getY(), anchor.getZ() + 1.0);
                    owner.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.mode(id).isEmpty(), "the trip did not end on the cloud"))
                .thenExecute(() -> {
                    helper.assertFalse(owner.hasEffect(MobEffects.SLOW_FALLING), "Slow Falling stayed after landing");
                    find(clouds, id).ifPresent(CloudPlatformEntity::discard);
                    helper.assertTrue(CloudHomes.get(level.getServer()).find(id).isEmpty(), "a removed cloud is still remembered");
                    helper.assertFalse(CloudCreation.startWithoutBottle(owner), "a new cloud can start in the clouds");
                    leave(helper, owner);
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_32x16x32", batch = "sli.clouds_far_launch", timeoutTicks = 1200, skyAccess = true)
    public static void launchReachesAFarOverworldCloud(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = survivor(helper);
        UUID id = owner.getUUID();
        Vec3 start = helper.absoluteVec(new Vec3(3.5, 2.0, 3.5));
        BlockPos far = BlockPos.containing(start.x + FAR, 220.0, start.z + FAR);
        level.getChunkAt(far);
        CloudPlatformEntity cloud = CloudPlatforms.spawn(level, id, NINE, far.getX(), far.getY(), far.getZ());
        BlockPos anchor = cloud.anchor();
        UUID entity = cloud.getUUID();
        CloudHomes.Home home = new CloudHomes.Home(level.dimension(), anchor);
        owner.setPos(start);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(CloudCreation.startWithoutBottle(owner), "the launch towards a loaded cloud was refused");
                    helper.assertValueEqual(CloudCreation.mode(id), Optional.of(CloudCreation.Mode.TRAVEL), "launch towards a loaded cloud");
                })
                .thenWaitUntil(() -> rise(helper, owner, anchor))
                .thenExecute(() -> {
                    owner.setPos(anchor.getX() + 1.0, anchor.getY(), anchor.getZ() + 1.0);
                    owner.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.mode(id).isEmpty(), "the first trip did not end on the cloud"))
                .thenExecute(() -> owner.teleportTo(level, start.x, start.y, start.z, java.util.Set.of(), 0.0F, 0.0F, true))
                .thenWaitUntil(() -> patient(helper, find(level, id).isEmpty(), "the cloud stayed loaded"))
                .thenExecute(() -> {
                    helper.assertValueEqual(CloudHomes.get(level.getServer()).find(id), Optional.of(home), "remembered place of an unloaded cloud");
                    CloudPlatforms.Outcome outcome = CloudPlatforms.create(owner, 200, placed -> {
                    });
                    helper.assertValueEqual(outcome.problem(), CloudPlatforms.Problem.ELSEWHERE, "problem of creating a second cloud");
                    helper.assertTrue(CloudCreation.startWithoutBottle(owner), "the launch was refused");
                    helper.assertValueEqual(CloudCreation.mode(id), Optional.of(CloudCreation.Mode.TRAVEL), "launch towards an unloaded cloud");
                })
                .thenWaitUntil(() -> rise(helper, owner, anchor))
                .thenWaitUntil(() -> patient(helper, find(level, id).isPresent(), "the cloud did not load again"))
                .thenExecute(() -> {
                    helper.assertValueEqual(find(level, id).orElseThrow().getUUID(), entity, "cloud at the end of the launch");
                    owner.setPos(anchor.getX() + 1.0, anchor.getY(), anchor.getZ() + 1.0);
                    owner.setOnGround(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudCreation.mode(id).isEmpty(), "the trip did not end on the cloud"))
                .thenExecute(() -> {
                    find(level, id).ifPresent(CloudPlatformEntity::discard);
                    helper.assertTrue(CloudHomes.get(level.getServer()).find(id).isEmpty(), "a removed cloud is still remembered");
                    leave(helper, owner);
                })
                .thenSucceed();
    }

    private static void rise(GameTestHelper helper, ServerPlayer player, BlockPos anchor) {
        boolean arrived = Math.abs(player.getX() - anchor.getX()) < 24.0 && Math.abs(player.getZ() - anchor.getZ()) < 24.0;
        if (!arrived) {
            player.setPos(player.getX(), player.getY() + 1.0, player.getZ());
        }
        helper.assertTrue(arrived, "the launch did not reach the cloud: " + player.position());
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.clouds_fall", timeoutTicks = 100)
    public static void fallingOutLeadsToTheOverworld(GameTestHelper helper) {
        ServerLevel clouds = clouds(helper);
        ServerPlayer bare = survivor(helper);
        ServerPlayer booted = survivor(helper);
        ServerPlayer slow = survivor(helper);
        booted.setItemSlot(EquipmentSlot.FEET, new ItemStack(SliItems.CLOUD_BOOTS.get()));
        slow.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40));
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        for (ServerPlayer player : List.of(bare, booted, slow)) {
            player.teleportTo(clouds, at.x, clouds.getMinY() - 2.0, at.z, java.util.Set.of(), 0.0F, 0.0F, true);
        }
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (ServerPlayer player : List.of(bare, booted, slow)) {
                        helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "a player did not fall out");
                    }
                })
                .thenExecute(() -> {
                    ServerLevel overworld = helper.getLevel().getServer().overworld();
                    helper.assertTrue(bare.getY() > overworld.getMaxY() - 5.0, "fell out at " + bare.getY());
                    helper.assertTrue(Math.abs(bare.getX() - at.x) < 0.1 && Math.abs(bare.getZ() - at.z) < 0.1, "fell out somewhere else");
                    helper.assertTrue(slow.getEffect(MobEffects.SLOW_FALLING).getDuration() > 1000, "Slow Falling runs out on the way down");
                    helper.assertFalse(CommonHooks.onLivingFall(bare, 250.0, 1.0F).isCanceled(), "the fall is harmless without boots");
                    helper.assertTrue(CommonHooks.onLivingFall(booted, 250.0, 1.0F).isCanceled(), "Cloud Boots did not save the player");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void placesAreSaved(GameTestHelper helper) {
        UUID owner = UUID.randomUUID();
        CloudHomes homes = new CloudHomes();
        CloudHomes.Home home = new CloudHomes.Home(Level.OVERWORLD, new BlockPos(1, 200, -3));
        homes.record(owner, home);
        helper.assertTrue(homes.isDirty(), "the place would not be saved");
        CloudHomes again = CloudHomes.CODEC.parse(JsonOps.INSTANCE, CloudHomes.CODEC.encodeStart(JsonOps.INSTANCE, homes).getOrThrow()).getOrThrow();
        helper.assertValueEqual(again.find(owner), Optional.of(home), "place after saving and loading");
        CloudHomes older = CloudHomes.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"" + owner + "\":[1,200,-3]}")).getOrThrow();
        helper.assertValueEqual(older.find(owner), Optional.of(new CloudHomes.Home(CloudsDimension.LEVEL, new BlockPos(1, 200, -3))), "place saved by an older version");
        helper.succeed();
    }
}
