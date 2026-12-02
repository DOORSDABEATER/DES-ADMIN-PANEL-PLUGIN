package com.dragonempire.admin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class AdminPanelScreen extends Screen {
    private static final int BACKGROUND = 0xF20A1019;
    private static final int PANEL = 0xF414202C;
    private static final int CARD = 0xCC172431;
    private static final int CYAN = 0xFF35D9E8;
    private static final int TEXT = 0xFFF0F7FA;
    private static final int MUTED = 0xFF91A7B5;

    private final String page;
    private final String rowData;
    private final boolean loaded;
    private final int scrollOffset;
    private final boolean chainCards;
    private final List<String[]> rows = new ArrayList<>();

    private int panelLeft, panelTop, panelWidth, panelHeight;
    private int contentTop, contentBottom, visibleRows;

    public AdminPanelScreen() {
        this("OVERVIEW", "", false, 0, false);
    }

    AdminPanelScreen(String page) {
        this(page, "", false, 0, false);
    }

    AdminPanelScreen(String page, String rowData) {
        this(page, rowData, true, 0, false);
    }

    private AdminPanelScreen(String page, String rowData, boolean loaded, int scrollOffset, boolean chainCards) {
        super(Component.literal("Dragon Empire Admin Panel"));
        this.page = page;
        this.rowData = rowData;
        this.loaded = loaded;
        this.scrollOffset = Math.max(0, scrollOffset);
        this.chainCards = chainCards;
        if (loaded && !rowData.isBlank()) {
            for (String row : rowData.split("\\n")) {
                String[] fields = row.split("\\|", 4);
                if (fields.length >= 2) rows.add(fields);
            }
        }
    }

    private void geometry() {
        panelWidth = Math.max(280, Math.min(850, width - 24));
        panelHeight = Math.max(250, Math.min(500, height - 24));
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        contentTop = panelTop + 146;
        contentBottom = panelTop + panelHeight - 34;
    }

    @Override
    protected void init() {
        geometry();
        int navY = panelTop + 78;
        int navX = panelLeft + 16;
        int navGap = 5;
        int navW = Math.max(42, (panelWidth - 32 - 4 * navGap) / 5);

        addRenderableWidget(nav("OVERVIEW", navX, navY, navW));
        addRenderableWidget(nav("ABUSE", navX + navW + navGap, navY, navW));
        addRenderableWidget(nav("CHAINS", navX + (navW + navGap) * 2, navY, navW));
        addRenderableWidget(nav("DAILY", navX + (navW + navGap) * 3, navY, navW));
        addRenderableWidget(nav("ACCOUNTS", navX + (navW + navGap) * 4, navY, navW));

        addRenderableWidget(Button.builder(Component.literal("X"), button ->
                Minecraft.getInstance().gui.setScreen(null))
                .bounds(panelLeft + panelWidth - 42, panelTop + 15, 26, 24).build());

        if (!loaded) DESAdminClient.requestPage(page);

        if ("CHAINS".equals(page)) {
            addRenderableWidget(Button.builder(Component.literal(chainCards ? "LIST VIEW" : "CARD VIEW"), button ->
                    Minecraft.getInstance().gui.setScreen(new AdminPanelScreen(page, rowData, loaded, scrollOffset, !chainCards)))
                    .bounds(panelLeft + panelWidth - 142, panelTop + 116, 112, 20).build());
        }

        int available = Math.max(40, contentBottom - contentTop);
        int cellHeight = chainCards ? 66 : 27;
        int gap = chainCards ? 8 : 3;
        int columns = chainCards ? 2 : 1;
        int rowsPerView = Math.max(1, (available + gap) / (cellHeight + gap));
        visibleRows = rowsPerView * columns;
        int maxOffset = Math.max(0, rows.size() - visibleRows);
        int offset = Math.min(scrollOffset, maxOffset);
        int shown = Math.min(visibleRows, Math.max(0, rows.size() - offset));

        for (int i = 0; i < shown; i++) {
            String[] fields = rows.get(offset + i);
            String label = fields[0];
            String action = fields[1];
            String arg = fields.length > 2 ? fields[2] : "";
            String extra = fields.length > 3 ? fields[3] : "";
            int col = chainCards ? i % 2 : 0;
            int row = chainCards ? i / 2 : i;
            int cellW = chainCards ? (panelWidth - 58) / 2 : panelWidth - 60;
            int x = panelLeft + 30 + col * (cellW + 8);
            int y = contentTop + row * (cellHeight + gap);
            addRenderableWidget(Button.builder(Component.literal(label), button -> activate(action, arg, extra))
                    .bounds(x, y, cellW, cellHeight - 2).build());
        }

        if (scrollOffset > 0) {
            addRenderableWidget(Button.builder(Component.literal("▲"), button ->
                    Minecraft.getInstance().gui.setScreen(new AdminPanelScreen(page, rowData, loaded, Math.max(0, scrollOffset - Math.max(1, visibleRows / 2)), chainCards)))
                    .bounds(panelLeft + panelWidth - 58, panelTop + panelHeight - 29, 22, 20).build());
        }
        if (scrollOffset + visibleRows < rows.size()) {
            addRenderableWidget(Button.builder(Component.literal("▼"), button ->
                    Minecraft.getInstance().gui.setScreen(new AdminPanelScreen(page, rowData, loaded, Math.min(Math.max(0, rows.size() - visibleRows), scrollOffset + Math.max(1, visibleRows / 2)), chainCards)))
                    .bounds(panelLeft + panelWidth - 32, panelTop + panelHeight - 29, 22, 20).build());
        }
    }

    private Button nav(String label, int x, int y, int w) {
        return Button.builder(Component.literal(label), button ->
                Minecraft.getInstance().gui.setScreen(new AdminPanelScreen(label)))
                .bounds(x, y, w, 22).build();
    }

    private void activate(String action, String arg, String extra) {
        switch (action) {
            case "PAGE" -> {
                Minecraft.getInstance().gui.setScreen(new AdminPanelScreen(arg));
                return;
            }
            case "INFO" -> { }
            case "WEATHER", "TIME", "RULE", "GODFIX", "ABUSE", "CUSTOM_RUN", "CUSTOM_TOGGLE", "CUSTOM_DELETE",
                    "CUSTOM_CREATE_PROMPT", "CUSTOM_EDIT_PROMPT", "CHAIN_CREATE_PROMPT", "CHAIN_ADD_PROMPT",
                    "CHAIN_DELAY_PROMPT", "CHAIN_RENAME_PROMPT", "CHAIN_RUN", "CHAIN_DELETE", "CHAIN_STEP_REMOVE",
                    "TP_PLAYER", "TP_TO_ME", "RUN_TP", "TP_COORDS_PROMPT", "SAVE_WAYPOINT_PROMPT", "WAYPOINT", "SAVE_WAYPOINT" ->
                    DESAdminClient.runAction(action, arg, extra);
            case "ACCOUNT" -> DESAdminClient.runAction("ACCOUNT", arg, extra);
            default -> { }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!loaded || rows.size() <= visibleRows || mouseX < panelLeft || mouseX > panelLeft + panelWidth
                || mouseY < contentTop || mouseY > contentBottom) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        int step = Math.max(1, visibleRows / 2);
        int maxOffset = Math.max(0, rows.size() - visibleRows);
        int next = Math.max(0, Math.min(maxOffset, scrollOffset + (verticalAmount < 0 ? step : -step)));
        if (next != scrollOffset) {
            Minecraft.getInstance().gui.setScreen(new AdminPanelScreen(page, rowData, true, next, chainCards));
            return true;
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        geometry();
        graphics.fill(0, 0, width, height, 0x99030A10);
        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, BACKGROUND);
        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 4, CYAN);
        graphics.fill(panelLeft + 1, panelTop + 1, panelLeft + panelWidth - 1, panelTop + 70, PANEL);
        graphics.fill(panelLeft + 16, panelTop + 16, panelLeft + 20, panelTop + 52, CYAN);
        graphics.text(font, Component.literal("DRAGON EMPIRE"), panelLeft + 30, panelTop + 16, TEXT);
        graphics.text(font, Component.literal("ADMINISTRATION // CLIENT CONSOLE"), panelLeft + 30, panelTop + 34, MUTED);
        graphics.text(font, Component.literal("● LINK READY"), panelLeft + panelWidth - 170, panelTop + 25, CYAN);
        graphics.fill(panelLeft + 14, panelTop + 108, panelLeft + panelWidth - 14, panelTop + 109, CYAN);
        graphics.text(font, Component.literal(page), panelLeft + 30, panelTop + 122, CYAN);

        if (!loaded) {
            graphics.text(font, Component.literal("REQUESTING LIVE SERVER DATA..."), panelLeft + 30, contentTop + 8, TEXT);
        } else if (rows.isEmpty()) {
            graphics.text(font, Component.literal("No entries available on this page."), panelLeft + 30, contentTop + 8, MUTED);
        } else if (rows.size() > visibleRows) {
            graphics.text(font, Component.literal("Scroll inside this panel to see more entries"), panelLeft + 30, panelTop + panelHeight - 22, MUTED);
        }
        if ("CHAINS".equals(page)) {
            graphics.text(font, Component.literal(chainCards ? "BOXED CHAIN VIEW" : "COMPACT LIST VIEW"), panelLeft + 30, panelTop + 134, MUTED);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
