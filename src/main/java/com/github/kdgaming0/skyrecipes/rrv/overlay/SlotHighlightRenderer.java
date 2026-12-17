package com.github.kdgaming0.skyrecipes.rrv.overlay;

import com.github.kdgaming0.skyrecipes.client.config.SkyRecipesConfig;
import com.github.kdgaming0.skyrecipes.client.config.SkyRecipesConfig.ItemHighlightStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Arrays;

/**
 * Renders configurable inventory slot highlighting for RRV's double-click search filter.
 *
 * <p>Uses {@link DimQuadEmitter} to coalesce contiguous horizontal dim and fill quads, then
 * draws crisp 1px borders on top of matched slots during {@link #flush(GuiGraphicsExtractor)}.
 * Render-thread only.</p>
 */
public final class SlotHighlightRenderer {

    private static final int DEFAULT_RGB = 0xFFFF55;
    private static final long PULSE_PERIOD_MS = 1200L;
    private static final double PULSE_MIN = 0.45;
    private static final double PULSE_SPAN = 1.0 - PULSE_MIN;

    private static String cachedColorString = null;
    private static int cachedRgb = DEFAULT_RGB;

    // Reusable border coordinate buffer (x, y pairs) to avoid per-frame allocations.
    private static int[] borderCoords = new int[32];

    private final int slotSize;
    private final DimQuadEmitter dimEmitter;
    private final DimQuadEmitter fillEmitter;
    private final int borderColor;
    private int borderCount = 0;

    public SlotHighlightRenderer(int slotSize) {
        this.slotSize = slotSize;

        int dimColor = computeDimColor();
        this.dimEmitter = dimColor != 0 ? new DimQuadEmitter(slotSize, dimColor) : null;

        ItemHighlightStyle style = SkyRecipesConfig.itemHighlightStyle;
        if (style == null || style == ItemHighlightStyle.DIM_ONLY) {
            this.fillEmitter = null;
            this.borderColor = 0;
            return;
        }

        int rgb = parseHighlightRgb(SkyRecipesConfig.itemHighlightColor);
        double pulse = computePulseMultiplier();

        boolean hasFill = style == ItemHighlightStyle.FILL || style == ItemHighlightStyle.BORDER_AND_FILL;
        boolean hasBorder = style == ItemHighlightStyle.BORDER || style == ItemHighlightStyle.BORDER_AND_FILL;

        if (hasFill) {
            int fillAlpha = percentToAlpha(SkyRecipesConfig.itemHighlightOpacity, pulse);
            this.fillEmitter = fillAlpha > 0
                    ? new DimQuadEmitter(slotSize, (fillAlpha << 24) | rgb)
                    : null;
        } else {
            this.fillEmitter = null;
        }

        if (hasBorder) {
            int borderAlpha = percentToAlpha(100, pulse);
            this.borderColor = borderAlpha > 0 ? ((borderAlpha << 24) | rgb) : 0;
        } else {
            this.borderColor = 0;
        }
    }

    /**
     * Returns the configured dim ARGB color, or {@code 0} if dimming is disabled ({@code 0%}).
     */
    public static int computeDimColor() {
        int alpha = percentToAlpha(SkyRecipesConfig.itemHighlightDimOpacity, 1.0);
        return alpha > 0 ? (alpha << 24) : 0;
    }

    /**
     * Returns {@code true} if anything will actually be drawn for this pass (either dimming or
     * matching-slot highlights).
     */
    public boolean hasAnyEffect() {
        return dimEmitter != null || fillEmitter != null || borderColor != 0;
    }

    /** Queues a dim quad for a non-matching or empty slot. */
    public void addDim(GuiGraphicsExtractor guiGraphics, int x, int y) {
        if (dimEmitter != null) {
            dimEmitter.add(guiGraphics, x, y);
        }
    }

    /** Queues highlight rendering (fill and/or border) for a matching slot. */
    public void addMatch(GuiGraphicsExtractor guiGraphics, int x, int y) {
        if (fillEmitter != null) {
            fillEmitter.add(guiGraphics, x, y);
        }
        if (borderColor != 0) {
            int idx = borderCount * 2;
            if (idx + 2 > borderCoords.length) {
                borderCoords = Arrays.copyOf(borderCoords, borderCoords.length * 2);
            }
            borderCoords[idx] = x;
            borderCoords[idx + 1] = y;
            borderCount++;
        }
    }

    /** Flushes all coalesced quads and draws queued slot borders on top. */
    public void flush(GuiGraphicsExtractor guiGraphics) {
        if (dimEmitter != null) {
            dimEmitter.flush(guiGraphics);
        }
        if (fillEmitter != null) {
            fillEmitter.flush(guiGraphics);
        }
        if (borderColor != 0 && borderCount > 0) {
            int s = slotSize;
            for (int i = 0; i < borderCount; i++) {
                int x = borderCoords[i * 2];
                int y = borderCoords[i * 2 + 1];
                // Top and bottom 1px edges
                guiGraphics.fill(x, y, x + s, y + 1, borderColor);
                guiGraphics.fill(x, y + s - 1, x + s, y + s, borderColor);
                // Left and right 1px edges (excluding corners to avoid double-blending)
                guiGraphics.fill(x, y + 1, x + 1, y + s - 1, borderColor);
                guiGraphics.fill(x + s - 1, y + 1, x + s, y + s - 1, borderColor);
            }
            borderCount = 0;
        }
    }

    private static double computePulseMultiplier() {
        if (!SkyRecipesConfig.itemHighlightPulse) {
            return 1.0;
        }
        double phase = (System.currentTimeMillis() % PULSE_PERIOD_MS) * (2.0 * Math.PI / PULSE_PERIOD_MS);
        double wave = 0.5 + 0.5 * Math.sin(phase);
        return PULSE_MIN + PULSE_SPAN * wave;
    }

    private static int percentToAlpha(int percent, double multiplier) {
        int clamped = Math.max(0, Math.min(100, percent));
        if (clamped == 0) {
            return 0;
        }
        int alpha = (int) Math.round((clamped * 255.0 / 100.0) * multiplier);
        return Math.max(0, Math.min(255, alpha));
    }

    private static int parseHighlightRgb(String raw) {
        if (raw == null) {
            return DEFAULT_RGB;
        }
        if (raw.equals(cachedColorString)) {
            return cachedRgb;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("#")) {
            trimmed = trimmed.substring(1);
        }
        int parsed = DEFAULT_RGB;
        if (trimmed.length() == 6) {
            try {
                parsed = Integer.parseInt(trimmed, 16) & 0xFFFFFF;
            } catch (NumberFormatException ignored) {
                parsed = DEFAULT_RGB;
            }
        }
        cachedColorString = raw;
        cachedRgb = parsed;
        return parsed;
    }
}
