package dev.leialoha.mods.sli.platform;

import java.util.LinkedHashSet;
import java.util.Set;

public final class CloudHoles {
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private CloudHoles() {
    }

    public static Set<CloudLayout.Cell> enclosed(Set<CloudLayout.Cell> covered) {
        Set<CloudLayout.Cell> holes = new LinkedHashSet<>();
        for (CloudLayout.Cell cell : covered) {
            for (int[] side : SIDES) {
                CloudLayout.Cell candidate = new CloudLayout.Cell(cell.x() + side[0], cell.z() + side[1]);
                if (!covered.contains(candidate) && surrounded(candidate, covered)) {
                    holes.add(candidate);
                }
            }
        }
        return holes;
    }

    private static boolean surrounded(CloudLayout.Cell cell, Set<CloudLayout.Cell> covered) {
        for (int[] side : SIDES) {
            if (!covered.contains(new CloudLayout.Cell(cell.x() + side[0], cell.z() + side[1]))) {
                return false;
            }
        }
        return true;
    }
}
