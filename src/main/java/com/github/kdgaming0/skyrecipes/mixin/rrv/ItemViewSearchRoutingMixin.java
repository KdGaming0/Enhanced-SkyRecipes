package com.github.kdgaming0.skyrecipes.mixin.rrv;

import cc.cassian.rrv.common.overlay.itemlist.view.ItemViewOverlay;
import com.github.kdgaming0.skyrecipes.rrv.plugin.SkyRecipesClientPlugin;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps RRV 9's item search on the path that SkyRecipes' search index hooks into.
 *
 * <p>RRV 9 rewrote {@code ItemViewOverlay}'s search. With "update on background thread"
 * on (the default since 9.0), a plain query is matched by {@code DefaultSearch.match} against
 * a snapshot of display names and aliases, and never reaches
 * {@code ItemFilters.defaultFilter}, which is where {@code ItemFiltersMixin} plugs in the
 * SkyBlock search (lore, stats, rarity, type, reforges, category buttons). Without this
 * mixin the item list would silently fall back to name-only matching.</p>
 *
 * <p>When the SkyBlock index is loaded, {@code startSearch} is told the setting is off, so it
 * takes RRV's synchronous branch: {@code ItemFilters.filter}/{@code defaultFilter}, then
 * {@code publishSearch}. The index answers from precomputed bitsets and memoizes the last
 * query, so this stays cheap on the client thread. Before the index is ready, RRV's own
 * behaviour (including its background search) is left untouched.</p>
 *
 * <p>This replaces the RRV 8 {@code ItemViewSearchThreadingMixin}, whose
 * {@code RrvUtil.execute} redirect target no longer exists: RRV 9 publishes search results on
 * the client thread itself.</p>
 */
@Mixin(value = ItemViewOverlay.class, remap = false)
public class ItemViewSearchRoutingMixin {

    @ModifyExpressionValue(
            method = "startSearch",
            at = @At(value = "INVOKE",
                    target = "Lcc/cassian/rrv/common/config/instances/ClientConfig;isUpdateOnBackgroundThread()Z"),
            require = 0
    )
    private boolean skyrecipes$searchThroughSkyblockIndex(boolean updateOnBackgroundThread) {
        return updateOnBackgroundThread && SkyRecipesClientPlugin.getSearchIndex() == null;
    }
}
