package dev.leialoha.mods.sli.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.island.IslandCapture;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import java.util.Comparator;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
//? if >=26.4 {
/*import net.minecraft.commands.CommandPermissionLevels;
*///?}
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
                //? if >=26.4 {
                /*.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                *///?} else {
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                //?}
                .then(Commands.literal("platform")
                        .then(Commands.literal("create")
                                .executes(context -> create(context, context.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> create(context, EntityArgument.getPlayer(context, "player")))))
                        .then(Commands.literal("dissolve").executes(SliCommands::dissolve))
                        .then(Commands.literal("list").executes(SliCommands::list))));
    }

    private static int create(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        CommandSourceStack source = context.getSource();
        CloudPlatforms.Outcome outcome = CloudPlatforms.create(player, SliServerConfig.skyHeight(), placed -> reportPlaced(source, player, placed));
        if (!outcome.succeeded()) {
            source.sendFailure(refusal(outcome));
            return 0;
        }
        if (outcome.platform() != null) {
            source.sendSuccess(() -> Component.translatable("commands.sli.platform.dissolve", formatPos(outcome.platform().position())), true);
        }
        return 1;
    }

    private static void reportPlaced(CommandSourceStack source, ServerPlayer player, CloudPlatforms.Outcome placed) {
        if (!placed.succeeded()) {
            source.sendFailure(refusal(placed));
            return;
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.sli.platform.create",
                player.getDisplayName(),
                placed.platform().layout().cells().size()), true);
        if (placed.islandBlocks() > 0) {
            source.sendSuccess(() -> Component.translatable("commands.sli.platform.create.island", placed.islandBlocks()), true);
        }
    }

    private static int dissolve(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Vec3 origin = source.getPosition();
        return CloudPlatforms.all(source.getLevel()).stream()
                .filter(platform -> platform.position().distanceTo(origin) <= DISSOLVE_RANGE)
                .min(Comparator.comparingDouble(platform -> platform.position().distanceToSqr(origin)))
                .map(platform -> {
                    CloudPlatforms.Outcome outcome = CloudPlatforms.dissolve(platform, SliServerConfig.skyHeight());
                    if (!outcome.succeeded()) {
                        source.sendFailure(refusal(outcome));
                        return 0;
                    }
                    source.sendSuccess(() -> Component.translatable("commands.sli.platform.dissolve", formatPos(platform.position())), true);
                    if (outcome.islandBlocks() > 0) {
                        source.sendSuccess(() -> Component.translatable("commands.sli.platform.dissolve.island", outcome.islandBlocks()), true);
                    }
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

    private static Component refusal(CloudPlatforms.Outcome outcome) {
        String at = outcome.at() == null ? "" : outcome.at().toShortString();
        return switch (outcome.problem()) {
            case GROUND -> Component.translatable("sli.island.refused.ground", at, SliServerConfig.skyHeight());
            case TOO_FAR -> Component.translatable("sli.island.refused.too_far", at, IslandCapture.MAX_DISTANCE);
            case TOO_LARGE -> Component.translatable("sli.island.refused.too_large", IslandCapture.MAX_BLOCKS);
            case UNLOADED -> Component.translatable("sli.island.refused.unloaded", at);
            case ALREADY_SAVED -> Component.translatable("sli.island.refused.already_saved");
            case BUSY -> Component.translatable("sli.island.refused.busy");
            case UNWRITABLE -> Component.translatable("sli.island.refused.unwritable");
            case UNREADABLE -> Component.translatable("sli.island.refused.unreadable");
            case OBSTRUCTED -> Component.translatable("sli.island.refused.obstructed", at);
            case NONE -> Component.empty();
        };
    }

    private static String formatPos(Vec3 pos) {
        return String.format("%.1f, %.1f, %.1f", pos.x, pos.y, pos.z);
    }
}
