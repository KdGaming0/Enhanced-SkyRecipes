package com.github.kdgaming0.skyrecipes.rrv.recipe.client;

import cc.cassian.rrv.api.recipe.ReliableClientRecipeType;
import cc.cassian.rrv.common.recipe.inventory.RecipeViewMenu;
import cc.cassian.rrv.common.recipe.inventory.RecipeViewScreen;
import cc.cassian.rrv.common.recipe.inventory.SlotContent;
import com.github.kdgaming0.skyrecipes.SkyRecipes;
import com.github.kdgaming0.skyrecipes.core.mob.MobPreview;
import com.github.kdgaming0.skyrecipes.core.mob.MobPreviewResolver;
import com.github.kdgaming0.skyrecipes.core.registry.ConstantsRegistry;
import com.github.kdgaming0.skyrecipes.core.render.mob.MobPreviewController;
import com.github.kdgaming0.skyrecipes.core.util.LegacyStringParser;
import com.github.kdgaming0.skyrecipes.rrv.recipe.AbstractSkyblockClientRecipe;
import com.github.kdgaming0.skyrecipes.rrv.recipe.type.SkyblockDropsRecipeType;
import com.github.kdgaming0.skyrecipes.rrv.recipe.util.RecipeUiHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Client-side drop recipe. Delegates mob-preview entity lifecycle to
 * {@link MobPreviewController} so this class only handles slots, text, and buttons.
 */
public class SkyblockDropsClientRecipe extends AbstractSkyblockClientRecipe {

    private static final Logger LOGGER = LoggerFactory.getLogger(SkyblockDropsClientRecipe.class);
    private static final Set<String> LOGGED_UNRESOLVED = ConcurrentHashMap.newKeySet();
    private static final int WIKI_BUTTON_Y = 4;
    private static final int MOB_NAME_SIDE_CLEARANCE = 20;
    private static final int DROP_GRID_ORIGIN_X = 4;
    private static final int DROP_GRID_ORIGIN_Y = 62;
    private static final int DROP_GRID_COLUMNS = 9;
    private static final int DROP_SLOT_SPACING = 18;
    private static final Pattern PLAIN_DROP_COUNT = Pattern.compile("(?i)^x\\d+(?:\\s*[-–]\\s*\\d+)?$");

    private final String mobName;
    private final List<SlotContent> drops;
    /**
     * Result list used for RRV's recipe index only: the drops plus the source mob's own
     * stack. Including the source here makes clicking the mob in the item list resolve to
     * this recipe (via {@link com.github.kdgaming0.skyrecipes.rrv.recipe.SkyblockRecipeCache}),
     * while {@link #bindSlots} still renders only {@link #drops}, so the source is never drawn
     * as a stray slot.
     */
    private final List<SlotContent> results;
    private final MobPreviewController previewController;
    private final List<Component> hoverTooltip;
    @Nullable
    private final RecipeViewMenu.AdditionalStackModifier[] tooltipModifiers;
    @Nullable
    private final Component[] compactCountLabels;
    @Nullable
    private Component cachedMobName;

    public SkyblockDropsClientRecipe(Identifier id, String mobName, String renderRef,
                                     @Nullable ItemStack sourceStack,
                                     List<DropEntry> drops,
                                     int level, int xp, int combatXp, int coins,
                                     String location, List<String> extra,
                                     String health, String damage,
                                     List<String> wikiUrls) {
        super(id, wikiUrls);
        this.mobName = mobName != null ? mobName : "";
        this.drops = buildDropsList(drops);
        this.results = buildResultsList(this.drops, sourceStack);
        this.hoverTooltip = buildHoverTooltip(this.mobName, level, xp, combatXp, coins,
                location, extra, health, damage);

        ConstantsRegistry constants = SkyRecipes.getConstantsRegistry();
        MobPreview resolved = constants != null ? MobPreviewResolver.resolve(renderRef, constants) : null;
        if (resolved == null) logUnresolvedOnce(renderRef);
        this.previewController = new MobPreviewController(resolved);
        this.tooltipModifiers = buildDropTooltipModifiers(drops);
        this.compactCountLabels = buildCompactCountLabels(drops);
    }

