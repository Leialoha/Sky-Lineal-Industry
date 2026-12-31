package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.web.CloudModel;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

final class CloudMiniature {
    private static final double SIZE = 2.4;
    private static final double SMALLEST = 10.0;
    private static final AABB FLUID = new AABB(0.0, 0.0, 0.0, 1.0, 0.875, 1.0);
    private static final int CLOUD = 0xFFFFFFFF;
    private static final int CLOUD_SIDE = 0xFFEEF3FB;
    private static final int CLOUD_BELOW = 0xFFDCE6F4;
    private static final int STRIDE = 5;

    final BlockStateModelSet bakedWith;
    private final Mesh blocks = new Mesh();
    private final Mesh puffs = new Mesh();
    private final double centerX;
    private final double centerZ;
    private final double scale;
    private final double top;

    CloudMiniature(CloudModel model) {
        Minecraft minecraft = Minecraft.getInstance();
        this.bakedWith = minecraft.getModelManager().getBlockStateModelSet();
        AABB bounds = null;
        Set<BlockPos> covered = new HashSet<>(model.puffs());
        int cell = (int) CloudLayout.CELL_SIZE;
        for (BlockPos puff : covered) {
            AABB box = new AABB(puff.getX(), puff.getY() - 1.0, puff.getZ(), puff.getX() + cell, puff.getY(), puff.getZ() + cell);
            bounds = bounds == null ? box : bounds.minmax(box);
            for (Direction side : Direction.values()) {
                if (side.getAxis().isVertical() || !covered.contains(puff.relative(side, cell))) {
                    this.puffs.face(box, side, Direction.UP, side == Direction.UP ? CLOUD : side == Direction.DOWN ? CLOUD_BELOW : CLOUD_SIDE, null);
                }
            }
        }
        Set<BlockPos> fluids = new HashSet<>();
        for (int i = 0; i < model.count() && !model.palette().isEmpty(); i++) {
            if (!model.state(i).getFluidState().isEmpty()) {
                fluids.add(model.offset(i));
            }
        }
        RandomSource random = RandomSource.create();
        for (int i = 0; i < model.count() && !model.palette().isEmpty(); i++) {
            BlockPos at = model.offset(i);
            bounds = bounds == null ? new AABB(at) : bounds.minmax(new AABB(at));
            this.block(minecraft, model, i, at, random, fluids);
        }
        AABB all = bounds == null ? new AABB(BlockPos.ZERO) : bounds;
        this.centerX = (all.minX + all.maxX) / 2.0;
        this.centerZ = (all.minZ + all.maxZ) / 2.0;
        this.top = all.maxY;
        this.scale = SIZE / Math.max(SMALLEST, Math.max(all.getYsize(), Math.max(all.getXsize(), all.getZsize())));
    }

    private void block(Minecraft minecraft, CloudModel model, int index, BlockPos at, RandomSource random, Set<BlockPos> fluids) {
        BlockState state = model.state(index);
        boolean fluid = !state.getFluidState().isEmpty();
        if (state.getRenderShape() == RenderShape.INVISIBLE && !fluid) {
            return;
        }
        BlockStateModel baked = this.bakedWith.get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        random.setSeed(state.getSeed(at));
        baked.collectParts(random, parts);
        int before = this.blocks.vertices();
        for (BlockStateModelPart part : parts) {
            for (Direction side : Direction.values()) {
                if (!model.hidden(index, side)) {
                    part.getQuads(side).forEach(quad -> this.quad(minecraft, state, at, quad));
                }
            }
            part.getQuads(null).forEach(quad -> this.quad(minecraft, state, at, quad));
        }
        if (this.blocks.vertices() > before) {
            return;
        }
        TextureAtlasSprite sprite = baked.particleMaterial().sprite();
        int color = 0xFFFFFFFF;
        AABB box = FLUID;
        if (fluid) {
            FluidModel still = minecraft.getModelManager().getFluidStateModelSet().get(state.getFluidState());
            sprite = still.stillMaterial().sprite();
            BlockTintSource tint = still.tintSource();
            color = tint == null ? color : ARGB.opaque(tint.color(state));
        } else {
            VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (shape.isEmpty()) {
                return;
            }
            box = shape.bounds();
        }
        for (Direction side : Direction.values()) {
            if (!model.hidden(index, side) && (!fluid || side == Direction.UP || !fluids.contains(at.relative(side)))) {
                this.blocks.face(box.move(at), side, side, color, sprite);
            }
        }
    }

