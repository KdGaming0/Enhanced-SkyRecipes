package com.github.kdgaming0.skyrecipes.mixin.client;

import com.github.kdgaming0.skyrecipes.client.hypixel.SupercraftBackButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
}
