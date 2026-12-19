package com.g4vrk.pinpoint.target;

import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Identifies a continuous view, ignoring render bobbing and sub-pixel jitter.
 * Compares against the last accepted pose so slow movement still accumulates.
 */
final class CameraRevision {

    private Vec3 position = Vec3.ZERO;
    private float yaw;
    private float pitch;
    private float zoom;
    private boolean firstPerson;
    private long revision;

    long value() {

        return revision;

    }

    void update(final @NotNull CameraRenderState state, final boolean changedLevel) {

        if (!state.initialized || state.isPanoramicMode) {
            if (changedLevel) {
                revision++;
            }
            return;
        }
        final float scale = state.projectionMatrix.m11();
        if (changedLevel || position.distanceToSqr(state.pos) > 0.0001 || Math.abs(yaw - state.yRot) > 0.1f
                || Math.abs(pitch - state.xRot) > 0.1f || Math.abs(zoom - scale) > 0.005f || firstPerson != state.isFirstPerson) {
            position = state.pos;
            yaw = state.yRot;
            pitch = state.xRot;
            zoom = scale;
            firstPerson = state.isFirstPerson;
            revision++;
        }

    }

}
