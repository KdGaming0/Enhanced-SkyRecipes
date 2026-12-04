package com.github.kdgaming0.skyrecipes.mixin.overlay;

import cc.cassian.rrv.api.recipe.ItemView;
import com.github.kdgaming0.skyrecipes.rrv.overlay.ItemExclusionCache;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Serves {@code ItemView.isExcludedItem(ItemStack)} from {@link ItemExclusionCache}.
 *
 * <p>See that class for why the memo pays off and how both invalidation channels are
 * covered. This mixin only supplies the half that needs privileged access: the combined
 * size of the exclusion collections, which is the change signature for every
 * {@code excludeX} call.</p>
 *
 * <p><b>Version dependency:</b> the {@code @Shadow} fields are a hard dependency on RRV's
 * field names, the same class of coupling as {@code StackGroupManagerMixin}'s
 * {@code nameMatchedGroups} and {@code ClientRecipeCacheAccessor}'s {@code stackSensitives}.
 * Verified against RRV 9.0.0: {@code EXCLUDED_ITEMS} (now a list of predicates that also
 * holds every {@code excludeItemStack} entry, which replaced the old
 * {@code EXCLUDED_ITEM_STACKS}), {@code EXCLUDED_POTIONS} and {@code EXCLUDED_ENCHANTMENTS}
 * are all {@code private static final ArrayList}s with no remove or clear path.</p>
 */
@Mixin(value = ItemView.class, remap = false)
public class ItemViewExclusionCacheMixin {

    @Shadow
    @Final
    private static List<?> EXCLUDED_ITEMS;
    @Shadow
    @Final
    private static List<?> EXCLUDED_POTIONS;
    @Shadow
    @Final
    private static List<?> EXCLUDED_ENCHANTMENTS;

    @Unique
    private static int skyrecipes$exclusionSignature() {
        return EXCLUDED_ITEMS.size() + EXCLUDED_POTIONS.size() + EXCLUDED_ENCHANTMENTS.size();
    }

    @Inject(
            method = "isExcludedItem(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void skyrecipes$serveCachedVerdict(ItemStack stack,
                                                      CallbackInfoReturnable<Boolean> cir) {
        // Preserve RRV's own null exclusion without consulting the cache.
        if (stack == null) {
            return;
        }
        if (!ItemExclusionCache.checkSignature(skyrecipes$exclusionSignature())) {
            return;
        }
        Boolean cached = ItemExclusionCache.get(stack);
        if (cached != null) {
            cir.setReturnValue(cached);
        }
    }

    /** Unreachable when the inject above serves a hit — RRV's body is then skipped. */
    @Inject(
            method = "isExcludedItem(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("RETURN"),
            require = 0
    )
    private static void skyrecipes$storeVerdict(ItemStack stack,
                                                CallbackInfoReturnable<Boolean> cir) {
        ItemExclusionCache.put(stack, cir.getReturnValueZ());
    }

    /**
     * Same memo for {@code isExcludedItem(Item)}, which RRV 9 reaches on every stack-level miss
     * and which allocates a default stack per exclusion predicate (see
     * {@code ItemExclusionCache.ITEM_VERDICTS}).
     */
    @Inject(
            method = "isExcludedItem(Lnet/minecraft/world/item/Item;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void skyrecipes$serveCachedItemVerdict(Item item,
                                                          CallbackInfoReturnable<Boolean> cir) {
        if (item == null) {
            return;
        }
        if (!ItemExclusionCache.checkSignature(skyrecipes$exclusionSignature())) {
            return;
        }
        Boolean cached = ItemExclusionCache.getForItem(item);
        if (cached != null) {
            cir.setReturnValue(cached);
        }
    }

    @Inject(
            method = "isExcludedItem(Lnet/minecraft/world/item/Item;)Z",
            at = @At("RETURN"),
            require = 0
    )
    private static void skyrecipes$storeItemVerdict(Item item,
                                                    CallbackInfoReturnable<Boolean> cir) {
        ItemExclusionCache.putForItem(item, cir.getReturnValueZ());
    }
}
