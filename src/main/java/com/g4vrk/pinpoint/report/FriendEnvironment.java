package com.g4vrk.pinpoint.report;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * A bounded snapshot of loaded blocks and visible slots, detached from the client thread.
 */
record FriendEnvironment(@NotNull List<Block> blocks, @NotNull String menu, @NotNull List<Item> slots) {

    private static final int RADIUS = 3;
    private static final int MAX_SLOTS = 512;

    static @NotNull FriendEnvironment capture(final @NotNull Minecraft client, final @Nullable Screen screen) {

        final List<Block> blocks = new ArrayList<>();
        if (client.level != null && client.player != null) {
            final BlockPos center = client.player.blockPosition();
            final BlockPos min = center.offset(-RADIUS, -RADIUS, -RADIUS);
            final BlockPos max = center.offset(RADIUS, RADIUS, RADIUS);
            for (final BlockPos pos : BlockPos.betweenClosed(min, max)) {
                if (!client.level.isLoaded(pos)) {
                    continue;
                }
                final BlockState state = client.level.getBlockState(pos);
                if (!state.isAir()) {
                    final String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                    blocks.add(new Block(pos.getX(), pos.getY(), pos.getZ(), id));
                }
            }
        }

        final List<Item> slots = new ArrayList<>();
        if (screen instanceof AbstractContainerScreen<?> container) {
            for (final Slot slot : container.getMenu().slots) {
                if (slots.size() >= MAX_SLOTS) {
                    break;
                }
                if (!slot.isActive()) {
                    continue;
                }
                final ItemStack stack = slot.getItem();
                if (!stack.isEmpty()) {
                    final String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                    slots.add(new Item(slot.index, id, stack.getCount(), stack.getHoverName().getString(256)));
                }
            }
        }
        final String menu = screen == null ? "" : screen.getTitle().getString(256);
        return new FriendEnvironment(blocks, menu, slots);

    }

    @NotNull FriendEnvironment redact(final @NotNull UnaryOperator<String> mask) {

        final List<Item> items = slots.stream()
                .map(item -> new Item(item.slot(), item.id(), item.count(), mask.apply(item.name())))
                .toList();
        return new FriendEnvironment(blocks, mask.apply(menu), items);

    }

    record Block(int x, int y, int z, @NotNull String id) {

    }

    record Item(int slot, @NotNull String id, int count, @NotNull String name) {

    }

}
