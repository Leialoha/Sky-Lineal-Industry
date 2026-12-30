package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.condenser.CloudCondenserBlockEntity;
import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.hook.Harness;
import dev.leialoha.mods.sli.hook.SkyHookBlock;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import dev.leialoha.mods.sli.machine.SkyMachineBlock;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.wind.BreezeTransformerBlockEntity;
import dev.leialoha.mods.sli.wind.BreezeTransformerItem;
import dev.leialoha.mods.sli.wind.WindNetworks;
import dev.silentsean.mod.testkit.GameTestCase;
import dev.silentsean.mod.testkit.GameTests;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

@GameTests(SkyLinealIndustry.MOD_ID)
public final class WindGameTests {
    private static final Vec3 WIDE_CLOUD = new Vec3(48.0, 6.75, 48.0);
    private static final CloudLayout SINGLE = new CloudLayout(List.of(new CloudLayout.Cell(0, 0)));

    private WindGameTests() {
    }

    private static ServerPlayer survivor(GameTestHelper helper, Vec3 relative) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(relative);
        player.setPos(at.x, at.y, at.z);
        return player;
    }

    private static Breeze breeze(GameTestHelper helper, BlockPos pos) {
        Breeze breeze = EntityTypes.BREEZE.create(helper.getLevel(), new EntitySpawnRequest(EntitySpawnReason.COMMAND, true));
        breeze.setNoAi(true);
        breeze.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(pos)));
        helper.getLevel().addFreshEntity(breeze);
        return breeze;
    }

    private static ItemStack expansion() {
        return new ItemStack(SliItems.CLOUD_EXPANSION.get());
    }

    private static void assertSupply(GameTestHelper helper, BlockPos pos, WindNetworks.Supply supply) {
        helper.assertValueEqual(WindNetworks.supply(helper.getLevel(), pos), supply, "wind at " + helper.relativePos(pos));
    }

    @GameTestCase(template = "testkit/floor_9x8x9")
    public static void catchesBreezes(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(4.5, 2.0, 1.5));
        ItemStack empties = BreezeTransformerItem.stack(false);
        empties.setCount(2);
        player.setItemInHand(InteractionHand.MAIN_HAND, empties);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 2, 4));
        LivingEntity first = breeze(helper, new BlockPos(4, 2, 4));
        LivingEntity second = breeze(helper, new BlockPos(6, 2, 4));
        LivingEntity third = breeze(helper, new BlockPos(6, 2, 6));
        player.interactOn(pig, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertFalse(pig.isRemoved(), "a pig was caught");
        player.interactOn(first, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(first.isRemoved(), "the first Breeze was not caught");
        ItemStack hand = player.getItemInHand(InteractionHand.MAIN_HAND);
        helper.assertTrue(hand.getCount() == 1 && !BreezeTransformerItem.filled(hand), "catching from a stack did not use one empty: " + hand);
        helper.assertTrue(player.getInventory().contains(BreezeTransformerItem::filled), "the caught Breeze is not in the inventory");
        player.interactOn(second, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(second.isRemoved(), "the second Breeze was not caught");
        helper.assertTrue(BreezeTransformerItem.filled(player.getItemInHand(InteractionHand.MAIN_HAND)), "the last empty did not become a filled one in the hand");
        player.interactOn(third, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertFalse(third.isRemoved(), "a filled Transformer caught another Breeze");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9")
    public static void keepsItsBreeze(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, new Vec3(1.5, 2.0, 1.5));
        BlockPos floor = helper.absolutePos(new BlockPos(4, 1, 4));
        for (boolean filled : new boolean[] {true, false}) {
            ItemStack stack = BreezeTransformerItem.stack(filled);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0.0, 0.5, 0.0), Direction.UP, floor, false)));
            BlockState state = level.getBlockState(floor.above());
            helper.assertTrue(state.is(SliBlocks.BREEZE_TRANSFORMER.get()), "the Transformer was not placed");
            helper.assertValueEqual(state.getValue(SkyMachineBlock.RUNNING), filled, "Breeze after placing");
            level.destroyBlock(floor.above(), true);
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(floor.above()).inflate(1.0));
            helper.assertValueEqual(drops.size(), 1, "drops");
            helper.assertTrue(ItemStack.isSameItemSameComponents(drops.get(0).getItem(), BreezeTransformerItem.stack(filled)), "the wrong Transformer dropped: " + drops.get(0).getItem());
            drops.get(0).discard();
        }
        BlockState filled = SliBlocks.BREEZE_TRANSFORMER.get().defaultBlockState().setValue(SkyMachineBlock.RUNNING, true);
        Islands.dropAsItem(level, new SavedIsland.Entry(BlockPos.ZERO, filled, null), floor.above());
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(floor.above()).inflate(1.0)).stream().anyMatch(item -> BreezeTransformerItem.filled(item.getItem())),
                "a stored Transformer dropped without its Breeze");
        helper.succeed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.wind_shortage", timeoutTicks = 200, skyAccess = true)
    public static void nearestRunFirst(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(2, 2, 4));
        for (int i = 1; i <= 4; i++) {
            CondenserGameTests.windless(level, source.east(i), expansion(), expansion());
        }
        level.setBlockAndUpdate(source, SliBlocks.BREEZE_TRANSFORMER.get().defaultBlockState());
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    assertSupply(helper, source.east(1), WindNetworks.Supply.SHORT);
                    level.removeBlock(source, false);
                    CondenserGameTests.transformer(level, source);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(WindNetworks.network(level, source).made(), 8, "wind from one Transformer");
                    helper.assertValueEqual(WindNetworks.network(level, source).used(), 8, "wind used");
                    for (int i = 1; i <= 4; i++) {
                        assertSupply(helper, source.east(i), i <= 2 ? WindNetworks.Supply.POWERED : WindNetworks.Supply.SHORT);
                        helper.assertValueEqual(level.getBlockState(source.east(i)).getValue(SkyMachineBlock.RUNNING), i <= 2, "running at " + i);
                    }
                    CondenserGameTests.transformer(level, source.east(5));
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    for (int i = 1; i <= 4; i++) {
                        assertSupply(helper, source.east(i), WindNetworks.Supply.POWERED);
                    }
                })
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", batch = "sli.wind_cable", timeoutTicks = 200, skyAccess = true)
    public static void travelsAlongCables(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(1, 2, 4));
        BlockPos near = source.east();
        BlockPos far = source.east(5);
        BlockPos condenser = source.east(6);
        CondenserGameTests.transformer(level, source);
        CondenserGameTests.windless(level, condenser);
        BlockState iron = SliBlocks.IRON_SKY_HOOK.get().defaultBlockState();
        level.setBlockAndUpdate(near, iron.setValue(SkyHookBlock.SUPPORT, Direction.WEST));
        level.setBlockAndUpdate(far, iron.setValue(SkyHookBlock.SUPPORT, Direction.EAST));
        ServerPlayer player = survivor(helper, new Vec3(4.5, 2.0, 2.5));
        ItemStack harness = new ItemStack(SliItems.HARNESS.get());
        harness.set(SliData.ROPES.get(), Harness.MAX_ROPES);
        player.setItemSlot(EquipmentSlot.CHEST, harness);
        ItemStack boots = new ItemStack(SliItems.CLOUD_BOOTS.get());
        player.setItemSlot(EquipmentSlot.FEET, boots);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> assertSupply(helper, condenser, WindNetworks.Supply.SHORT))
                .thenExecute(() -> helper.assertValueEqual(SkyHooks.link(level, near, far), SkyHooks.Link.LINKED, "link between the hooks"))
                .thenIdle(2)
                .thenExecute(() -> {
                    assertSupply(helper, condenser, WindNetworks.Supply.POWERED);
                    SkyHooks.use(player, far);
                    helper.assertTrue(SkyHooks.clipped(player), "the player did not clip on");
                })
                .thenWaitUntil(() -> helper.assertTrue(CloudBoots.charge(player.getItemBySlot(EquipmentSlot.FEET)) > 0, "the boots did not charge from the cable"))
                .thenExecute(() -> {
                    SkyHooks.unclip(player);
                    level.setBlockAndUpdate(source.east(3), Blocks.STONE.defaultBlockState());
                })
                .thenWaitUntil(() -> assertSupply(helper, condenser, WindNetworks.Supply.SHORT))
                .thenSucceed();
    }

    @GameTestCase(template = "testkit/floor_9x8x9", timeoutTicks = 400)
    public static void chargesBootsInSlot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(4, 2, 4));
        CondenserGameTests.transformer(level, source);
        BreezeTransformerBlockEntity transformer = (BreezeTransformerBlockEntity) level.getBlockEntity(source);
        helper.assertFalse(transformer.canPlaceItem(0, expansion()), "the boots slot takes other items");
        ItemStack boots = new ItemStack(SliItems.CLOUD_BOOTS.get());
        helper.assertTrue(transformer.canPlaceItem(0, boots), "the boots slot refuses boots");
        transformer.setItem(0, boots);
        helper.succeedWhen(() -> helper.assertValueEqual(CloudBoots.charge(transformer.getItem(0)), CloudBoots.MAX_CHARGE, "boots charge"));
    }

    @GameTestCase(template = "testkit/empty_5x6x5", batch = "sli.wind_boots_spend", timeoutTicks = 200, skyAccess = true)
    public static void chargeBeforeDurability(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, new Vec3(2.5, 2.0, 2.5));
        ItemStack boots = new ItemStack(SliItems.CLOUD_BOOTS.get());
        CloudBoots.addCharge(boots, CloudBoots.LAUNCH_CHARGE + CloudBoots.SAVE_CHARGE);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        CloudBoots.fellFromTheClouds(player);
        player.causeFallDamage(40.0, 1.0F, level.damageSources().fall());
        helper.assertValueEqual(CloudBoots.charge(boots), CloudBoots.LAUNCH_CHARGE, "charge after a saved fall");
        CloudBoots.fellFromTheClouds(player);
        player.causeFallDamage(40.0, 1.0F, level.damageSources().fall());
        helper.assertValueEqual(CloudBoots.charge(boots), CloudBoots.LAUNCH_CHARGE, "charge after a fall it could not cover");
        int worn = CloudBoots.saveCost(boots);
        helper.assertValueEqual(boots.getDamageValue(), worn, "durability after a fall the charge could not cover");
        CloudBoots.chargeStart(player);
        helper.startSequence()
                .thenIdle(CloudBoots.CHARGE_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(CloudBoots.chargeRelease(player), "the launch was refused");
                    helper.assertValueEqual(CloudBoots.charge(boots), 0, "charge after a launch");
                    helper.assertValueEqual(boots.getDamageValue(), worn, "durability after a charged launch");
                    level.getServer().getPlayerList().remove(player);
                })
                .thenSucceed();
    }

    private static CloudPlatformEntity grown(GameTestHelper helper, UUID owner) {
        Vec3 at = helper.absoluteVec(WIDE_CLOUD);
        CloudPlatformEntity platform = CloudPlatforms.spawn(helper.getLevel(), owner, SINGLE, at.x, at.y, at.z);
        CondenserGameTests.windless(helper.getLevel(), platform.anchor(), new ItemStack(SliItems.CLOUD_DENSITY.get()));
        CondenserGameTests.transformer(helper.getLevel(), platform.anchor().south());
        return platform;
    }

    private static void assertHeld(GameTestHelper helper, CloudPlatformEntity platform, BlockPos stone) {
        helper.assertFalse(platform.isRemoved(), "the cloud is gone");
        helper.assertValueEqual(platform.grown(), CloudCondensers.CELLS_PER_TIER, "growth without wind");
        helper.assertValueEqual(platform.densityAt(new CloudLayout.Cell(0, 0)), 1, "density without wind");
        helper.assertTrue(helper.getLevel().getBlockState(stone).is(Blocks.STONE), "stone on a grown cell fell");
    }

    private static BlockPos stoneSpot(CloudPlatformEntity platform) {
        CloudLayout.Cell cell = CloudCondensers.sequence(platform).get(CloudCondensers.CELLS_PER_TIER - 1);
        return platform.anchor().offset(cell.x() * 2, 0, cell.z() * 2);
    }

    @GameTestCase(template = "wide_sky", batch = "sli.wind_packs_away", timeoutTicks = 1200, skyAccess = true)
    public static void packsAwayWithoutWind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity platform = grown(helper, owner);
        BlockPos anchor = platform.anchor();
        BlockPos stone = stoneSpot(platform);
        CloudPlatforms.Outcome[] placed = new CloudPlatforms.Outcome[1];
        AABB around = new AABB(anchor).inflate(40.0);
        ServerPlayer visitor = survivor(helper, new Vec3(48.5, 9.0, 48.5));
        visitor.setNoGravity(true);
        ServerPlayer stranger = survivor(helper, new Vec3(1.0, 1.0, 1.0));
        stranger.setNoGravity(true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(((CloudCondenserBlockEntity) level.getBlockEntity(anchor)).running(), "the condenser never started"))
                .thenExecute(() -> platform.restoreGrowth(1000))
                .thenIdle(45)
                .thenExecute(() -> {
                    level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(anchor.south(), Blocks.AIR.defaultBlockState());
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    assertHeld(helper, platform, stone);
                    helper.assertFalse(((CloudCondenserBlockEntity) level.getBlockEntity(anchor)).running(), "the condenser runs without wind");
                    helper.assertTrue(platform.windlessTicks() < CloudPlatformEntity.OUTAGE_TICKS, "the countdown did not start");
                    helper.assertTrue(platform.showsCountdownTo(visitor), "a player on the cloud does not see the countdown");
                    helper.assertFalse(platform.showsCountdownTo(stranger), "a player away from the cloud sees the countdown");
                    int seconds = platform.countdownSeconds();
                    helper.assertTrue(seconds > 0 && seconds < 60, "seconds left: " + seconds);
                    helper.assertValueEqual(CloudCondensers.countdownSeconds(level, anchor), seconds, "seconds shown by the condenser");
                    platform.allowWithoutWind(20);
                })
                .thenWaitUntil(() -> helper.assertTrue(platform.isRemoved() && !IslandJobs.busy(owner), "the cloud did not pack itself away"))
                .thenExecute(() -> {
                    helper.assertTrue(Islands.hasSaved(level.getServer(), owner), "the cloud was not stored");
                    helper.assertFalse(platform.showsCountdownTo(visitor), "the countdown outlived the cloud");
                    helper.assertTrue(visitor.hasEffect(MobEffects.SLOW_FALLING), "a player on the cloud got no Slow Falling");
                    helper.assertFalse(stranger.hasEffect(MobEffects.SLOW_FALLING), "a player away from the cloud got Slow Falling");
                    helper.assertTrue(level.getBlockState(stone).isAir() && level.getBlockState(anchor).isAir(), "blocks were left behind");
                    helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, around).isEmpty(), "blocks dropped as items");
                    Vec3 at = helper.absoluteVec(WIDE_CLOUD);
                    placed[0] = CloudPlatforms.place(level, owner, SINGLE, at.x, at.y, at.z);
                    helper.assertTrue(placed[0].succeeded(), "placing the cloud was refused: " + placed[0]);
                })
                .thenWaitUntil(() -> helper.assertFalse(IslandJobs.busy(owner), "the build has not finished"))
                .thenIdle(100)
                .thenExecute(() -> {
                    CloudPlatformEntity again = placed[0].platform();
                    assertHeld(helper, again, stone);
                    helper.assertTrue(again.windlessTicks() > CloudPlatformEntity.OUTAGE_TICKS && again.windlessTicks() < CloudPlatformEntity.RETURN_TICKS,
                            "time to fix the cloud: " + again.windlessTicks());
                    CondenserGameTests.transformer(level, anchor.south());
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    assertHeld(helper, placed[0].platform(), stone);
                    helper.assertValueEqual(placed[0].platform().windlessTicks(), CloudPlatformEntity.OUTAGE_TICKS, "the countdown once the wind is back");
                    helper.assertFalse(placed[0].platform().showsCountdownTo(visitor), "the countdown is still shown with wind");
                })
                .thenSucceed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.wind_countdown_blinks", timeoutTicks = 200, skyAccess = true)
    public static void countdownBlinks(GameTestHelper helper) {
        Vec3 at = helper.absoluteVec(WIDE_CLOUD);
        CloudPlatformEntity platform = CloudPlatforms.spawn(helper.getLevel(), UUID.randomUUID(), SINGLE, at.x, at.y, at.z);
        CondenserGameTests.windless(helper.getLevel(), platform.anchor());
        int[] white = new int[1];
        var sequence = helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> platform.restoreGrowth(5))
                .thenWaitUntil(() -> helper.assertTrue(platform.countdownSeconds() > 0, "the countdown did not start"));
        for (int i = 0; i < 40; i++) {
            sequence.thenIdle(1).thenExecute(() -> white[0] += platform.blinking() ? 1 : 0);
        }
        sequence.thenExecute(() -> {
            helper.assertValueEqual(white[0], 10, "white ticks in two seconds");
            platform.discard();
        }).thenSucceed();
    }

    @GameTestCase(template = "testkit/empty_5x6x5")
    public static void explosionsCanDestroyDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Block block : List.of(SliBlocks.BREEZE_TRANSFORMER.get(), SliBlocks.CLOUD_CONDENSER.get(), SliBlocks.COPPER_SKY_HOOK.get(),
                SliBlocks.IRON_SKY_HOOK.get(), SliBlocks.DIAMOND_SKY_HOOK.get())) {
            LootParams.Builder mined = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).withParameter(LootContextParams.TOOL, ItemStack.EMPTY);
            helper.assertValueEqual(block.defaultBlockState().getDrops(mined).size(), 1, "drops from mining " + block);
            int survived = 0;
            for (int i = 0; i < 200; i++) {
                LootParams.Builder blown = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                        .withParameter(LootContextParams.TOOL, ItemStack.EMPTY).withParameter(LootContextParams.EXPLOSION_RADIUS, 4.0F);
                survived += block.defaultBlockState().getDrops(blown).size();
            }
            helper.assertTrue(survived > 10 && survived < 110, survived + " of 200 drops survived an explosion: " + block);
        }
        helper.succeed();
    }

    @GameTestCase(template = "wide_sky", batch = "sli.wind_cannot_pack", timeoutTicks = 600, skyAccess = true)
    public static void staysWhenItCannotPack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        CloudPlatformEntity platform = grown(helper, owner);
        BlockPos anchor = platform.anchor();
        BlockPos stone = stoneSpot(platform);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(((CloudCondenserBlockEntity) level.getBlockEntity(anchor)).running(), "the condenser never started"))
                .thenExecute(() -> platform.restoreGrowth(1000))
                .thenIdle(45)
                .thenExecute(() -> {
                    level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(anchor.south(), Blocks.AIR.defaultBlockState());
                    try {
                        Islands.save(level.getServer(), owner, new SavedIsland(SINGLE, List.of()));
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    }
                    platform.allowWithoutWind(20);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    assertHeld(helper, platform, stone);
                    try {
                        Islands.forget(level.getServer(), owner);
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    }
                })
                .thenSucceed();
    }
}
