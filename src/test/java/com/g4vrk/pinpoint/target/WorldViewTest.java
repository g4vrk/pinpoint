package com.g4vrk.pinpoint.target;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Checks camera-relative GUI coordinates without creating a Minecraft window.
 */
final class WorldViewTest {

    private final Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(90), 2, 0.05f, 100);

    @Test
    void tracksTheWorldWhenTheCameraMovesOrTurns() {

        final Vec3 hit = new Vec3(100, 65, -10);
        final Vec3 offset = hit.subtract(100, 65, 0);
        assertEquals(new Point(200, 100, 10), WorldView.project(offset, projection, 400, 200));
        final Point shifted = WorldView.project(hit.subtract(105, 65, 0), projection, 400, 200);
        assertNotNull(shifted);
        assertEquals(150, shifted.x(), 1);
        assertNull(WorldView.project(offset, projection.rotateY((float) Math.PI), 400, 200));

    }

    @Test
    void rejectsOffScreenAndInvalidHitsInsteadOfClampingToTheEdge() {

        assertNull(WorldView.project(new Vec3(25, 0, -10), projection, 400, 200));
        assertNull(WorldView.project(new Vec3(0, -15, -10), projection, 400, 200));
        assertNull(WorldView.project(Vec3.ZERO, projection, 400, 200));
        assertNull(WorldView.project(new Vec3(Double.NaN, 0, -1), projection, 400, 200));

    }

}