    private void quad(Minecraft minecraft, BlockState state, BlockPos at, BakedQuad quad) {
        int color = 0xFFFFFFFF;
        if (quad.materialInfo().isTinted()) {
            BlockTintSource tint = minecraft.getBlockColors().getTintSource(state, quad.materialInfo().tintIndex());
            color = tint == null ? color : ARGB.opaque(tint.color(state));
        }
        for (int i = 0; i < BakedQuad.VERTEX_COUNT; i++) {
            long uv = quad.packedUV(i);
            this.blocks.vertex(at.getX() + quad.position(i).x(), at.getY() + quad.position(i).y(), at.getZ() + quad.position(i).z(),
                    UVPair.unpackU(uv), UVPair.unpackV(uv), color, quad.direction());
        }
    }

    double top() {
        return this.top * this.scale;
    }

    void pose(PoseStack poseStack) {
        float size = (float) this.scale;
        poseStack.scale(size, size, size);
        poseStack.translate(-this.centerX, 0.0, -this.centerZ);
    }

    void drawBlocks(PoseStack.Pose pose, VertexConsumer buffer) {
        this.blocks.draw(pose, buffer);
    }

    void drawPuffs(PoseStack.Pose pose, VertexConsumer buffer) {
        this.puffs.draw(pose, buffer);
    }

    boolean hasBlocks() {
        return this.blocks.vertices() > 0;
    }

    private static final class Mesh {
        private static final Direction[] SIDES = Direction.values();
        private final FloatArrayList data = new FloatArrayList();
        private final IntArrayList extra = new IntArrayList();

        int vertices() {
            return this.data.size() / STRIDE;
        }

        void vertex(double x, double y, double z, float u, float v, int color, Direction side) {
            this.data.add((float) x);
            this.data.add((float) y);
            this.data.add((float) z);
            this.data.add(u);
            this.data.add(v);
            this.extra.add(color);
            this.extra.add(side.ordinal());
        }

        void face(AABB box, Direction side, Direction lit, int color, @Nullable TextureAtlasSprite sprite) {
            float u0 = sprite == null ? 0.0F : sprite.getU0();
            float u1 = sprite == null ? 1.0F : sprite.getU1();
            float v0 = sprite == null ? 0.0F : sprite.getV0();
            float v1 = sprite == null ? 1.0F : sprite.getV1();
            double[][] corners = switch (side) {
                case UP -> new double[][]{{box.minX, box.maxY, box.minZ}, {box.minX, box.maxY, box.maxZ}, {box.maxX, box.maxY, box.maxZ}, {box.maxX, box.maxY, box.minZ}};
                case DOWN -> new double[][]{{box.minX, box.minY, box.maxZ}, {box.minX, box.minY, box.minZ}, {box.maxX, box.minY, box.minZ}, {box.maxX, box.minY, box.maxZ}};
                case NORTH -> new double[][]{{box.maxX, box.maxY, box.minZ}, {box.maxX, box.minY, box.minZ}, {box.minX, box.minY, box.minZ}, {box.minX, box.maxY, box.minZ}};
                case SOUTH -> new double[][]{{box.minX, box.maxY, box.maxZ}, {box.minX, box.minY, box.maxZ}, {box.maxX, box.minY, box.maxZ}, {box.maxX, box.maxY, box.maxZ}};
                case WEST -> new double[][]{{box.minX, box.maxY, box.minZ}, {box.minX, box.minY, box.minZ}, {box.minX, box.minY, box.maxZ}, {box.minX, box.maxY, box.maxZ}};
                case EAST -> new double[][]{{box.maxX, box.maxY, box.maxZ}, {box.maxX, box.minY, box.maxZ}, {box.maxX, box.minY, box.minZ}, {box.maxX, box.maxY, box.minZ}};
            };
            float[][] uvs = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
            for (int i = 0; i < corners.length; i++) {
                this.vertex(corners[i][0], corners[i][1], corners[i][2], uvs[i][0], uvs[i][1], color, lit);
            }
        }

        void draw(PoseStack.Pose pose, VertexConsumer buffer) {
            for (int i = 0; i < this.vertices(); i++) {
                int at = i * STRIDE;
                Direction side = SIDES[this.extra.getInt(i * 2 + 1)];
                buffer.addVertex(pose, this.data.getFloat(at), this.data.getFloat(at + 1), this.data.getFloat(at + 2))
                        .setColor(this.extra.getInt(i * 2))
                        .setUv(this.data.getFloat(at + 3), this.data.getFloat(at + 4))
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightCoordsUtil.FULL_BRIGHT)
                        .setNormal(pose, side.getStepX(), side.getStepY(), side.getStepZ());
            }
        }
    }
}
