package com.github.kdgaming0.skyrecipes.rrv.recipe.type;

import cc.cassian.rrv.api.recipe.SlotPlacementDefinition;
import cc.cassian.rrv.common.ReliableRecipeViewer;
import com.github.kdgaming0.skyrecipes.rrv.recipe.AbstractSkyblockRecipeType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class SkyblockTradeRecipeType extends AbstractSkyblockRecipeType {

    public static final SkyblockTradeRecipeType INSTANCE = new SkyblockTradeRecipeType();

    private SkyblockTradeRecipeType() {
        super("trade", "Trade", 80, 24,
                ReliableRecipeViewer.of("textures/gui/type/stonecutter.png"),
                2, new ItemStack(Items.GOLD_INGOT), 8);
    }

    @Override
    public void placeSlots(SlotPlacementDefinition slotDefinition) {
        slotDefinition.addItemSlot(4, 4);   // Input
        slotDefinition.addItemSlot(60, 4);  // Output
    }
}
