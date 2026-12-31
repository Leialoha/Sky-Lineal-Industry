package dev.leialoha.mods.sli.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CloudHolesTest {
    private static Set<CloudLayout.Cell> square(int size) {
        Set<CloudLayout.Cell> cells = new HashSet<>();
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                cells.add(new CloudLayout.Cell(x, z));
            }
        }
        return cells;
    }

    @Test
    void fillsACellWithCloudOnAllFourSides() {
        Set<CloudLayout.Cell> cells = square(3);
        cells.remove(new CloudLayout.Cell(1, 1));
        assertEquals(Set.of(new CloudLayout.Cell(1, 1)), CloudHoles.enclosed(cells));
    }

    @Test
    void fillsAHoleWithOpenCorners() {
        Set<CloudLayout.Cell> cells = new HashSet<>(Set.of(new CloudLayout.Cell(1, 0), new CloudLayout.Cell(0, 1),
                new CloudLayout.Cell(2, 1), new CloudLayout.Cell(1, 2)));
        assertEquals(Set.of(new CloudLayout.Cell(1, 1)), CloudHoles.enclosed(cells));
    }

    @Test
    void leavesEdgeNotchesAndWideGapsOpen() {
        Set<CloudLayout.Cell> notch = square(3);
        notch.remove(new CloudLayout.Cell(1, 0));
        assertEquals(Set.of(), CloudHoles.enclosed(notch));
        Set<CloudLayout.Cell> gap = square(4);
        gap.remove(new CloudLayout.Cell(1, 1));
        gap.remove(new CloudLayout.Cell(2, 1));
        assertEquals(Set.of(), CloudHoles.enclosed(gap));
    }
}
