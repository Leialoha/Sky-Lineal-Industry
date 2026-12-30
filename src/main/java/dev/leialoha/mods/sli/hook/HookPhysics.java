package dev.leialoha.mods.sli.hook;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class HookPhysics {
    public static final double SWING = 0.012;
    public static final double SWING_AGAINST = 0.6;
    public static final double DAMPING = 0.995;
    public static final double MAX_SPEED = 1.2;
    public static final double LINE_ROPE = SkyHooks.LINE_HANG - SkyHooks.HARNESS_HEIGHT;
    public static final double PUSH = 0.025;
    public static final double LINE_DRAG = 0.985;
    public static final double LINE_FRICTION = 0.003;
    public static final double PUSH_SPEED = 0.2;
    public static final double LINE_MAX_SPEED = 1.0;
    public static final double GRAB_LOW = 2.0;
    public static final double GRAB_REACH = 4.0;
    public static final double GRAB_SIDE = 1.0;
    public static final double GRAB_STEP = 0.3;
    public static final float GRAB_RATE = 0.04F;
    private static final double SIDE_PHASE = 0.15;
    private static final double TOP_PHASE = 0.85;
    private static final double HORIZONTAL_DRAG = 0.91;
    private static final double VERTICAL_DRAG = 0.98;
    private static final double MIN_FLAT = 0.1;
    private static final double SETTLE = 0.05;
    private static final double NEARER = 0.01;

    private HookPhysics() {
    }

    public static Vec3 undrag(Vec3 motion) {
        return new Vec3(motion.x / HORIZONTAL_DRAG, motion.y / VERTICAL_DRAG, motion.z / HORIZONTAL_DRAG);
    }

    public static Vec3 pump(Vec3 motion, Vec3 input) {
        if (input.lengthSqr() < 1.0E-9) {
            return motion;
        }
        Vec3 flat = new Vec3(motion.x, 0.0, motion.z);
        double scale = flat.lengthSqr() > 1.0E-4 && flat.dot(input) < 0.0 ? SWING_AGAINST : 1.0;
        return motion.add(input.scale(SWING * scale));
    }

    private static Vec3 cap(Vec3 motion) {
        double speed = motion.length();
        return speed > MAX_SPEED ? motion.scale(MAX_SPEED / speed) : motion;
    }

    public static void hang(Player player, Vec3 anchor, double rope, Vec3 input) {
        Vec3 motion = player.getDeltaMovement();
        if (!player.onGround()) {
            motion = pump(motion, input).scale(DAMPING);
        }
        player.setDeltaMovement(cap(motion));
        tether(player, anchor, rope);
    }

    public static void tether(Player player, Vec3 anchor, double rope) {
        Vec3 harness = SkyHooks.harnessPoint(player);
        Vec3 held = SkyHooks.constrain(harness, anchor, rope);
        if (held == harness) {
            return;
        }
        player.move(MoverType.SELF, held.subtract(harness));
        Vec3 outward = held.subtract(anchor);
        if (outward.lengthSqr() < 1.0E-9) {
            return;
        }
        outward = outward.normalize();
        Vec3 motion = player.getDeltaMovement();
        double radial = motion.dot(outward);
        if (radial > 0.0) {
            player.setDeltaMovement(motion.subtract(outward.scale(radial)));
        }
    }

    public static ZiplineRide ride(Player player, Level level, ZiplineRide line, Vec3 input, double push, double rope) {
        Vec3 motion = player.getDeltaMovement();
        double t = ZiplineRide.along(line.start(), line.end(), SkyHooks.harnessPoint(player));
        if (t > 1.0) {
            Optional<BlockPos> next = ZiplineRide.next(level, line.to(), line.from());
            if (next.isPresent()) {
                ZiplineRide turned = new ZiplineRide(line.to(), next.get());
                motion = redirect(motion, line.direction(), turned.direction());
                line = turned;
            }
        } else if (t < 0.0) {
            Optional<BlockPos> next = ZiplineRide.next(level, line.from(), line.to());
            if (next.isPresent()) {
                ZiplineRide turned = new ZiplineRide(line.from(), next.get());
                motion = redirect(motion, line.direction().scale(-1.0), turned.direction());
                line = turned;
            }
        }
        Vec3 dir = line.direction();
        Vec3 flat = new Vec3(dir.x, 0.0, dir.z);
        Vec3 across = input;
        if (flat.length() > MIN_FLAT) {
            Vec3 h = flat.normalize();
            across = input.subtract(h.scale(input.dot(h)));
        }
        if (!player.onGround()) {
            motion = pump(motion, across).scale(DAMPING);
        }
        double speed = motion.dot(dir);
        if (push != 0.0 && speed * Math.signum(push) < PUSH_SPEED) {
            motion = motion.add(dir.scale(push * PUSH));
            speed = motion.dot(dir);
        }
        double rubbed = Math.signum(speed) * Math.max(0.0, Math.abs(speed) - LINE_FRICTION);
        double slowed = Math.clamp(rubbed * LINE_DRAG, -LINE_MAX_SPEED, LINE_MAX_SPEED);
        motion = motion.add(dir.scale(slowed - speed));
        player.setDeltaMovement(cap(motion));
        tether(player, line.point(SkyHooks.harnessPoint(player)), rope);
        return line;
    }

    public static ZiplineRide fly(Player player, Level level, ZiplineRide line, double rope) {
        Vec3 harness = SkyHooks.harnessPoint(player);
        double t = ZiplineRide.along(line.start(), line.end(), harness);
        Optional<ZiplineRide> next = Optional.empty();
        if (t > 1.0) {
            BlockPos end = line.to();
            next = ZiplineRide.next(level, end, line.from()).map(other -> new ZiplineRide(end, other));
        } else if (t < 0.0) {
            BlockPos end = line.from();
            next = ZiplineRide.next(level, end, line.to()).map(other -> new ZiplineRide(end, other));
        }
        ZiplineRide held = line;
        if (next.isPresent() && next.get().point(harness).distanceTo(harness) < line.point(harness).distanceTo(harness) - NEARER) {
            held = next.get();
        }
        tether(player, held.point(harness), rope);
        return held;
    }

    private static Vec3 redirect(Vec3 motion, Vec3 from, Vec3 to) {
        double speed = motion.dot(from);
        return motion.subtract(from.scale(speed)).add(to.scale(speed));
    }

    public static Vec3 side(float yaw) {
        double radians = Math.toRadians(yaw);
        double x = Math.sin(radians);
        double z = -Math.cos(radians);
        double longest = Math.max(Math.abs(x), Math.abs(z));
        return new Vec3(x / longest, 0.0, z / longest);
    }

    public static boolean sideLocked(float progress) {
        return progress > SIDE_PHASE;
    }

    public static Vec3 grabTarget(BlockPos hook, float progress, Vec3 side) {
        double f = Math.clamp(progress, 0.0, 1.0);
        double low = hook.getY() - GRAB_LOW;
        double top = hook.getY() + 1.0;
        double out;
        double y;
        if (f <= SIDE_PHASE) {
            out = GRAB_SIDE * f / SIDE_PHASE;
            y = low;
        } else if (f < TOP_PHASE) {
            out = GRAB_SIDE;
            y = low + (top - low) * (f - SIDE_PHASE) / (TOP_PHASE - SIDE_PHASE);
        } else {
            out = GRAB_SIDE * (1.0 - f) / (1.0 - TOP_PHASE);
            y = top;
        }
        return new Vec3(hook.getX() + 0.5 + side.x * out, y, hook.getZ() + 0.5 + side.z * out);
    }

    public static float grab(Player player, BlockPos hook, float progress, float pitch, Vec3 side) {
        float wanted = Math.clamp(pitch / 90.0F, 0.0F, 1.0F);
        float next = progress + Math.clamp(wanted - progress, -GRAB_RATE, GRAB_RATE);
        Vec3 delta = grabTarget(hook, next, side).subtract(player.position());
        if (delta.length() > GRAB_STEP) {
            delta = delta.normalize().scale(GRAB_STEP);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.move(MoverType.SELF, delta);
        if (next >= TOP_PHASE) {
            double before = player.getY();
            player.move(MoverType.SELF, new Vec3(0.0, -SETTLE, 0.0));
            if (!player.onGround()) {
                player.move(MoverType.SELF, new Vec3(0.0, before - player.getY(), 0.0));
            }
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        return next;
    }
}
