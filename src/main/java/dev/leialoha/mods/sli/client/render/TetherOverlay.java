package dev.leialoha.mods.sli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.tether.SkyTethers;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

public final class TetherOverlay {
    static final double FLIGHT_MARGIN = SkyTethers.FLIGHT_MARGIN;
    public static final int AFTER_CLOUDS = 1;
    private static final int DENSITY_COLOR = 0xFFFFFF;
    private static final int FLIGHT_COLOR = 0xFFC83D;
    private static final float DENSITY_ALPHA = 0.55F;
    private static final float FLIGHT_ALPHA = 0.45F;
    private static final float LINE_ALPHA = 0.8F;
    private static final float DENSITY_BASE_HEIGHT = 0.5F;
    private static final float DENSITY_STEP_HEIGHT = 0.5F;
    private static final float FLIGHT_HEIGHT = 1.5F;
    private static final float LINE_WIDTH = 0.06F;
    private static final double LINE_HEIGHT = 1.0;
    private static final double TETHER_TOP = 1.4;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private static final Map<CloudLayout, int[]> OUTLINES = Collections.synchronizedMap(new WeakHashMap<>());

    private float[] positions = new float[0];
    private int[] colors = new int[0];
    private int vertices;

    void extract(CloudPlatformEntity entity, float partialTicks) {
        this.vertices = 0;
        float surface = CloudLayout.THICKNESS;
        this.densityWalls(entity, surface);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.level() != entity.level() || !player.getAbilities().flying || !SkyTethers.flying(player)) {
            return;
        }
        int[] edges = OUTLINES.computeIfAbsent(entity.layout(), TetherOverlay::outline);
        for (int i = 0; i < edges.length; i += 4) {
            this.wall(edges[i], edges[i + 1], edges[i + 2], edges[i + 3], surface, FLIGHT_HEIGHT, FLIGHT_COLOR, FLIGHT_ALPHA);
        }
        Optional<SkyTethers.Link> link = SkyTethers.link(entity.level(), player.position());
        if (link.isEmpty() || link.get().platform() != entity) {
            return;
        }
        Vec3 from = player.getPosition(partialTicks).add(0.0, LINE_HEIGHT, 0.0).subtract(entity.position());
        Vec3 to = Vec3.atBottomCenterOf(link.get().tether()).add(0.0, TETHER_TOP, 0.0).subtract(entity.position());
        this.line(from, to);
    }

    private static int[] outline(CloudLayout layout) {
        int size = (int) CloudLayout.CELL_SIZE;
        int margin = (int) FLIGHT_MARGIN;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (CloudLayout.Cell cell : layout.cells()) {
            minX = Math.min(minX, cell.x() * size - margin);
            minZ = Math.min(minZ, cell.z() * size - margin);
            maxX = Math.max(maxX, (cell.x() + 1) * size + margin);
            maxZ = Math.max(maxZ, (cell.z() + 1) * size + margin);
        }
        if (minX > maxX) {
            return new int[0];
        }
        int width = maxX - minX;
        int depth = maxZ - minZ;
        boolean[] inside = new boolean[width * depth];
        for (CloudLayout.Cell cell : layout.cells()) {
            for (int z = cell.z() * size - margin; z < (cell.z() + 1) * size + margin; z++) {
                for (int x = cell.x() * size - margin; x < (cell.x() + 1) * size + margin; x++) {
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

    private void densityWalls(CloudPlatformEntity entity, float surface) {
        float size = (float) CloudLayout.CELL_SIZE;
        for (CloudLayout.Cell cell : entity.layout().cells()) {
            int density = entity.densityAt(cell);
            if (density <= 0) {
                continue;
            }
            float height = DENSITY_BASE_HEIGHT + DENSITY_STEP_HEIGHT * density;
            float x0 = cell.x() * size;
            float z0 = cell.z() * size;
            for (int[] side : SIDES) {
                CloudLayout.Cell next = new CloudLayout.Cell(cell.x() + side[0], cell.z() + side[1]);
                int other = entity.covers(next) ? entity.densityAt(next) : 0;
                if (other >= density) {
                    continue;
                }
                if (side[0] == 1) {
                    this.wall(x0 + size, z0, x0 + size, z0 + size, surface, height, DENSITY_COLOR, DENSITY_ALPHA);
                } else if (side[0] == -1) {
                    this.wall(x0, z0, x0, z0 + size, surface, height, DENSITY_COLOR, DENSITY_ALPHA);
                } else if (side[1] == 1) {
                    this.wall(x0, z0 + size, x0 + size, z0 + size, surface, height, DENSITY_COLOR, DENSITY_ALPHA);
                } else {
                    this.wall(x0, z0, x0 + size, z0, surface, height, DENSITY_COLOR, DENSITY_ALPHA);
                }
            }
        }
    }

    private void wall(float x0, float z0, float x1, float z1, float y, float height, int rgb, float alpha) {
        int solid = ARGB.color(alpha, rgb);
        int clear = ARGB.color(0.0F, rgb);
        this.quad(x0, y, z0, solid, x1, y, z1, solid, x1, y + height, z1, clear, x0, y + height, z0, clear);
        this.quad(x0, y - height, z0, clear, x1, y - height, z1, clear, x1, y, z1, solid, x0, y, z0, solid);
    }

    private void line(Vec3 from, Vec3 to) {
        Vec3 along = to.subtract(from);
        if (along.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 side = along.cross(new Vec3(0.0, 1.0, 0.0));
        if (side.lengthSqr() < 1.0E-6) {
            side = new Vec3(1.0, 0.0, 0.0);
        }
        side = side.normalize().scale(LINE_WIDTH);
        Vec3 up = along.cross(side).normalize().scale(LINE_WIDTH);
        int color = ARGB.color(LINE_ALPHA, FLIGHT_COLOR);
        for (Vec3 offset : new Vec3[]{side, up}) {
            Vec3 a = from.subtract(offset);
            Vec3 b = from.add(offset);
            Vec3 c = to.add(offset);
            Vec3 d = to.subtract(offset);
            this.quad((float) a.x, (float) a.y, (float) a.z, color, (float) b.x, (float) b.y, (float) b.z, color,
                    (float) c.x, (float) c.y, (float) c.z, color, (float) d.x, (float) d.y, (float) d.z, color);
        }
    }

    private void quad(float x0, float y0, float z0, int c0, float x1, float y1, float z1, int c1,
            float x2, float y2, float z2, int c2, float x3, float y3, float z3, int c3) {
        this.vertex(x0, y0, z0, c0);
        this.vertex(x1, y1, z1, c1);
        this.vertex(x2, y2, z2, c2);
        this.vertex(x3, y3, z3, c3);
    }

    private void vertex(float x, float y, float z, int color) {
        if (this.vertices * 3 + 3 > this.positions.length) {
            int capacity = Math.max(64, this.vertices * 2);
            this.positions = Arrays.copyOf(this.positions, capacity * 3);
            this.colors = Arrays.copyOf(this.colors, capacity);
        }
        this.positions[this.vertices * 3] = x;
        this.positions[this.vertices * 3 + 1] = y;
        this.positions[this.vertices * 3 + 2] = z;
        this.colors[this.vertices] = color;
        this.vertices++;
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector) {
        if (this.vertices == 0) {
            return;
        }
        float[] positions = Arrays.copyOf(this.positions, this.vertices * 3);
        int[] colors = Arrays.copyOf(this.colors, this.vertices);
        int count = this.vertices;
        collector.order(AFTER_CLOUDS).submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> draw(pose, buffer, positions, colors, count));
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, float[] positions, int[] colors, int count) {
        for (int i = 0; i < count; i++) {
            buffer.addVertex(pose, positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2]).setColor(colors[i]);
        }
    }
}
