package com.g4vrk.pinpoint.target;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Resolves a saved hit on the client thread without retaining the level or entity.
 */
@FunctionalInterface
interface WorldAnchor {

    @Nullable Vec3 resolve(final @NotNull ClientLevel level, final float tick);

}
