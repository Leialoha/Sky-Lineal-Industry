package dev.leialoha.mods.sli.visit;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.ChanneledWindsBlockEntity;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.CloudGuests;
import dev.leialoha.mods.sli.access.Guest;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliItems;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class Invites {
    public static final int VALID_TICKS = 20 * 30;
    private static final int LOAD_TIMEOUT = 20 * 10;
    private static final Map<Key, Invite> INVITES = new LinkedHashMap<>();

    private Invites() {
    }

    private record Key(UUID host, UUID guest) {
    }

    private static final class Invite {
        int ticks = VALID_TICKS;
        boolean accepted;
    }

    private enum Reach {
        READY,
        LOADING,
        GONE
    }

    public static boolean pending(UUID host, UUID guest) {
        return INVITES.containsKey(new Key(host, guest));
    }

    public static boolean invite(ServerPlayer host, ServerPlayer guest) {
        MinecraftServer server = host.level().getServer();
        Key key = new Key(host.getUUID(), guest.getUUID());
        if (INVITES.containsKey(key)) {
            return tell(host, "already_invited", guest.getDisplayName());
        }
        if (CloudLinks.get(server).running(server, key.host).isEmpty()) {
            return tell(host, "no_winds");
        }
        if (CloudAccess.ownerAt(guest.level(), guest.blockPosition()).filter(key.host::equals).isPresent()) {
            return tell(host, "already_there", guest.getDisplayName());
        }
        if (!hasRoom(server, key)) {
            return tell(host, "full", CloudGuests.MAX_GUESTS);
        }
        INVITES.put(key, new Invite());
        Component launch = Component.translatable("sli.wind_in_a_bottle.launch").withStyle(style -> style
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent.RunCommand("/" + SkyLinealIndustry.MOD_ID + " visit " + key.host))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("sli.wind_in_a_bottle.launch.tooltip"))));
        guest.sendSystemMessage(Component.translatable("sli.wind_in_a_bottle.invite", host.getDisplayName(), launch, VALID_TICKS / 20));
        guest.level().playSound(null, guest.getX(), guest.getY(), guest.getZ(), SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 0.7F, 1.3F);
        tell(host, "invited", guest.getDisplayName());
        return true;
    }

    public static boolean accept(ServerPlayer guest, UUID hostId) {
        Invite invite = INVITES.get(new Key(hostId, guest.getUUID()));
        ServerPlayer host = guest.level().getServer().getPlayerList().getPlayer(hostId);
        if (invite == null || host == null) {
            return tell(guest, "expired");
        }
        if (invite.accepted || !CloudCreation.canVisit(guest)) {
            return false;
        }
        if (bottle(host) == null) {
            return tell(guest, "no_bottle", host.getDisplayName());
        }
        invite.accepted = true;
        invite.ticks = LOAD_TIMEOUT;
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (Map.Entry<Key, Invite> entry : List.copyOf(INVITES.entrySet())) {
            tick(event.getServer(), entry.getKey(), entry.getValue());
        }
    }

    private static void tick(MinecraftServer server, Key key, Invite invite) {
        ServerPlayer host = server.getPlayerList().getPlayer(key.host);
        ServerPlayer guest = server.getPlayerList().getPlayer(key.guest);
        if (host == null || guest == null) {
            INVITES.remove(key);
            return;
        }
        invite.ticks--;
        if (!invite.accepted) {
            if (invite.ticks <= 0) {
                INVITES.remove(key);
                tell(host, "unanswered", guest.getDisplayName());
            }
            return;
        }
        CloudLinks.Link link = CloudLinks.get(server).running(server, key.host).orElse(null);
        Reach reach = link == null ? Reach.GONE : reach(server, key.host, link);
        if (reach == Reach.LOADING && invite.ticks > 0) {
            return;
        }
        INVITES.remove(key);
        if (reach != Reach.READY) {
            tell(guest, "unreachable", host.getDisplayName());
            tell(host, "no_winds");
        } else if (!hasRoom(server, key)) {
            tell(guest, "unreachable", host.getDisplayName());
            tell(host, "full", CloudGuests.MAX_GUESTS);
        } else if (CloudCreation.canVisit(guest)) {
            depart(server, host, guest, link);
        }
    }

    private static Reach reach(MinecraftServer server, UUID host, CloudLinks.Link link) {
        ServerLevel level = server.getLevel(link.dimension());
        if (level == null) {
            return Reach.GONE;
        }
        ChunkPos anchor = ChunkPos.containing(link.anchor());
        for (ChunkPos chunk : List.of(anchor, ChunkPos.containing(link.winds()))) {
            level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunk, 2);
            if (level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null) {
                return Reach.LOADING;
            }
        }
        if (!level.areEntitiesLoaded(anchor.pack())) {
            return Reach.LOADING;
        }
        boolean cloud = CloudPlatforms.all(level).stream()
                .anyMatch(platform -> !platform.isRemoved() && !platform.fading() && platform.owner().filter(host::equals).isPresent());
        if (!cloud) {
            return Reach.LOADING;
        }
        return level.getBlockEntity(link.winds()) instanceof ChanneledWindsBlockEntity winds && winds.running() ? Reach.READY : Reach.GONE;
    }

    private static void depart(MinecraftServer server, ServerPlayer host, ServerPlayer guest, CloudLinks.Link link) {
        ItemStack bottle = bottle(host);
        ServerLevel level = server.getLevel(link.dimension());
        if (bottle == null || level == null) {
            tell(guest, "no_bottle", host.getDisplayName());
            return;
        }
        bottle.consume(1, host);
        if (CloudGuests.get(server).guard(host.getUUID()).accessOf(guest.getUUID()) == Access.NONE) {
            CloudAccess.set(server, host.getUUID(), new Guest(guest.getUUID(), guest.getGameProfile().name(), Access.VISIT));
        }
        Visits.begin(guest, host.getUUID());
        CloudCreation.visit(guest, host.getUUID(), level, link.anchor());
        tell(host, "on_the_way", guest.getDisplayName());
    }

    private static boolean hasRoom(MinecraftServer server, Key key) {
        List<Guest> guests = CloudGuests.get(server).list(key.host);
        return guests.size() < CloudGuests.MAX_GUESTS || guests.stream().anyMatch(guest -> guest.id().equals(key.guest));
    }

    private static @Nullable ItemStack bottle(ServerPlayer host) {
        Inventory inventory = host.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(SliItems.WIND_IN_A_BOTTLE.get())) {
                return inventory.getItem(slot);
            }
        }
        return null;
    }

    private static boolean tell(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("sli.wind_in_a_bottle." + key, args));
        return false;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        INVITES.clear();
    }
}
