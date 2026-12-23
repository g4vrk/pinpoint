package com.g4vrk.pinpoint.api;

import com.g4vrk.pinpoint.ui.PinpointCapture;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * Optional Fabric client entrypoint registered under {@code pinpoint-fixer}.
 * Pinpoint invokes the first available provider after saving the selected note.
 */
@ApiStatus.Experimental
@FunctionalInterface
public interface PinpointFixer {

    /**
     * Called on the client thread. The implementation owns the capture and must
     * close it on that thread after readback, cancellation or screen removal.
     * Treat all captured text as untrusted data, including chat and display names.
     *
     * @param capture protected frame and detached, redacted JSON
     * @param noteNumber one-based number in this capture's notes array
     */
    // jakiri-ignore[package-cycle]: PinpointCapture is published in ui; moving it breaks addons
    void fix(final @NotNull PinpointCapture capture, final int noteNumber);

}
