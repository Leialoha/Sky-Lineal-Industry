package dev.leialoha.mods.sli.platform;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class CloudBuilding {
    private static final double FACE_TOLERANCE = 0.01;

    private CloudBuilding() {
    }

    public static InteractionResult place(CloudCellPart part, Player player, InteractionHand hand, Vec3 location) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BlockItem)) {
            return InteractionResult.PASS;
        }
        Optional<BlockHitResult> target = target(part, part.position().add(location));
        if (target.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        return stack.useOn(new UseOnContext(player, hand, target.get()));
    }

    public static Optional<BlockHitResult> target(CloudCellPart part, Vec3 hit) {
        AABB cell = part.getBoundingBox();
        int surface = Mth.floor(cell.maxY + FACE_TOLERANCE);
        int minX = Mth.floor(cell.minX + FACE_TOLERANCE);
        int minZ = Mth.floor(cell.minZ + FACE_TOLERANCE);
        int maxX = Mth.floor(cell.maxX + FACE_TOLERANCE);
        int maxZ = Mth.floor(cell.maxZ + FACE_TOLERANCE);
        int insideX = Math.clamp(Mth.floor(hit.x), minX, maxX - 1);
        int insideZ = Math.clamp(Mth.floor(hit.z), minZ, maxZ - 1);
        Direction face = face(cell, hit);
        BlockPos pos = switch (face) {
            case UP -> new BlockPos(insideX, surface, insideZ);
            case EAST -> new BlockPos(maxX, surface - 1, insideZ);
            case WEST -> new BlockPos(minX - 1, surface - 1, insideZ);
            case SOUTH -> new BlockPos(insideX, surface - 1, maxZ);
            case NORTH -> new BlockPos(insideX, surface - 1, minZ - 1);
            case DOWN -> null;
        };
        return pos == null ? Optional.empty() : Optional.of(new BlockHitResult(hit, face, pos, false));
    }

    private static Direction face(AABB cell, Vec3 hit) {
        if (hit.y >= cell.maxY - FACE_TOLERANCE) {
            return Direction.UP;
        }
        double dx = hit.x - (cell.minX + cell.maxX) / 2.0;
        double dz = hit.z - (cell.minZ + cell.maxZ) / 2.0;
        double edgeX = Math.abs(dx) / (cell.getXsize() / 2.0);
        double edgeZ = Math.abs(dz) / (cell.getZsize() / 2.0);
        if (Math.max(edgeX, edgeZ) < 1.0 - FACE_TOLERANCE) {
            return Direction.DOWN;
        }
        if (edgeX >= edgeZ) {
            return dx > 0 ? Direction.EAST : Direction.WEST;
        }
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
