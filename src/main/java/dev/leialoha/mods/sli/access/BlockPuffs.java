package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class BlockPuffs {
    public static final int GONE_TICKS = 20;
    private static final double SIDE = 0.05;
    private static final double AHEAD = 0.6;
    private static final double MAX_AHEAD = 5.0;
    private static final int PUFF = 10;
    private static final Map<UUID, Gone> GONE = new HashMap<>();

    private BlockPuffs() {
    }

    private static final class Gone {
        final ResourceKey<Level> dimension;
        final Map<BlockPos, Integer> blocks = new HashMap<>();

        Gone(ResourceKey<Level> dimension) {
            this.dimension = dimension;
        }
    }

    public static boolean isGoneFor(ServerPlayer player, BlockPos pos) {
        Gone gone = GONE.get(player.getUUID());
        return gone != null && gone.blocks.containsKey(pos);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Gone gone = GONE.get(player.getUUID());
        if (gone != null && !gone.dimension.equals(player.level().dimension())) {
            GONE.remove(player.getUUID());
            gone = null;
        }
        if (gone != null) {
            formBack(player, gone);
        }
        if (CloudAccess.isStrangerAround(player)) {
            puffAhead(player);
        }
    }

    private static void puffAhead(ServerPlayer player) {
        ServerLevel level = player.level();
        AABB body = player.getBoundingBox();
        double ahead = Math.clamp(-player.getKnownMovement().y * 2.0, AHEAD, MAX_AHEAD);
        AABB path = new AABB(body.minX - SIDE, body.minY - ahead, body.minZ - SIDE, body.maxX + SIDE, body.maxY, body.maxZ + SIDE);
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(path.getMinPosition()), BlockPos.containing(path.getMaxPosition()))) {
            if (!level.isLoaded(at)) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            VoxelShape shape = state.getCollisionShape(level, at);
            if (shape.isEmpty() || !CloudAccess.fallsThrough(player, at, shape)) {
                continue;
            }
            BlockPos pos = at.immutable();
            Gone gone = GONE.computeIfAbsent(player.getUUID(), key -> new Gone(level.dimension()));
            if (gone.blocks.put(pos, player.tickCount + GONE_TICKS) == null) {
                player.connection.send(new ClientboundBlockUpdatePacket(pos, Blocks.AIR.defaultBlockState()));
                puff(level, pos);
            }
        }
    }

    private static void formBack(ServerPlayer player, Gone gone) {
        ServerLevel level = player.level();
        AABB body = player.getBoundingBox();
        Iterator<Map.Entry<BlockPos, Integer>> blocks = gone.blocks.entrySet().iterator();
        while (blocks.hasNext()) {
            Map.Entry<BlockPos, Integer> entry = blocks.next();
            BlockPos pos = entry.getKey();
            if (player.tickCount < entry.getValue() || body.intersects(new AABB(pos))) {
                continue;
            }
            blocks.remove();
            if (!level.isLoaded(pos)) {
                continue;
            }
            player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity != null && blockEntity.getUpdatePacket() != null) {
                player.connection.send(blockEntity.getUpdatePacket());
            }
            puff(level, pos);
        }
        if (gone.blocks.isEmpty()) {
            GONE.remove(player.getUUID());
        }
    }

    private static void puff(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, PUFF, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, pos, SoundEvents.BREEZE_LAND, SoundSource.BLOCKS, 0.3F, 1.4F);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        GONE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        GONE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        GONE.clear();
    }
}
