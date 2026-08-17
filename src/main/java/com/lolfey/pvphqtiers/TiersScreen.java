package com.lolfey.pvphqtiers;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;

/**
 * The panel {@code /hqtiers} opens: username, the regions the player queues in,
 * and one cell per ranked kit showing its icon and tier.
 */
public class TiersScreen extends Screen {

    // Palette lifted from pvphq.com's own dark theme.
    private static final int PANEL_BG      = 0xF00E1013;
    private static final int PANEL_BORDER  = 0xFF2B313A;
    private static final int HEADER_BG     = 0xFF16191E;
    private static final int CELL_BG       = 0xFF16191E;
    private static final int CHIP_BG       = 0xFF1C2027;
    private static final int DIVIDER       = 0xFF23282F;
    private static final int ACCENT        = 0xFFE8913C;
    private static final int TEXT_MAIN     = 0xFFE8EAED;
    private static final int TEXT_DIM      = 0xFF8A929C;
    private static final int TEXT_FAINT    = 0xFF5D666F;
    private static final int TEXT_ERROR    = 0xFFE05252;

    private static final int PAD       = 14;
    private static final int CELL_W    = 64;
    private static final int CELL_H    = 58;
    private static final int PREF_COLS = 5;
    private static final int MIN_INNER = 232;

    private final String requestedName;

    private PvphqProfile profile;
    private String error;

    /** Built once — a fresh ProfileComponent per frame would re-kick skin resolution. */
    private ItemStack headStack;

    /** Region names pre-wrapped into rows of chips that fit the panel. */
    private final List<List<String>> regionRows = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int innerW;
    private int gridCols;
    private int gridRows;

    public TiersScreen(String requestedName) {
        super(Text.literal("PVPHQ Tiers"));
        this.requestedName = requestedName;
    }

    /** Called back on the client thread once the API answers. */
    public void accept(PvphqProfile result, Throwable failure) {
        if (failure != null) {
            Throwable cause = failure instanceof CompletionException && failure.getCause() != null
                    ? failure.getCause()
                    : failure;
            this.error = cause instanceof PvphqApi.UnknownPlayerException
                    ? "No PVPHQ profile for \"" + requestedName + "\""
                    : "Couldn't reach pvphq.com — " + cause.getMessage();
        } else {
            this.profile = result;
            this.headStack = buildHeadStack(result);
        }
        layout();
    }

    @Override
    protected void init() {
        layout();
    }

    /** Measures every row up front so render() is pure drawing. */
    private void layout() {
        regionRows.clear();

        if (profile == null) {
            innerW = MIN_INNER;
            gridCols = 0;
            gridRows = 0;
            panelW = innerW + PAD * 2;
            panelH = 78;
        } else {
            int kitCount = profile.kits().size();
            int widthLimit = Math.max(1, (width - PAD * 2 - 8) / CELL_W);
            int cols = Math.min(Math.min(PREF_COLS, widthLimit), Math.max(kitCount, 1));

            // A tall grid runs off the bottom at large GUI scales, so widen it
            // instead of adding rows, as far as the screen width allows.
            while (cols < widthLimit && cols < kitCount
                    && panelHeight((int) Math.ceil(kitCount / (double) cols), 1) > height) {
                cols++;
            }

            // Then even the rows out — 11 kits reads better as 4/4/3 than 5/5/1.
            gridRows = kitCount == 0 ? 0 : (int) Math.ceil(kitCount / (double) cols);
            gridCols = gridRows == 0 ? 0 : (int) Math.ceil(kitCount / (double) gridRows);

            int headerW = 16 + 6 + textRenderer.getWidth(profile.name()) + 40;
            innerW = Math.max(Math.max(gridCols * CELL_W, headerW), MIN_INNER);

            wrapRegions();

            panelW = innerW + PAD * 2;
            panelH = panelHeight(gridRows, regionRows.size());
        }

        panelX = (width - panelW) / 2;
        panelY = Math.max(0, (height - panelH) / 2);
    }

    /** Panel height for a given kit-grid row count and number of region chip rows. */
    private int panelHeight(int kitRows, int regionRowCount) {
        return PAD                          // top padding
                + 20                        // head + username
                + 12                        // divider gap
                + 10                        // "REGIONS QUEUED" label
                + regionRowCount * 17       // chip rows
                + 10                        // divider gap
                + 10                        // "RANKED KITS" label
                + Math.max(kitRows * CELL_H, 22)
                + PAD;
    }

