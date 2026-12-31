package dev.leialoha.mods.sli.web;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.CloudGuests;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.visit.CloudLinks;
import dev.leialoha.mods.sli.visit.Visit;
import dev.leialoha.mods.sli.visit.Visits;
import dev.leialoha.mods.sli.wind.WindNetworks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class Web {
    public static final int MAX_STRANDS = 24;
    public static final int TRIP_WIND = 4;
    private static final int UPDATE_TICKS = 10;
    private static final int LOAD_TIMEOUT = 20 * 10;
    private static final Map<UUID, Shown> SHOWN = new HashMap<>();
    private static final Map<UUID, Trip> TRIPS = new HashMap<>();

    private Web() {
    }

    private static final class Shown {
        List<Strand> strands = List.of();
        final Map<UUID, Integer> models = new HashMap<>();
    }

    private static final class Trip {
        final UUID owner;
        final Strand.Kind kind;
        final boolean boots;
        int ticks = LOAD_TIMEOUT;

        Trip(Strand strand, boolean boots) {
            this.owner = strand.owner();
            this.kind = strand.kind();
            this.boots = boots;
        }
    }

    private record Far(Strand strand, double distance) {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(Web::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(WebPayload.TYPE, WebPayload.STREAM_CODEC, (payload, context) -> WebView.show(payload))
                .playToClient(CloudModelPayload.TYPE, CloudModelPayload.STREAM_CODEC, (payload, context) -> WebView.keep(payload));
    }

    public static List<Strand> strands(Player player) {
        if (player.level().isClientSide()) {
            return WebView.strands();
        }
        Shown shown = SHOWN.get(player.getUUID());
        return shown == null ? List.of() : shown.strands;
    }

    public static Optional<Strand> aimed(Player player) {
        return WebAim.aimed(strands(player), player.getLookAngle());
    }

    public static boolean travelling(UUID player) {
        return TRIPS.containsKey(player);
    }

    private static Optional<CloudLinks.Link> linkHere(ServerPlayer player, CloudPlatformEntity cloud) {
        MinecraftServer server = player.level().getServer();
        return cloud.owner().flatMap(owner -> CloudLinks.get(server).running(server, owner))
                .filter(link -> link.dimension().equals(player.level().dimension()) && link.anchor().equals(cloud.anchor()));
    }

    private static List<Strand> find(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || CloudCreation.phase(player.getUUID()).isPresent()) {
            return List.of();
        }
        CloudPlatformEntity cloud = CloudAccess.standingOn(player).orElse(null);
        if (cloud == null || linkHere(player, cloud).isEmpty()) {
            return List.of();
        }
        UUID owner = cloud.owner().orElseThrow();
        UUID self = player.getUUID();
        if (owner.equals(self)) {
            return friends(player, cloud.anchor());
        }
        Visit visit = Visits.of(player).filter(found -> found.host().equals(owner)).orElse(null);
        return visit == null ? List.of() : List.of(wayBack(player, visit, cloud.anchor()));
    }

    private static Strand wayBack(ServerPlayer player, Visit visit, BlockPos from) {
        MinecraftServer server = player.level().getServer();
        UUID self = player.getUUID();
        return CloudLinks.get(server).running(server, self)
                .map(link -> strand(server, self, "", Strand.Kind.HOME, from, link.anchor()))
                .orElseGet(() -> {
                    BlockPos spot = BlockPos.containing(visit.from().position());
                    return new Strand(self, "", Strand.Kind.SPOT, WebAim.yaw(spot.getX() - from.getX(), spot.getZ() - from.getZ()), 0);
                });
    }

    private static List<Strand> friends(ServerPlayer player, BlockPos from) {
        MinecraftServer server = player.level().getServer();
        CloudLinks links = CloudLinks.get(server);
        CloudGuests guests = CloudGuests.get(server);
        List<Far> found = new ArrayList<>();
        for (UUID host : links.owners()) {
            if (host.equals(player.getUUID()) || guests.access(host, player.getUUID()) == Access.NONE) {
                continue;
            }
            links.running(server, host).ifPresent(link ->
                    found.add(new Far(strand(server, host, name(server, host), Strand.Kind.CLOUD, from, link.anchor()), link.anchor().distSqr(from))));
        }
        return found.stream()
                .sorted(Comparator.comparingDouble(Far::distance).thenComparing(far -> far.strand.owner()))
                .limit(MAX_STRANDS).map(Far::strand).toList();
    }

    private static Strand strand(MinecraftServer server, UUID owner, String name, Strand.Kind kind, BlockPos from, BlockPos to) {
        CloudModels model = CloudModels.find(server, owner);
        return new Strand(owner, name, kind, WebAim.yaw(to.getX() - from.getX(), to.getZ() - from.getZ()), model == null ? 0 : model.revision());
    }

    private static String name(MinecraftServer server, UUID owner) {
        ServerPlayer online = server.getPlayerList().getPlayer(owner);
        return online != null ? online.getGameProfile().name()
                : server.services().nameToIdCache().get(owner).map(NameAndId::name).orElse("?");
    }

    public static void refresh(ServerPlayer player) {
        Shown shown = SHOWN.computeIfAbsent(player.getUUID(), key -> new Shown());
        List<Strand> strands = find(player);
        if (!strands.equals(shown.strands)) {
            shown.strands = strands;
            if (player.connection.hasChannel(WebPayload.TYPE)) {
                PacketDistributor.sendToPlayer(player, new WebPayload(strands));
            }
        }
        if (!player.connection.hasChannel(CloudModelPayload.TYPE)) {
            return;
        }
        for (Strand strand : strands) {
            if (strand.revision() != 0 && shown.models.getOrDefault(strand.owner(), 0) != strand.revision()) {
                CloudModels model = CloudModels.find(player.level().getServer(), strand.owner());
                if (model != null) {
                    shown.models.put(strand.owner(), model.revision());
                    PacketDistributor.sendToPlayer(player, new CloudModelPayload(strand.owner(), model.revision(), model.model()));
                    return;
                }
            }
        }
    }

    public static boolean depart(ServerPlayer player, Strand strand, boolean boots) {
        if (TRIPS.containsKey(player.getUUID()) || !CloudCreation.canVisit(player) || !hasWind(player)) {
            return false;
        }
        TRIPS.put(player.getUUID(), new Trip(strand, boots));
        return true;
    }

    private static boolean hasWind(ServerPlayer player) {
        CloudLinks.Link here = CloudAccess.standingOn(player).flatMap(cloud -> linkHere(player, cloud)).orElse(null);
        if (here == null) {
            return tell(player, "closed");
        }
        return WindNetworks.network(player.level(), here.winds()).spare() >= TRIP_WIND || tell(player, "no_wind", TRIP_WIND);
    }

    public static boolean tell(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("sli.web." + key, args));
        return false;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if ((server.getTickCount() + player.getId()) % UPDATE_TICKS == 0) {
                refresh(player);
            }
            Trip trip = TRIPS.get(player.getUUID());
            if (trip != null) {
                tick(server, player, trip);
            }
        }
    }

    private static void tick(MinecraftServer server, ServerPlayer player, Trip trip) {
        if (find(player).stream().noneMatch(strand -> strand.owner().equals(trip.owner) && strand.kind() == trip.kind)) {
            TRIPS.remove(player.getUUID());
            tell(player, "closed");
            return;
        }
        CloudLinks.Link link = trip.kind == Strand.Kind.SPOT ? null : CloudLinks.get(server).running(server, trip.owner).orElse(null);
        if (trip.kind != Strand.Kind.SPOT) {
            CloudLinks.Reach reach = link == null ? CloudLinks.Reach.GONE : link.reach(server, trip.owner);
            if (reach == CloudLinks.Reach.LOADING && --trip.ticks > 0) {
                return;
            }
            if (reach != CloudLinks.Reach.READY) {
                TRIPS.remove(player.getUUID());
                tell(player, "closed");
                return;
            }
        }
        TRIPS.remove(player.getUUID());
        if (!CloudCreation.canVisit(player) || !hasWind(player) || !pay(player, trip.boots)) {
            return;
        }
        if (link == null) {
            CloudCreation.leave(player);
            return;
        }
        ServerLevel level = server.getLevel(link.dimension());
        if (trip.kind == Strand.Kind.CLOUD) {
            Visits.begin(player, trip.owner);
        }
        CloudCreation.visit(player, trip.owner, level, link.anchor());
    }

    private static boolean pay(ServerPlayer player, boolean boots) {
        if (boots) {
            return CloudBoots.payJump(player);
        }
        if (player.hasInfiniteMaterials()) {
            return true;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(SliItems.CLOUD_IN_A_BOTTLE.get())) {
                stack.shrink(1);
                CloudCreation.give(player, new ItemStack(Items.GLASS_BOTTLE));
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SHOWN.remove(event.getEntity().getUUID());
        TRIPS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SHOWN.clear();
        TRIPS.clear();
    }
}
