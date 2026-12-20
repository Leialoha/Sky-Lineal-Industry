package dev.leialoha.mods.sli.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import java.util.Comparator;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class SliCommands {
    private static final double DISSOLVE_RANGE = 64.0;

    private SliCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(SkyLinealIndustry.MOD_ID)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("platform")
                        .then(Commands.literal("create")
                                .executes(context -> create(context, context.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> create(context, EntityArgument.getPlayer(context, "player")))))
                        .then(Commands.literal("dissolve").executes(SliCommands::dissolve))
                        .then(Commands.literal("list").executes(SliCommands::list))));
    }

    private static int create(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        CloudPlatformEntity platform = CloudPlatforms.create(player);
        context.getSource().sendSuccess(() -> Component.translatable(
                "commands.sli.platform.create",
                player.getDisplayName(),
                platform.layout().cells().size()), true);
        return 1;
    }

    private static int dissolve(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Vec3 origin = source.getPosition();
        return CloudPlatforms.all(source.getLevel()).stream()
                .filter(platform -> platform.position().distanceTo(origin) <= DISSOLVE_RANGE)
                .min(Comparator.comparingDouble(platform -> platform.position().distanceToSqr(origin)))
                .map(platform -> {
                    platform.discard();
                    source.sendSuccess(() -> Component.translatable("commands.sli.platform.dissolve", formatPos(platform.position())), true);
                    return 1;
                })
                .orElseGet(() -> {
                    source.sendFailure(Component.translatable("commands.sli.platform.dissolve.none", (int) DISSOLVE_RANGE));
                    return 0;
                });
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<CloudPlatformEntity> platforms = CloudPlatforms.all(source.getLevel());
        source.sendSuccess(() -> Component.translatable("commands.sli.platform.list", platforms.size()), false);
        for (CloudPlatformEntity platform : platforms) {
            Component owner = platform.owner()
                    .map(uuid -> {
                        ServerPlayer online = source.getServer().getPlayerList().getPlayer(uuid);
                        return online != null ? online.getDisplayName() : Component.literal(uuid.toString());
                    })
                    .orElseGet(() -> Component.translatable("commands.sli.platform.list.unowned"));
            source.sendSuccess(() -> Component.translatable("commands.sli.platform.list.entry", owner, formatPos(platform.position())), false);
        }
        return platforms.size();
    }

    private static String formatPos(Vec3 pos) {
        return String.format("%.1f, %.1f, %.1f", pos.x, pos.y, pos.z);
    }
}
