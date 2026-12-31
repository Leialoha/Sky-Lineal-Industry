package dev.leialoha.mods.sli.bottle;

import dev.leialoha.mods.sli.web.Strand;
import dev.leialoha.mods.sli.web.Web;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class CloudInABottleItem extends Item {
    public CloudInABottleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            Optional<Strand> aimed = Web.aimed(serverPlayer);
            if (aimed.isPresent()) {
                return Web.depart(serverPlayer, aimed.get(), false) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
            }
            if (!Web.strands(serverPlayer).isEmpty()) {
                Web.tell(serverPlayer, "aim");
                return InteractionResult.FAIL;
            }
            return CloudCreation.start(serverPlayer, hand) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }
}
