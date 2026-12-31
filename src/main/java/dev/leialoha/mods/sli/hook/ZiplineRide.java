package dev.leialoha.mods.sli.hook;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public record ZiplineRide(BlockPos from, BlockPos to) {
    public static double along(Vec3 a, Vec3 b, Vec3 point) {
        Vec3 line = b.subtract(a);
        double lengthSqr = line.lengthSqr();
        return lengthSqr < 1.0E-9 ? 0.0 : point.subtract(a).dot(line) / lengthSqr;
    }

    public static double closest(Vec3 a, Vec3 b, Vec3 point) {
        return Math.clamp(along(a, b, point), 0.0, 1.0);
    }

    public Vec3 start() {
        return SkyHooks.anchor(this.from);
    }

    public Vec3 end() {
        return SkyHooks.anchor(this.to);
    }

    public Vec3 direction() {
        return this.end().subtract(this.start()).normalize();
    }

    public Vec3 point(Vec3 near) {
        Vec3 a = this.start();
        Vec3 b = this.end();
        return a.add(b.subtract(a).scale(closest(a, b, near)));
    }

    public boolean same(BlockPos a, BlockPos b) {
        return this.from.equals(a) && this.to.equals(b) || this.from.equals(b) && this.to.equals(a);
    }

    public static Optional<BlockPos> next(Level level, BlockPos at, BlockPos came) {
        if (!(level.getBlockEntity(at) instanceof SkyHookBlockEntity hook) || hook.tier() != SkyHookTier.DIAMOND) {
            return Optional.empty();
        }
        for (BlockPos other : hook.links()) {
            if (!other.equals(came) && SkyHooks.linked(level, at, other)) {
                return Optional.of(other);
            }
        }
        return Optional.empty();
    }
}
