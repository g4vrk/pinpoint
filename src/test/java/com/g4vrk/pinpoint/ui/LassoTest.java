package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.target.Target;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Selection is based on the actual path, including when the cursor returns to its start.
 */
final class LassoTest {

    @Test
    void distinguishesClickJitterFromClosedLoopAndChoosesCentralBlock() {

        final Lasso path = new Lasso();
        path.start(0, 0);
        path.add(2, 3);
        assertFalse(path.moved());
        path.add(70, 0);
        path.add(70, 70);
        path.add(0, 70);
        path.add(0, 0);
        assertTrue(path.moved());
        assertEquals(hit("block", 35, 35), path.select((x, y, snapshot) -> hit("block", x, y)));

    }

    @Test
    void foregroundEntityWinsOverBackgroundAndIsTheOnlySnapshot() {

        final Lasso path = new Lasso();
        path.start(35, 0);
        path.add(70, 35);
        path.add(35, 70);
        path.add(0, 35);
        final List<Target> snapshots = new ArrayList<>();
        final Target selected = path.select((x, y, snapshot) -> {
            final Target target = hit(x == 45 && y == 35 ? "entity" : "block", x, y);
            if (snapshot) {
                snapshots.add(target);
            }
            return target;
        });
        assertEquals(hit("entity", 45, 35), selected);
        assertEquals(List.of(selected), snapshots);
        assertFalse(path.contains(3, 3));

    }

    @Test
    void skipsExcludedCenterOfConcaveShapeAndFindsWidget() {

        final Lasso path = new Lasso();
        path.start(0, 0);
        path.add(70, 0);
        path.add(70, 20);
        path.add(20, 20);
        path.add(20, 70);
        path.add(0, 70);
        assertFalse(path.contains(35, 35));
        assertTrue(path.contains(15, 35));
        final Target selected = path.select((x, y, snapshot) -> {
            assertTrue(x < 20 || y < 20);
            return hit(x == 15 && y == 35 ? "widget" : "point", x, y);
        });
        assertEquals(hit("widget", 15, 35), selected);

    }

    @Test
    void lineDoesNotEncloseAnyHit() {

        final Lasso path = new Lasso();
        path.start(2, 4);
        path.add(48, 4);
        assertNull(path.select((x, y, snapshot) -> hit("widget", x, y)));

    }

    private static @NotNull Target hit(final @NotNull String kind, final int x, final int y) {

        return new Target(kind, kind, x, y, 1, 1, Map.of(), null, "");

    }

}
