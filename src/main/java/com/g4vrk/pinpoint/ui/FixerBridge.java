package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.api.PinpointFixer;
import com.mojang.logging.LogUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Isolates optional providers during discovery and handoff. The saved note always
 * stays in the session, even if a provider throws before accepting ownership.
 */
final class FixerBridge {

    private static final Logger LOGGER = LogUtils.getLogger();
    static final @Nullable PinpointFixer PROVIDER = discover();

    private FixerBridge() {

    }

    private static @Nullable PinpointFixer discover() {

        try {
            for (final EntrypointContainer<PinpointFixer> entry : FabricLoader.getInstance()
                    .getEntrypointContainers("pinpoint-fixer", PinpointFixer.class)) {
                try {
                    return entry.getEntrypoint();
                } catch (final Throwable failure) {
                    warn(failure);
                }
            }
        } catch (final Throwable failure) {
            warn(failure);
        }
        return null;

    }

    static boolean handOff(final @NotNull PinpointFixer fixer, final int number, final @NotNull Runnable closeEditor) {

        final PinpointCapture capture;
        try {
            capture = PinpointCapture.begin();
        } catch (final RuntimeException | LinkageError failure) {
            warn(failure);
            return false;
        }
        try {
            closeEditor.run();
            fixer.fix(capture, number);
            return true;
        } catch (final Throwable failure) {
            capture.close();
            warn(failure);
            return false;
        }

    }

    private static void warn(final @NotNull Throwable failure) {

        if (failure instanceof VirtualMachineError fatal) {
            throw fatal;
        }
        LOGGER.warn("Pinpoint fixer unavailable ({})", failure.getClass().getName());

    }

}