    private void wrapRegions() {
        List<String> current = new ArrayList<>();
        int lineWidth = 0;
        for (String region : profile.regions()) {
            int chipWidth = textRenderer.getWidth(region) + 12;
            if (!current.isEmpty() && lineWidth + 4 + chipWidth > innerW) {
                regionRows.add(current);
                current = new ArrayList<>();
                lineWidth = 0;
            }
            current.add(region);
            lineWidth += chipWidth + 4;
        }
        if (!current.isEmpty()) {
            regionRows.add(current);
        }
        if (regionRows.isEmpty()) {
            regionRows.add(List.of());   // reserve a row for the "none listed" note
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        // Panel body with a 1px border and an accent strip along the top edge.
        context.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, PANEL_BORDER);
        context.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        context.fill(panelX, panelY, panelX + panelW, panelY + 2, ACCENT);

        if (profile == null) {
            renderPending(context);
            return;
        }

        int left = panelX + PAD;
        int right = panelX + panelW - PAD;
        int y = panelY + PAD;

        // ---- header: head + username ------------------------------------
        context.fill(panelX, panelY + 2, panelX + panelW, y + 20, HEADER_BG);
        context.drawItem(headStack, left, y);
        context.drawText(textRenderer,
                Text.literal(profile.name()).formatted(Formatting.BOLD),
                left + 22, y + 5, TEXT_MAIN, true);
        y += 20;

        y += 6;
        context.fill(left, y, right, y + 1, DIVIDER);
        y += 6;

        // ---- regions ----------------------------------------------------
        context.drawText(textRenderer, Text.literal("REGIONS QUEUED"), left, y, TEXT_FAINT, false);
        y += 10;
        for (List<String> row : regionRows) {
            if (row.isEmpty()) {
                context.drawText(textRenderer, Text.literal("None listed"), left, y + 3, TEXT_DIM, false);
            }
            int x = left;
            for (String region : row) {
                int chipWidth = textRenderer.getWidth(region) + 12;
                context.fill(x, y, x + chipWidth, y + 13, CHIP_BG);
                context.fill(x, y, x + 1, y + 13, ACCENT);
                context.drawText(textRenderer, Text.literal(region), x + 6, y + 3, TEXT_DIM, false);
                x += chipWidth + 4;
            }
            y += 17;
        }

        y += 4;
        context.fill(left, y, right, y + 1, DIVIDER);
        y += 6;

        // ---- ranked kits ------------------------------------------------
        context.drawText(textRenderer, Text.literal("RANKED KITS"), left, y, TEXT_FAINT, false);
        y += 10;

        List<PvphqProfile.Kit> kits = profile.kits();
        if (kits.isEmpty()) {
            context.drawText(textRenderer, Text.literal("No ranked kits yet"), left, y + 6, TEXT_DIM, false);
            return;
        }

        // Each row is centred on its own, so a short final row sits in the middle.
        int index = 0;
        for (int row = 0; row < gridRows; row++) {
            int inRow = Math.min(gridCols, kits.size() - index);
            int rowLeft = panelX + (panelW - inRow * CELL_W) / 2;
            for (int col = 0; col < inRow; col++) {
                renderKit(context, kits.get(index++), rowLeft + col * CELL_W, y + row * CELL_H);
            }
        }
    }

    private void renderKit(DrawContext context, PvphqProfile.Kit kit, int x, int y) {
        int centerX = x + CELL_W / 2;

        context.fill(x + 2, y + 2, x + CELL_W - 2, y + CELL_H - 4, CELL_BG);
        // Tier-coloured underline, so the panel is scannable by colour alone.
        context.fill(x + 2, y + CELL_H - 6, x + CELL_W - 2, y + CELL_H - 4, kit.tierColor());

        context.drawItem(KitIcons.forKit(kit.gametype()), centerX - 8, y + 6);

        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal(kit.displayName()),
                centerX, y + 26, kit.inactive() ? TEXT_FAINT : TEXT_DIM);

        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal(kit.tier()).formatted(Formatting.BOLD),
                centerX, y + 37, kit.tierColor());

        if (kit.showsPeak()) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("(" + kit.peakTier() + ")"),
                    centerX, y + 47, TEXT_FAINT);
        }
    }

    private void renderPending(DrawContext context) {
        int centerX = panelX + panelW / 2;
        int y = panelY + 24;

        if (error != null) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("PVPHQ Tiers").formatted(Formatting.BOLD), centerX, y, TEXT_MAIN);
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal(error), centerX, y + 16, TEXT_ERROR);
        } else {
            String dots = ".".repeat((int) ((System.currentTimeMillis() / 350) % 4));
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("Looking up " + requestedName).formatted(Formatting.BOLD), centerX, y, TEXT_MAIN);
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("querying pvphq.com" + dots), centerX, y + 16, TEXT_DIM);
        }
    }

    /** A player head item stack; ofDynamic resolves the real skin in the background. */
    private static ItemStack buildHeadStack(PvphqProfile profile) {
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        if (profile.uuid() != null) {
            stack.set(DataComponentTypes.PROFILE, ProfileComponent.ofDynamic(profile.uuid()));
        }
        return stack;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
