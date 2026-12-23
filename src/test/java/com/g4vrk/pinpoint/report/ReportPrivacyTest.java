package com.g4vrk.pinpoint.report;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Checks the one text filter that every shared frame, packet and archive passes through.
 */
final class ReportPrivacyTest {

    private static final Path ROOT = Path.of("pinpoint-profile");

    @Test
    void serverHostIsMaskedWithAndWithoutPort() {

        final UnaryOperator<String> mask = ReportPrivacy.filter(ROOT, "play.example.test:25565", List.of());
        assertEquals("join [server] or [server]", mask.apply("join play.example.test:25565 or PLAY.example.TEST"));

    }

    @Test
    void ipv4AddressWithPortIsMasked() {

        final UnaryOperator<String> mask = ReportPrivacy.filter(ROOT, "", List.of());
        assertEquals("connect [ip].", mask.apply("connect 192.0.2.1:25565."));

    }

    @Test
    void bracketedIpv6AddressWithPortIsMasked() {

        final UnaryOperator<String> mask = ReportPrivacy.filter(ROOT, "", List.of());
        assertEquals("[ip]", mask.apply("[2001:db8::1]:25565"));

    }

    @Test
    void playerNamesAreMaskedCaseInsensitivelyAsWholeWords() {

        final UnaryOperator<String> mask = ReportPrivacy.filter(ROOT, "", List.of("Mira42"));
        assertEquals("[player] and [player]!", mask.apply("mira42 and MIRA42!"));

    }

    @Test
    void privateUrlIsReplacedWhole() {

        final UnaryOperator<String> mask = ReportPrivacy.filter(ROOT, "", List.of());
        assertEquals("open [url] now", mask.apply("open https://example.test/a?b=1 now"));

    }

    @Test
    void windowsProfileFolderIsMaskedAndTheRestOfThePathKept() {

        final UnaryOperator<String> mask = ReportPrivacy.filter(ROOT, "", List.of());
        assertEquals("[home]\\AppData", mask.apply("C:\\Users\\Ivan\\AppData"));

    }

    @Test
    void windowsProfileWithSpaceInNameDoesNotLeakTheRest() {

        final UnaryOperator<String> mask = ReportPrivacy.filter(ROOT, "", List.of());
        assertFalse(mask.apply("C:\\Users\\Ivan Petrov\\AppData").contains("Petrov"));

    }

    @Test
    void redactKeepsRegistryIdentifiersAndMasksOtherTargetValues() {

        final Entry note = new Entry(1, "block", "yellow", "Mira42 here", Map.of("block", "minecraft:stone", "label", "Mira42"));
        final Report redacted = ReportPrivacy.redact(report(note), ReportPrivacy.filter(ROOT, "", List.of("Mira42")));
        final Entry result = redacted.notes().getFirst();
        assertEquals("minecraft:stone", result.target().get("block"));
        assertEquals("[player]", result.target().get("label"));
        assertEquals("[player] here", result.comment());

    }

    @Test
    void registryKeyWithNonIdentifierValueIsMasked() {

        final Entry note = new Entry(1, "block", "yellow", "", Map.of("block", "Mira42"));
        final Report redacted = ReportPrivacy.redact(report(note), ReportPrivacy.filter(ROOT, "", List.of("Mira42")));
        assertEquals("[player]", redacted.notes().getFirst().target().get("block"));

    }

    private static @NotNull Report report(final @NotNull Entry note) {

        return new Report(Map.of(), List.of(), List.of(note), List.of(), List.of());

    }

}
