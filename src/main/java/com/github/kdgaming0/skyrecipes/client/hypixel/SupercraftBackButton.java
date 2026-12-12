package com.github.kdgaming0.skyrecipes.client.hypixel;

import com.github.kdgaming0.skyrecipes.client.config.SkyRecipesConfig;
import com.github.kdgaming0.skyrecipes.core.util.TextUtil;
import com.github.kdgaming0.skyrecipes.rrv.recipe.util.ClientCommandSender;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Adds a dedicated client-side "Back to Sack of Sacks" button in slot 50
 * (immediately to the right of the {@code Close} barrier in slot 49) on
 * Hypixel SkyBlock's {@code /viewrecipe} (Supercraft) chest menu.
 */
public final class SupercraftBackButton {

    private static final int EXPECTED_ROWS = 6;
    private static final int EXPECTED_SLOTS = EXPECTED_ROWS * 9;
    private static final int BACK_BUTTON_SLOT = 48;
    private static final int CLOSE_BUTTON_SLOT = 49;
    private static final int SACKS_BUTTON_SLOT = 50;
    private static final int CRAFTING_TABLE_SLOT = 23;
    private static final int SUPERCRAFT_UPPER_SLOT = 14;
    private static final int SUPERCRAFT_LOWER_SLOT = 32;

    private static final ItemStack BUTTON_ICON = new ItemStack(Items.BUNDLE);
    private static final List<Component> BUTTON_TOOLTIP = List.of(
            Component.literal("Go Back").withStyle(ChatFormatting.GREEN),
            Component.literal("To Sack of Sacks").withStyle(ChatFormatting.GRAY)
    );

    private SupercraftBackButton() {
    }

    public static ItemStack buttonIcon() {
        return BUTTON_ICON;
    }

    public static List<Component> buttonTooltip() {
        return BUTTON_TOOLTIP;
    }

    /**
     * Returns {@code true} when {@code slot} is the filler slot immediately right of
     * the {@code Close} button in Hypixel's Supercraft recipe menu and the feature
     * is enabled in config.
     */
    public static boolean isSacksButtonSlot(AbstractContainerMenu menu, @Nullable Slot slot) {
        if (!SkyRecipesConfig.supercraftBackToSacks) {
            return false;
        }
        if (slot == null || !(menu instanceof ChestMenu chestMenu) || chestMenu.getRowCount() != EXPECTED_ROWS) {
            return false;
        }
        Container container = chestMenu.getContainer();
        if (slot.container != container || slot.getContainerSlot() != SACKS_BUTTON_SLOT) {
            return false;
        }
        if (container.getContainerSize() < EXPECTED_SLOTS) {
            return false;
        }
        if (!isFillerSlot(container.getItem(SACKS_BUTTON_SLOT))) {
            return false;
        }
        return isSupercraftRecipeMenu(container);
    }

    public static void onClick() {
        ClientCommandSender.send("sacks");
    }

    private static boolean isSupercraftRecipeMenu(Container container) {
        ItemStack back = container.getItem(BACK_BUTTON_SLOT);
        if (!back.is(Items.ARROW) || !"Go Back".equals(cleanName(back))) {
            return false;
        }
        ItemStack close = container.getItem(CLOSE_BUTTON_SLOT);
        if (!close.is(Items.BARRIER) || !"Close".equals(cleanName(close))) {
            return false;
        }
        return isCraftingTableMarker(container.getItem(CRAFTING_TABLE_SLOT))
                || isSupercraftMarker(container.getItem(SUPERCRAFT_LOWER_SLOT))
                || isSupercraftMarker(container.getItem(SUPERCRAFT_UPPER_SLOT));
    }

    private static boolean isCraftingTableMarker(ItemStack stack) {
        return stack.is(Items.CRAFTING_TABLE)
                && "Crafting Table".equalsIgnoreCase(cleanName(stack));
    }

    private static boolean isSupercraftMarker(ItemStack stack) {
        return stack.is(Items.DIAMOND_PICKAXE)
                && cleanName(stack).toLowerCase(Locale.ROOT).contains("supercraft");
    }

    private static boolean isFillerSlot(ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        return stack.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof StainedGlassPaneBlock
                && cleanName(stack).isEmpty();
    }

    private static String cleanName(ItemStack stack) {
        if (stack.isEmpty()) {
            return "";
        }
        return TextUtil.stripColorCodes(stack.getHoverName().getString());
    }
}
