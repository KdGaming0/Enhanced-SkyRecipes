package com.github.kdgaming0.skyrecipes.mixin.client;

import com.github.kdgaming0.skyrecipes.client.hypixel.SupercraftBackButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=26.4 {
/*import net.minecraft.client.gui.components.inventory.SlotWidget;
*///?}
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders and handles the client-side "Go Back → To Sack of Sacks" button placed
 * to the right of the {@code Close} barrier in Hypixel's Supercraft recipe menu.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class SupercraftBackButtonMixin {

    @Shadow
    @Final
    protected AbstractContainerMenu menu;

    //? if >=26.4 {
    /*@Shadow
    protected abstract @Nullable SlotWidget getHoveredSlot();

    @Inject(
            method = "updateQuickCrafting(Lnet/minecraft/client/gui/components/inventory/SlotWidget;)V",
            at = @At("TAIL")
    )
    private void skyrecipes$renderSupercraftSacksButton(SlotWidget slotWidget, CallbackInfo ci) {
        if (slotWidget != null && SupercraftBackButton.isSacksButtonSlot(this.menu, slotWidget.slot())) {
            slotWidget.overrideItemToRender(SupercraftBackButton.buttonIcon(), null);
        }
    }

    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At("TAIL")
    )
    private void skyrecipes$renderSupercraftSacksTooltip(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        SlotWidget hovered = this.getHoveredSlot();
        if (hovered != null
                && this.menu.getCarried().isEmpty()
                && SupercraftBackButton.isSacksButtonSlot(this.menu, hovered.slot())) {
            graphics.setComponentTooltipForNextFrame(
                    Minecraft.getInstance().font,
                    SupercraftBackButton.buttonTooltip(),
                    graphics.mouseX(),
                    graphics.mouseY());
        }
    }

    @Inject(
            method = "slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void skyrecipes$handleSupercraftSacksClick(SlotWidget slotWidget, int slotId, int button,
                                                       ContainerInput input, CallbackInfo ci) {
        if (slotWidget != null && SupercraftBackButton.isSacksButtonSlot(this.menu, slotWidget.slot())) {
            SupercraftBackButton.onClick();
            ci.cancel();
        }
    }
    *///?} else {
    @Shadow
    @Nullable
    protected Slot hoveredSlot;

    @Shadow
    protected int imageWidth;

    @Inject(
            method = "extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/inventory/Slot;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void skyrecipes$renderSupercraftSacksButton(GuiGraphicsExtractor graphics, Slot slot,
                                                        int mouseX, int mouseY, CallbackInfo ci) {
        if (SupercraftBackButton.isSacksButtonSlot(this.menu, slot)) {
            graphics.fakeItem(SupercraftBackButton.buttonIcon(), slot.x, slot.y,
                    slot.x + slot.y * this.imageWidth);
            ci.cancel();
        }
    }

    @Inject(
            method = "extractTooltip(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void skyrecipes$renderSupercraftSacksTooltip(GuiGraphicsExtractor graphics,
                                                         int mouseX, int mouseY, CallbackInfo ci) {
        if (this.hoveredSlot != null
                && this.menu.getCarried().isEmpty()
                && SupercraftBackButton.isSacksButtonSlot(this.menu, this.hoveredSlot)) {
            graphics.setComponentTooltipForNextFrame(
                    Minecraft.getInstance().font,
                    SupercraftBackButton.buttonTooltip(),
                    mouseX,
                    mouseY);
            ci.cancel();
        }
    }

    @Inject(
            method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void skyrecipes$handleSupercraftSacksClick(Slot slot, int slotId, int button,
                                                       ContainerInput input, CallbackInfo ci) {
        if (SupercraftBackButton.isSacksButtonSlot(this.menu, slot)) {
            SupercraftBackButton.onClick();
            ci.cancel();
        }
    }
    //?}
}
