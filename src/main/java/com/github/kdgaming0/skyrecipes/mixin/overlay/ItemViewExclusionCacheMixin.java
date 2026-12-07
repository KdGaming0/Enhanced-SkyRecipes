package com.github.kdgaming0.skyrecipes.mixin.overlay;

import cc.cassian.rrv.api.recipe.ItemView;
import com.github.kdgaming0.skyrecipes.rrv.overlay.ItemExclusionCache;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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
 * size of the three exclusion collections, which is the change signature for every
 * {@code excludeX} call.</p>
 *
 * <p><b>Version dependency:</b> the three {@code @Shadow} fields are a hard dependency on
 * RRV's field names — the same class of coupling as {@code StackGroupManagerMixin}'s
 * {@code nameMatchedGroups} and {@code ClientRecipeCacheAccessor}'s {@code stackSensitives}.
 * A rename fails loudly at startup rather than silently serving a stale {@code false}, which
 * would show an item RRV means to hide. Verified against RRV 9.0.0: all three are
 * {@code private static final ArrayList} with no remove or clear path anywhere. RRV 9 folded
 * the old {@code EXCLUDED_ITEM_STACKS} into {@code EXCLUDED_ITEMS} (now one predicate per
 * {@code excludeX} call), so the size sum is still a complete change signature.</p>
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

    /**
     * Works around an RRV 9 bug that hides every enchanted book and potion-based item.
     *
     * <p>RRV 9 folded exact-stack exclusions into the same predicate list as whole-item ones,
     * and {@code isExcludedItem(ItemStack)} ends with {@code isExcludedItem(stack.getItem())},
     * which tests every predicate against the <em>bare</em> template {@code new
     * ItemStackTemplate(item)}. RRV's built-in "hide the plain enchanted book / potion / tipped
     * arrow / suspicious stew" rules match that bare template, so every stack of those items is
     * excluded regardless of its data (all SkyBlock books and potions). Verified in the 9.0.0
     * and 9.0.1 bytecode; 8.11.3 used {@code EXCLUDED_ITEMS.contains(item)} here.</p>
     *
     * <p>For a stack carrying components the fallback adds nothing correct: the method's first
     * check already ran every predicate against the stack's full template, and whole-item and
     * tag predicates only look at the item, so they have already matched. Skipping it restores
     * 8.11 semantics exactly. Plain stacks keep RRV's call. Remove once RRV fixes this.</p>
     */
    @WrapOperation(
            method = "isExcludedItem(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lcc/cassian/rrv/api/recipe/ItemView;isExcludedItem(Lnet/minecraft/world/item/Item;)Z"
            ),
            require = 0
    )
    private static boolean skyrecipes$skipBareItemFallbackForDataStacks(Item item, Operation<Boolean> original,
                                                                        ItemStack stack) {
        if (!stack.getComponentsPatch().isEmpty()) {
            return false;
        }
        return original.call(item);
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
}
