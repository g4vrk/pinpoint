package com.g4vrk.pinpoint.target;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Intersects the rendered camera ray with block outlines and interpolated entity bounds.
 */
final class WorldPicker {

    private WorldPicker() {

    }

    static @Nullable Target pick(
            final @NotNull Minecraft client,
            final int x,
            final int y,
            final boolean snapshot
    ) {

        final WorldView.Ray ray = WorldView.ray(client, x, y);
        final ClientLevel level = client.level;
        final Entity camera = client.getCameraEntity();
        if (ray == null || level == null || camera == null) {
            return null;
        }

        final BlockHitResult block = level.clip(new ClipContext(ray.start(), ray.end(), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, camera));
        final boolean hit = block.getType() == HitResult.Type.BLOCK;
        final Vec3 end = hit ? block.getLocation() : ray.end();
        final AABB region = new AABB(ray.start(), end).inflate(2.0);
        double nearest = ray.start().distanceToSqr(end);
        Entity selected = null;
        Vec3 position = end;

        AABB selectedBox = null;
        for (final Entity entity : level.getEntities(ray.firstPerson() ? camera : null, region, WorldPicker::physical)) {
            final AABB bounds = bounds(entity, ray.tick()).inflate(entity.getPickRadius());
            final Vec3 point = bounds.contains(ray.start()) ? ray.start() : bounds.clip(ray.start(), end).orElse(null);
            if (point == null) {
                continue;
            }

            final double distance = ray.start().distanceToSqr(point);
            if (distance < nearest) {
                selected = entity;
                selectedBox = bounds;
                position = point;
                nearest = distance;
            }
        }

        for (final HologramPicker.Bounds hologram : HologramPicker.visible(level, ray)) {
            final AABB box = hologram.box();
            final Vec3 point = box.contains(ray.start()) ? ray.start() : box.clip(ray.start(), end).orElse(null);
            if (point == null || ray.start().distanceToSqr(point) >= nearest) {
                continue;
            }
            final Entity entity = level.getEntity(hologram.id());
            if (entity != null && HologramPicker.supports(entity)) {
                selected = entity;
                selectedBox = box;
                position = point;
                nearest = ray.start().distanceToSqr(point);
            }
        }

        if (selected == null && !hit) {
            return null;
        }

        final Map<String, String> details = new LinkedHashMap<>();
        final String dimension = level.dimension().identifier().toString();
        final BlockPos pos = selected == null ? block.getBlockPos() : selected.blockPosition();
        if (!snapshot) {
            if (selected != null) {
                final String label = HologramPicker.supports(selected) ? HologramPicker.describe(selected, null) : selected.getName().getString();
                return new Target("entity", label, x, y, 1, 1, details, position, dimension, selectedBox);
            }
            final BlockState state = level.getBlockState(pos);
            final VoxelShape shape = state.getShape(level, pos);
            final AABB box = shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
            return new Target("block", state.getBlock().getName().getString(), x, y, 1, 1, details, position, dimension, box);
        }
        details.put("dimension", dimension);
        details.put("position", pos.toShortString());
        level.getBiome(pos).unwrapKey().ifPresent(key -> details.put("biome", key.identifier().toString()));

        if (selected != null) {
            describeEntity(selected, details);
            final WorldAnchor anchor = follow(selected.getUUID(), position.subtract(selected.getPosition(ray.tick())));
            final String label = HologramPicker.supports(selected) ? HologramPicker.describe(selected, details) : selected.getName().getString();
            return new Target("entity", label, x, y, 1, 1, details, position, dimension, null, anchor);
        }

        final BlockState state = level.getBlockState(pos);
        details.put("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        details.put("blockstate", state.toString());
        details.put("face", block.getDirection().getName());
        final BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null) {
            details.put("blockEntity", String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType())));
            try {
                details.put("nbt", entity.saveWithFullMetadata(level.registryAccess()).toString());
            } catch (final RuntimeException exception) {
                details.put("nbtError", exception.getClass().getSimpleName());
            }
        }

        final WorldAnchor anchor = (current, tick) -> current.isLoaded(pos) && current.getBlockState(pos).is(state.getBlock()) ? end : null;
        return new Target("block", state.getBlock().getName().getString(), x, y, 1, 1, details, position, dimension, null, anchor);

    }

    private static @NotNull WorldAnchor follow(final @NotNull UUID id, final @NotNull Vec3 offset) {

        return (level, tick) -> {
            final Entity entity = level.getEntity(id);
            if (entity == null || !selectable(entity)) {
                return null;
            }
            final Minecraft client = Minecraft.getInstance();
            if (entity == client.getCameraEntity() && client.options.getCameraType().isFirstPerson()) {
                return null;
            }
            return entity.getPosition(tick).add(offset);
        };

    }

    private static boolean selectable(final @NotNull Entity entity) {

        if (entity.isSpectator() || entity.isRemoved() || !entity.isAlive()) {
            return false;
        }
        if (HologramPicker.supports(entity)) {
            return true;
        }
        if (!entity.isPickable() && !(entity instanceof ItemEntity)) {
            return false;
        }
        final Player viewer = Minecraft.getInstance().player;
        return viewer == null || !entity.isInvisibleTo(viewer);

    }

    private static boolean physical(final @NotNull Entity entity) {

        return !HologramPicker.supports(entity) && selectable(entity);

    }

    private static @NotNull AABB bounds(final @NotNull Entity entity, final float tick) {

        return entity.getBoundingBox().move(entity.getPosition(tick).subtract(entity.position()));

    }

    private static void describeEntity(final @NotNull Entity entity, final @NotNull Map<String, String> details) {

        EntityIdentity.describe(entity, details);
        details.put("name", entity.getName().getString());
        if (entity instanceof Player) {
            return;
        }
        details.put("uuid", entity.getUUID().toString());
        details.put("visible", Boolean.toString(!entity.isInvisible()));
        details.put("coordinates", entity.position().toString());

        if (entity instanceof LivingEntity living) {
            details.put("health", Float.toString(living.getHealth()));
            for (final EquipmentSlot slot : EquipmentSlot.values()) {
                final ItemStack gear = living.getItemBySlot(slot);
                if (!gear.isEmpty()) {
                    details.put("gear." + slot.getName(), BuiltInRegistries.ITEM.getKey(gear.getItem()) + " × " + gear.getCount() + " " + gear.getHoverName().getString());
                }
            }
        } else if (entity instanceof ItemEntity item) {
            ItemDetails.describe(item.getItem(), details);
        }

        try {
            final TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
            entity.saveWithoutId(output);
            final CompoundTag data = output.buildResult();
            details.put("nbt", data.toString());
            EntityIdentity.stored(data, details);
            data.getCompound(Entity.TAG_DATA).ifPresent(custom -> EntityIdentity.stored(custom, details));
        } catch (final RuntimeException exception) {
            details.put("nbtError", exception.getClass().getSimpleName());
        }

    }

}
