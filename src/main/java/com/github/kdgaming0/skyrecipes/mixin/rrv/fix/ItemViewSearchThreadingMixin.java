package com.github.kdgaming0.skyrecipes.mixin.rrv.fix;

import cc.cassian.rrv.common.overlay.itemlist.AbstractRrvItemListOverlay;
import cc.cassian.rrv.common.overlay.itemlist.panel.SidePanelOverlay;
import cc.cassian.rrv.common.overlay.itemlist.view.ItemFilters;
import cc.cassian.rrv.common.overlay.itemlist.view.ItemViewOverlay;
import com.github.kdgaming0.skyrecipes.SkyRecipes;
import com.github.kdgaming0.skyrecipes.core.util.LatestTaskRunner;
import com.github.kdgaming0.skyrecipes.core.util.SkyRecipesExecutors;
import com.github.kdgaming0.skyrecipes.rrv.overlay.ItemViewSearch;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Replaces RRV 9's item search with SkyRecipes' search pipeline ({@link ItemViewSearch}).
 *
 * <p>RRV 9's {@code updateQuery} records the query on the client thread and calls the private
 * {@code startSearch}. That either builds the item index asynchronously (when
 * {@code ItemFilters.needsCache()}; RRV calls {@code updateQuery} again when it is published) or
 * runs RRV's own name search ({@code DefaultSearch}), which bypasses the SkyBlock search index
 * and snapshots every display name on the client thread. Index builds stay RRV's; every other
 * search runs here, newest-wins, off the client thread.</p>
 */
@Mixin(value = ItemViewOverlay.class, remap = false)
public abstract class ItemViewSearchThreadingMixin extends AbstractRrvItemListOverlay {
    @Shadow private String currentQuery;
    // RRV 9 drives prefix-filter highlighting and stack-group search from the published query.
    @Shadow private String displayedQuery;
    @Unique private LatestTaskRunner<String, Result> skyrecipes$search;
    @Unique private boolean skyrecipes$refreshSidePanel;

    protected ItemViewSearchThreadingMixin() { super(-1, -1, -1, -1); }

    @Inject(method = "startSearch", at = @At("HEAD"), cancellable = true)
    private void skyrecipes$submitSearch(CallbackInfo ci) {
        // Let RRV build the index on its own pipeline (creative tabs/Polymer need the client thread).
        if (ItemFilters.needsCache()) return;
        ci.cancel();
        skyrecipes$refreshSidePanel = true;
        skyrecipes$requestSearch();
    }

    @Inject(method = "updateDisplayedItems()V", at = @At("HEAD"), cancellable = true)
    private void skyrecipes$refreshGrouping(CallbackInfo ci) {
        Minecraft.getInstance().execute(this::skyrecipes$requestSearch);
        ci.cancel();
    }

    @Unique
    private void skyrecipes$requestSearch() {
        if (skyrecipes$search == null) {
            skyrecipes$search = new LatestTaskRunner<>(SkyRecipesExecutors.worker(),
                    task -> Minecraft.getInstance().execute(task),
                    query -> new Result(query, ItemViewSearch.compute(query)),
                    result -> {
                        displayedQuery = result.query();
                        availableItems = result.items();
                        updateSlots();
                        // Group expansion alone never refreshed the side panel in RRV.
                        // Retain this flag if a grouping request supersedes a pending search.
                        if (skyrecipes$refreshSidePanel) {
                            skyrecipes$refreshSidePanel = false;
                            SidePanelOverlay.INSTANCE.updateDisplayedItems(SidePanelOverlay.Reason.SEARCH);
                        }
                        updateButtons();
                    }, failure -> SkyRecipes.LOGGER.error("RRV item search failed", failure));
        }
        skyrecipes$search.submit(currentQuery);
    }

    @Unique
    private record Result(String query, List<ItemStack> items) { }
}