    private static List<Component> buildHoverTooltip(String name, int level, int xp, int combatXp,
                                                      int coins, String location, List<String> extra,
                                                      String health, String damage) {
        List<Component> lines = new ArrayList<>();
        if (!name.isEmpty()) lines.add(LegacyStringParser.parse(name));
        addDetail(lines, "Level", level >= 0 ? Integer.toString(level) : "");
        addDetail(lines, "Health", health);
        addDetail(lines, "Damage", damage);
        addDetail(lines, "Location", location);
        addDetail(lines, "Combat XP", combatXp >= 0 ? formatNumber(combatXp) : "");
        addDetail(lines, "XP", xp >= 0 ? formatNumber(xp) : "");
        addDetail(lines, "Coins", coins >= 0 ? formatNumber(coins) : "");
        if (extra != null && !extra.isEmpty()) {
            lines.add(Component.empty());
            for (String line : extra) lines.add(LegacyStringParser.parse(line));
        }
        return List.copyOf(lines);
    }

    private static void addDetail(List<Component> lines, String label, String value) {
        if (value == null || value.isBlank()) return;
        lines.add(Component.literal(label + ": ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(value).withStyle(ChatFormatting.YELLOW)));
    }

    private static String formatNumber(int number) {
        return String.format(java.util.Locale.ROOT, "%,d", number);
    }

    private static List<SlotContent> buildDropsList(List<DropEntry> rawDrops) {
        List<SlotContent> out = new ArrayList<>();
        for (DropEntry drop : rawDrops) {
            out.add(SlotContent.of(drop.stack()));
        }
        return out;
    }

    /**
     * Appends the source mob's stack after the drops so its SkyBlock ID is indexed as a
     * result. The source is added last so {@code getResultTier} scans the actual drops first.
     * Falls back to the drops list when the source has no valid stack.
     */
    private static List<SlotContent> buildResultsList(List<SlotContent> drops, @Nullable ItemStack sourceStack) {
        if (sourceStack == null || sourceStack.isEmpty()) {
            return drops;
        }
        List<SlotContent> out = new ArrayList<>(drops.size() + 1);
        out.addAll(drops);
        out.add(SlotContent.of(sourceStack));
        return out;
    }

    private static void logUnresolvedOnce(@Nullable String renderRef) {
        String key = renderRef != null ? renderRef : "<empty>";
        if (LOGGED_UNRESOLVED.add(key)) {
            LOGGER.debug("Unresolved drop-recipe render ref '{}' — placeholder will be drawn.", key);
        }
    }

    private static Component ellipsize(String text, int maxWidth) {
        return RecipeUiHelper.ellipsize(Minecraft.getInstance().font, text, maxWidth, false);
    }

    @Nullable
    private RecipeViewMenu.AdditionalStackModifier[] buildDropTooltipModifiers(List<DropEntry> rawDrops) {
        if (rawDrops.isEmpty()) return null;
        int limit = Math.min(rawDrops.size(), drops.size());
        RecipeViewMenu.AdditionalStackModifier[] mods = new RecipeViewMenu.AdditionalStackModifier[limit];
        boolean any = false;
        for (int i = 0; i < limit; i++) {
            if (drops.get(i).isEmpty()) continue;
            DropEntry drop = rawDrops.get(i);
            List<Component> lines = new ArrayList<>();
            if (drop.chance() != null && !drop.chance().isEmpty()) {
                lines.add(Component.literal("§7Drop chance: §e§l" + drop.chance()));
            }
            if (drop.count() >= 1000) {
                lines.add(Component.literal("§7Amount: §e" + RecipeUiHelper.formatExact(drop.count())));
            }
            if (drop.extra() != null) {
                for (String rawLine : drop.extra()) {
                    if (rawLine == null || rawLine.isBlank()) continue;
                    lines.add(formatDropExtraLine(rawLine));
                }
            }
            if (lines.isEmpty()) continue;
            List<Component> immutable = List.copyOf(lines);
            mods[i] = (_, tooltip) -> {
                tooltip.addLast(Component.empty());
                for (Component line : immutable) {
                    tooltip.addLast(line);
                }
            };
            any = true;
        }
        return any ? mods : null;
    }

    private static Component formatDropExtraLine(String rawLine) {
        if (rawLine.indexOf('§') >= 0) {
            return LegacyStringParser.parse(rawLine);
        }
        String trimmed = rawLine.trim();
        if (PLAIN_DROP_COUNT.matcher(trimmed).matches()) {
            return Component.literal("§eDrop Count: §7" + trimmed);
        }
        return Component.literal(trimmed).withStyle(ChatFormatting.GRAY);
    }

    @Nullable
    private Component[] buildCompactCountLabels(List<DropEntry> rawDrops) {
        int limit = Math.min(rawDrops.size(), drops.size());
        Component[] labels = null;
        for (int i = 0; i < limit; i++) {
            if (drops.get(i).isEmpty()) continue;
            int count = rawDrops.get(i).count();
            if (count >= 1000) {
                if (labels == null) labels = new Component[limit];
                labels[i] = Component.literal(RecipeUiHelper.formatCompactNumber(count));
            }
        }
        return labels;
    }

    @Override
    public ReliableClientRecipeType getType() {
        return SkyblockDropsRecipeType.INSTANCE;
    }

    @Override
    protected void bindSlots(SlotBinder ctx) {
        int slotCount = SkyblockDropsRecipeType.INSTANCE.getSlotCount();
        for (int i = 0; i < drops.size() && i < slotCount; i++) {
            if (i < 9) {
                ctx.bindSlot(i, drops.get(i));
            } else {
                ctx.bindOptionalSlot(i, drops.get(i), RecipeViewMenu.OptionalSlotRenderer.DEFAULT);
            }
        }
        if (tooltipModifiers != null) {
            // RRV 9's bindSlots bridge throws for slot ids the type never placed.
            for (int i = 0; i < tooltipModifiers.length && i < slotCount; i++) {
                RecipeViewMenu.AdditionalStackModifier mod = tooltipModifiers[i];
                if (mod != null) ctx.addAdditionalStackModifier(i, mod);
            }
        }
    }

    @Override
    public List<SlotContent> getIngredients() {
        return List.of();
    }

    @Override
    public List<SlotContent> getResults() {
        return results;
    }

    @Override
    public void initRecipe() {
        super.initRecipe();
        previewController.init();
    }

    @Override
    public void fadeRecipe() {
        super.fadeRecipe();
        previewController.fade();
    }

    @Override
    public void tick() {
        previewController.tick();
    }

    @Override
    public void renderRecipe(RecipeViewScreen screen, RecipePosition pos,
                             GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        previewController.render(graphics, pos.left(), pos.top(), mouseX, mouseY, partialTicks);
        renderMobName(graphics, pos);
        renderHoverTooltipIfNeeded(graphics, screen, pos, mouseX, mouseY);
        maintainButtons(screen, pos);
    }

    @Override
    public void renderOverlay(RecipeViewScreen screen, RecipePosition pos,
                              GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        if (compactCountLabels == null) return;
        var font = Minecraft.getInstance().font;
        int slotCount = SkyblockDropsRecipeType.INSTANCE.getSlotCount();
        for (int i = 0; i < compactCountLabels.length && i < slotCount; i++) {
            Component label = compactCountLabels[i];
            if (label == null) continue;
            int slotX = DROP_GRID_ORIGIN_X + (i % DROP_GRID_COLUMNS) * DROP_SLOT_SPACING;
            int slotY = DROP_GRID_ORIGIN_Y + (i / DROP_GRID_COLUMNS) * DROP_SLOT_SPACING;
            RecipeUiHelper.drawSlotCount(graphics, font, label, slotX, slotY);
        }
    }

    @Override
    @Nullable
    protected AbstractWidget placeButtons(RecipeViewScreen screen, RecipePosition pos) {
        return addWikiButton(screen, pos,
                getType().getDisplayWidth() - RecipeUiHelper.WIKI_BUTTON_OFFSET,
                WIKI_BUTTON_Y);
    }

    private void renderMobName(GuiGraphicsExtractor gfx, RecipePosition pos) {
        if (mobName.isEmpty()) return;

        int maxWidth = pos.width() - MOB_NAME_SIDE_CLEARANCE * 2;
        Component line = cachedMobName;
        if (line == null) {
            line = ellipsize(mobName, maxWidth);
            cachedMobName = line;
        }

        var font = Minecraft.getInstance().font;
        int textWidth = font.width(line);
        int x = (pos.width() - textWidth) / 2;
        int y = 4;

        gfx.text(font, line, x, y, RecipeUiHelper.TEXT_WHITE, true);
    }

    private void renderHoverTooltipIfNeeded(GuiGraphicsExtractor gfx, RecipeViewScreen screen,
                                            RecipePosition pos, int mouseX, int mouseY) {
        if (!previewController.isHovered() || hoverTooltip.isEmpty()) return;
        gfx.setComponentTooltipForNextFrame(
                screen.getFont(),
                hoverTooltip,
                pos.left() + mouseX,
                pos.top() + mouseY);
    }

    public record DropEntry(ItemStack stack, String internalName, String chance,
                            List<String> extra, int count) {
    }
}
