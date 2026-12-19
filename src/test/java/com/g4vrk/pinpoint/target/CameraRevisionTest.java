package com.g4vrk.pinpoint.target;

import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Verifies that a screen drawing cannot return after a camera change.
 */
final class CameraRevisionTest {

    private final CameraRevision view = new CameraRevision();
    private final CameraRenderState camera = new CameraRenderState();

    @Test
    void tracksSlowMovementAndIgnoresJitter() {

        camera.initialized = true;
        camera.pos = Vec3.ZERO;
        view.update(camera, true);
        final long original = view.value();
        camera.pos = new Vec3(0.006, 0, 0);
        view.update(camera, false);
        assertEquals(original, view.value());
        camera.pos = new Vec3(0.012, 0, 0);
        view.update(camera, false);
        assertNotEquals(original, view.value());

    }

    @Test
    void expiresWhenTheWindowAspectChangesWithoutVerticalZoom() {

        camera.initialized = true;
        camera.pos = Vec3.ZERO;
        view.update(camera, true);
        final long original = view.value();
        camera.projectionMatrix.m00(0.75f);
        view.update(camera, false);
        view.update(camera, false);
        assertEquals(original + 1, view.value());

    }

    @Test
    void expiresOnTurnsZoomPerspectiveAndWorldChanges() {

        camera.initialized = true;
        camera.pos = Vec3.ZERO;
        view.update(camera, true);
        final long original = view.value();
        camera.yRot = 90;
        view.update(camera, false);
        camera.yRot = 0;
        view.update(camera, false);
        camera.xRot = 10;
        view.update(camera, false);
        camera.projectionMatrix.m11(2);
        view.update(camera, false);
        camera.isFirstPerson = !camera.isFirstPerson;
        view.update(camera, false);
        view.update(camera, true);
        assertEquals(original + 6, view.value());

    }

}
