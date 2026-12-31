package dev.leialoha.mods.sli.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

public final class WebAim {
    public static final double DISTANCE = 10.0;
    private static final float[] ROWS = {24.0F, 43.0F, 62.0F};
    private static final float NUDGE = 10.0F;
    private static final int NUDGES = 36;
    private static final double APART = Math.cos(Math.toRadians(17.0));
    private static final double AIMED = Math.cos(Math.toRadians(8.5));

    private WebAim() {
    }

    public static float yaw(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    public static List<Vec3> place(List<Strand> strands) {
        List<Vec3> places = new ArrayList<>();
        for (Strand strand : strands) {
            places.add(free(strand.yaw(), places));
        }
        return places;
    }

    private static Vec3 free(float yaw, List<Vec3> taken) {
        for (int i = 0; i < NUDGES; i++) {
            float turn = NUDGE * ((i + 1) / 2) * (i % 2 == 0 ? 1.0F : -1.0F);
            for (float row : ROWS) {
                Vec3 direction = Vec3.directionFromRotation(-row, yaw + turn);
                if (taken.stream().allMatch(other -> other.dot(direction) < APART)) {
                    return direction;
                }
            }
        }
        return Vec3.directionFromRotation(-ROWS[0], yaw);
    }

    public static Optional<Strand> aimed(List<Strand> strands, Vec3 look) {
        List<Vec3> places = place(strands);
        Strand best = null;
        double closest = AIMED;
        for (int i = 0; i < places.size(); i++) {
            double facing = places.get(i).dot(look);
            if (facing > closest) {
                closest = facing;
                best = strands.get(i);
            }
        }
        return Optional.ofNullable(best);
    }
}
