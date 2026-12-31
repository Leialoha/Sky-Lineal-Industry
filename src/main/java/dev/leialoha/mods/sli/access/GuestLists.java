package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.sky.CloudMoves;
import dev.leialoha.mods.sli.sky.MoveCloudPayload;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.StringUtil;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class GuestLists {
    public static final int MAX_NAME = 16;

    private GuestLists() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(GuestLists::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(AddGuestPayload.TYPE, AddGuestPayload.STREAM_CODEC, GuestLists::add)
                .playToServer(SetGuestPayload.TYPE, SetGuestPayload.STREAM_CODEC, GuestLists::set)
                .playToServer(MoveCloudPayload.TYPE, MoveCloudPayload.STREAM_CODEC, GuestLists::move)
                .playToClient(GuestListPayload.TYPE, GuestListPayload.STREAM_CODEC, GuestLists::show);
    }

    private static void show(GuestListPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof ChanneledWindsMenu menu && menu.containerId == payload.menu()) {
            menu.show(payload);
        }
    }

    private static boolean editing(Player player, int menuId) {
        return player.containerMenu instanceof ChanneledWindsMenu menu && menu.containerId == menuId && menu.stillValid(player) && menu.ownedBy(player);
    }

    private static void move(MoveCloudPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer owner) || !editing(owner, payload.menu()) || !(owner.containerMenu instanceof ChanneledWindsMenu menu)) {
            return;
        }
        if (payload.start()) {
            menu.position().ifPresent(winds -> send(owner, CloudMoves.start(owner, winds)));
        } else {
            CloudMoves.cancel(owner.getUUID());
            send(owner, Component.translatable("sli.move.cancelled"));
        }
    }

    public static void send(ServerPlayer player, Component notice) {
        if (player.containerMenu instanceof ChanneledWindsMenu menu && player.connection.hasChannel(GuestListPayload.TYPE)) {
            List<Guest> guests = CloudGuests.get(player.level().getServer()).list(player.getUUID());
            PacketDistributor.sendToPlayer(player, new GuestListPayload(menu.containerId, guests, notice));
        }
    }

    private static void add(AddGuestPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer owner) || !editing(owner, payload.menu())) {
            return;
        }
        String name = payload.name().trim();
        if (name.isEmpty() || !StringUtil.isValidPlayerName(name)) {
            send(owner, Component.translatable("sli.channeled_winds.unknown", name));
            return;
        }
        MinecraftServer server = owner.level().getServer();
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            welcome(owner, new NameAndId(online.getUUID(), online.getGameProfile().name()));
            return;
        }
        CompletableFuture.supplyAsync(() -> server.services().nameToIdCache().get(name), Util.nonCriticalIoPool())
                .exceptionally(failure -> Optional.empty())
                .thenAcceptAsync(found -> {
                    if (!editing(owner, payload.menu())) {
                        return;
                    }
                    if (found.isEmpty()) {
                        send(owner, Component.translatable("sli.channeled_winds.unknown", name));
                    } else {
                        welcome(owner, found.get());
                    }
                }, server);
    }

    private static void welcome(ServerPlayer owner, NameAndId found) {
        MinecraftServer server = owner.level().getServer();
        List<Guest> guests = CloudGuests.get(server).list(owner.getUUID());
        if (found.id().equals(owner.getUUID())) {
            send(owner, Component.translatable("sli.channeled_winds.self"));
        } else if (guests.stream().anyMatch(guest -> guest.id().equals(found.id()))) {
            send(owner, Component.translatable("sli.channeled_winds.already", found.name()));
        } else if (guests.size() >= CloudGuests.MAX_GUESTS) {
            send(owner, Component.translatable("sli.channeled_winds.full", CloudGuests.MAX_GUESTS));
        } else {
            CloudAccess.set(server, owner.getUUID(), new Guest(found.id(), found.name(), Access.VISIT));
            send(owner, Component.translatable("sli.channeled_winds.added", found.name()));
        }
    }

    private static void set(SetGuestPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer owner) || !editing(owner, payload.menu())) {
            return;
        }
        MinecraftServer server = owner.level().getServer();
        UUID id = payload.guest();
        CloudGuests.get(server).list(owner.getUUID()).stream().filter(guest -> guest.id().equals(id)).findFirst().ifPresent(guest -> {
            CloudAccess.set(server, owner.getUUID(), new Guest(id, guest.name(), payload.access()));
            send(owner, payload.access() == Access.NONE ? Component.translatable("sli.channeled_winds.removed", guest.name()) : Component.empty());
        });
    }
}
