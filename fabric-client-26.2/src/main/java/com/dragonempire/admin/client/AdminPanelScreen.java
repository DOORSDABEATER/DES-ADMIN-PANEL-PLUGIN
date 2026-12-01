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
    private static final int PANEL_ALT = 0xF51B2A38;
    private static final int CYAN = 0xFF35D9E8;
    private static final int TEXT = 0xFFF0F7FA;
    private static final int MUTED = 0xFF91A7B5;

    private String page;
    private final String rowData;
    private final boolean loaded;
    private final List<String[]> rows = new ArrayList<>();

    public AdminPanelScreen() {
        this("OVERVIEW", "", false);
    }

    AdminPanelScreen(String page) {
        this(page, "", false);
    }

    AdminPanelScreen(String page, String rowData) {
        this(page, rowData, true);
    }

    private AdminPanelScreen(String page, String rowData, boolean loaded) {
        super(Component.literal("Dragon Empire Admin Panel"));
        this.page = page;
        this.rowData = rowData;
        this.loaded = loaded;
        if (loaded && !rowData.isBlank()) {
            for (String row : rowData.split("\\n")) {
                String[] fields = row.split("\\|", 4);
                if (fields.length >= 2) rows.add(fields);
            }
        }
    }

    @Override
    protected void init() {
        int left = Math.max(18, (width - 650) / 2);
        int top = Math.max(22, (height - 390) / 2);
        int navY = top + 76;
        int navX = left + 18;
        int navW = 112;

        addRenderableWidget(nav("OVERVIEW", navX, navY, navW));
        addRenderableWidget(nav("ABUSE", navX + 118, navY, navW));
        addRenderableWidget(nav("CHAINS", navX + 236, navY, navW));
        addRenderableWidget(nav("DAILY", navX + 354, navY, navW));
        addRenderableWidget(nav("ACCOUNTS", navX + 472, navY, navW));
        addRenderableWidget(Button.builder(Component.literal("CLOSE"), button ->
                Minecraft.getInstance().gui.setScreen(null))
                .bounds(left + 548, top + 18, 82, 22).build());

        if (!loaded) DESAdminClient.requestPage(page);
        int rowY = top + 145;
        int shown = Math.min(rows.size(), 8);
        for (int i = 0; i < shown; i++) {
            String[] fields = rows.get(i);
            String label = fields[0];
            String action = fields[1];
            String arg = fields.length > 2 ? fields[2] : "";
            String extra = fields.length > 3 ? fields[3] : "";
            addRenderableWidget(Button.builder(Component.literal(label), button ->
                    activate(action, arg, extra))
                    .bounds(left + 30, rowY + i * 27, 590, 23).build());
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
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int panelW = Math.min(650, width - 36);
        int panelH = Math.min(390, height - 36);
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;

        graphics.fill(0, 0, width, height, 0x99030A10);
        graphics.fill(left, top, left + panelW, top + panelH, BACKGROUND);
        graphics.fill(left, top, left + panelW, top + 4, CYAN);
        graphics.fill(left + 1, top + 1, left + panelW - 1, top + 70, PANEL);
        graphics.fill(left + 16, top + 16, left + 20, top + 52, CYAN);
        graphics.text(font, Component.literal("DRAGON EMPIRE"), left + 30, top + 16, TEXT);
        graphics.text(font, Component.literal("ADMINISTRATION // CLIENT CONSOLE"), left + 30, top + 34, MUTED);
        graphics.text(font, Component.literal("● LINK READY"), left + panelW - 112, top + 25, CYAN);
        graphics.fill(left + 14, top + 108, left + panelW - 14, top + panelH - 16, PANEL);
        graphics.text(font, Component.literal(page), left + 30, top + 122, CYAN);
        if (!loaded) {
            graphics.text(font, Component.literal("REQUESTING LIVE SERVER DATA..."), left + 30, top + 155, TEXT);
        } else if (rows.isEmpty()) {
            graphics.text(font, Component.literal("No entries available on this page."), left + 30, top + 158, MUTED);
        } else if (rows.size() > 8) {
            graphics.text(font, Component.literal("Showing 8 of " + rows.size() + " entries."), left + 30, top + panelH - 31, MUTED);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
