package dev.leialoha.mods.sli.weight;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class CloudLoadTest {
    @Test
    void underCapacityNothingSinks() {
        assertEquals(0, CloudLoad.sinkCount(List.of(3, 3, 3), 64));
        assertEquals(0, CloudLoad.sinkCount(List.of(), 64));
        assertEquals(0, CloudLoad.sinkCount(List.of(32, 32), 64));
    }

    @Test
    void sinksJustEnoughFromTheBottom() {
        assertEquals(1, CloudLoad.sinkCount(List.of(6, 6, 6), 16));
        assertEquals(1, CloudLoad.sinkCount(List.of(20, 3, 3), 10));
        assertEquals(3, CloudLoad.sinkCount(List.of(1, 1, 1, 20), 20));
        assertEquals(4, CloudLoad.sinkCount(List.of(1, 1, 1, 20), 18));
        assertEquals(4, CloudLoad.sinkCount(List.of(20, 20, 20, 20), 0));
    }
}
