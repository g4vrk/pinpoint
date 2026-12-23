package com.g4vrk.pinpoint.report;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the text masking of a visible container snapshot without a game client.
 */
final class FriendEnvironmentTest {

    private static final Path ROOT = Path.of("pinpoint-profile");
    private static final FriendEnvironment.Block STONE = new FriendEnvironment.Block(1, 64, -3, "minecraft:stone");

    @Test
    void redactMasksSlotNamesAndMenuTitleWithPlayerNames() {

        final FriendEnvironment environment = new FriendEnvironment(List.of(), "Chest of Mira42", List.of(new FriendEnvironment.Item(4, "minecraft:diamond", 3, "Mira42's Gem")));
        final FriendEnvironment redacted = environment.redact(ReportPrivacy.filter(ROOT, "", List.of("Mira42")));
        assertEquals("Chest of [player]", redacted.menu());
        assertEquals("[player]'s Gem", redacted.slots().getFirst().name());

    }

    @Test
    void redactKeepsSlotIndexIdAndCountUntouched() {

        final FriendEnvironment environment = new FriendEnvironment(List.of(), "", List.of(new FriendEnvironment.Item(4, "minecraft:diamond", 3, "Gem")));
        final FriendEnvironment.Item item = environment.redact(ReportPrivacy.filter(ROOT, "", List.of())).slots().getFirst();
        assertEquals(4, item.slot());
        assertEquals("minecraft:diamond", item.id());
        assertEquals(3, item.count());

    }

    @Test
    void redactKeepsBlockPositionsAndIdentifiers() {

        final FriendEnvironment environment = new FriendEnvironment(List.of(STONE), "", List.of());
        assertEquals(List.of(STONE), environment.redact(ReportPrivacy.filter(ROOT, "", List.of("Mira42"))).blocks());

    }

    @Test
    void redactOfEmptySnapshotStaysEmpty() {

        final FriendEnvironment redacted = new FriendEnvironment(List.of(), "", List.of()).redact(ReportPrivacy.filter(ROOT, "", List.of("Mira42")));
        assertEquals("", redacted.menu());
        assertEquals(List.of(), redacted.slots());
        assertEquals(List.of(), redacted.blocks());

    }

}
