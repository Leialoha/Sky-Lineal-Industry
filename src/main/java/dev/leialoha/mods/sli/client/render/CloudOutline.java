package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.leialoha.mods.sli.client.compat.ShaderPacks;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

public final class CloudOutline {
    public static final int AFTER_CLOUDS = 1;
    private static final int DENSITY_COLOR = 0xFFFFFF;
    private static final float DENSITY_ALPHA = 0.8F;
    private static final float DENSITY_LIFT = 0.02F;
    private static final double EDGE_FADE = 6.0;
    private static final float LINE_WIDTH_SCALE = 1.6F;
    private static final float SHADER_LINE_WIDTH_SCALE = 3.0F;

    private static final Map<CloudLayout, int[]> OUTLINES = Collections.synchronizedMap(new WeakHashMap<>());

    private final FloatArrayList lines = new FloatArrayList();
    private final IntArrayList lineColors = new IntArrayList();
    private int segments;

    void extract(CloudPlatformEntity entity, float partialTicks) {
        this.lines.clear();
        this.lineColors.clear();
        this.segments = 0;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.level() != entity.level() || !hasDensity(entity)) {
            return;
        }
        Vec3 eye = player.getPosition(partialTicks).subtract(entity.position());
        int[] edges = OUTLINES.computeIfAbsent(entity.layout(), CloudOutline::outline);
        float y = CloudLayout.THICKNESS + DENSITY_LIFT;
        float densityAlpha = ShaderPacks.inUse() ? 1.0F : DENSITY_ALPHA;
        for (int i = 0; i < edges.length; i += 4) {
            float alpha0 = fade(densityAlpha, eye, edges[i], y, edges[i + 1]);
            float alpha1 = fade(densityAlpha, eye, edges[i + 2], y, edges[i + 3]);
            if (alpha0 > 0.0F || alpha1 > 0.0F) {
                this.segment(edges[i], y, edges[i + 1], ARGB.color(alpha0, DENSITY_COLOR), edges[i + 2], y, edges[i + 3], ARGB.color(alpha1, DENSITY_COLOR));
            }
        }
    }

    private static float fade(float alpha, Vec3 player, double x, double y, double z) {
        double distance = Math.sqrt(player.distanceToSqr(x, y, z));
        return (float) (alpha * Math.clamp(1.0 - distance / EDGE_FADE, 0.0, 1.0));
    }

    private static boolean hasDensity(CloudPlatformEntity entity) {
        for (CloudLayout.Cell cell : entity.layout().cells()) {
            if (entity.densityAt(cell) > 0) {
                return true;
            }
        }
        return false;
    }

    private static int[] outline(CloudLayout layout) {
        int size = (int) CloudLayout.CELL_SIZE;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (CloudLayout.Cell cell : layout.cells()) {
            minX = Math.min(minX, cell.x() * size);
            minZ = Math.min(minZ, cell.z() * size);
            maxX = Math.max(maxX, (cell.x() + 1) * size);
            maxZ = Math.max(maxZ, (cell.z() + 1) * size);
        }
        if (minX > maxX) {
            return new int[0];
        }
        int width = maxX - minX;
        int depth = maxZ - minZ;
        boolean[] inside = new boolean[width * depth];
        for (CloudLayout.Cell cell : layout.cells()) {
            for (int z = cell.z() * size; z < (cell.z() + 1) * size; z++) {
                for (int x = cell.x() * size; x < (cell.x() + 1) * size; x++) {
                    inside[(z - minZ) * width + (x - minX)] = true;
                }
            }
        }
        IntArrayList edges = new IntArrayList();
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                if (!inside[z * width + x]) {
                    continue;
                }
                int bx = x + minX;
                int bz = z + minZ;
                if (x == 0 || !inside[z * width + x - 1]) {
                    edges.addElements(edges.size(), new int[]{bx, bz, bx, bz + 1});
                }
                if (x == width - 1 || !inside[z * width + x + 1]) {
                    edges.addElements(edges.size(), new int[]{bx + 1, bz, bx + 1, bz + 1});
                }
                if (z == 0 || !inside[(z - 1) * width + x]) {
                    edges.addElements(edges.size(), new int[]{bx, bz, bx + 1, bz});
                }
                if (z == depth - 1 || !inside[(z + 1) * width + x]) {
                    edges.addElements(edges.size(), new int[]{bx, bz + 1, bx + 1, bz + 1});
                }
            }
        }
        return edges.toIntArray();
    }

    private void segment(float x0, float y0, float z0, int color0, float x1, float y1, float z1, int color1) {
        this.lines.add(x0);
        this.lines.add(y0);
        this.lines.add(z0);
        this.lines.add(x1);
        this.lines.add(y1);
        this.lines.add(z1);
        this.lineColors.add(color0);
        this.lineColors.add(color1);
        this.segments++;
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector) {
        if (this.segments > 0) {
            float[] lines = this.lines.toFloatArray();
            int[] colors = this.lineColors.toIntArray();
            int count = this.segments;
            submit(poseStack, collector, RenderTypes.linesTranslucentNoDepthWrite(), (pose, buffer) -> drawLines(pose, buffer, lines, colors, count));
        }
    }

    private static void submit(PoseStack poseStack, SubmitNodeCollector collector, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
        if (AfterCloudsPass.takesOverlay()) {
            AfterCloudsPass.overlay(type, poseStack.last().copy(), renderer);
        } else {
            collector.order(AFTER_CLOUDS).submitCustomGeometry(poseStack, type, renderer);
        }
    }

    private static void drawLines(PoseStack.Pose pose, VertexConsumer buffer, float[] lines, int[] colors, int count) {
        float width = Minecraft.getInstance().getWindow().getAppropriateLineWidth() * (ShaderPacks.inUse() ? SHADER_LINE_WIDTH_SCALE : LINE_WIDTH_SCALE);
        for (int i = 0; i < count; i++) {
            int at = i * 6;
            float dx = lines[at + 3] - lines[at];
            float dy = lines[at + 4] - lines[at + 1];
            float dz = lines[at + 5] - lines[at + 2];
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length < 1.0E-6F) {
                continue;
            }
            dx /= length;
            dy /= length;
            dz /= length;
            buffer.addVertex(pose, lines[at], lines[at + 1], lines[at + 2]).setColor(colors[i * 2]).setNormal(pose, dx, dy, dz).setLineWidth(width);
            buffer.addVertex(pose, lines[at + 3], lines[at + 4], lines[at + 5]).setColor(colors[i * 2 + 1]).setNormal(pose, dx, dy, dz).setLineWidth(width);
        }
    }
}
