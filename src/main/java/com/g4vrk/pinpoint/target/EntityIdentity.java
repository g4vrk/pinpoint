package com.g4vrk.pinpoint.target;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Retains explicit client-visible IDs. A display name or a runtime entity ID
 * alone cannot identify a server's NPC or hologram.
 */
final class EntityIdentity {

    private static final Pattern LABEL = Pattern.compile("(?i)(npc|hologram)(?:[_-]?id)?[:=]([\\w.:-]+)");

    private EntityIdentity() {

    }

    static void describe(final @NotNull Entity entity, final @NotNull Map<String, String> details) {

        details.put("type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        details.put("id", Integer.toString(entity.getId()));
        for (final String label : entity.entityTags()) {
            final Matcher match = LABEL.matcher(label);
            if (match.matches()) {
                details.put(match.group(1).equalsIgnoreCase("npc") ? "npcId" : "hologramId", match.group(2));
            }
        }

    }

    static void stored(final @NotNull CompoundTag data, final @NotNull Map<String, String> details) {

        for (final String key : data.keySet()) {
            final String name = key.replace("_", "").replace("-", "");
            if (!name.equalsIgnoreCase("npcId") && !name.equalsIgnoreCase("hologramId")) {
                continue;
            }
            final Tag tag = data.get(key);
            if (tag != null) {
                final String value = tag.asString().or(() -> tag.asNumber().map(Object::toString)).orElse("");
                if (!value.isBlank()) {
                    details.putIfAbsent(name.equalsIgnoreCase("npcId") ? "npcId" : "hologramId", value);
                }
            }
        }

    }

}
