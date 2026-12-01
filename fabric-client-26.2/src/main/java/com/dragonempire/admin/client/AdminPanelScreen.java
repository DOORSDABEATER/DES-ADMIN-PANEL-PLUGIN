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
    private static final int CYAN = 0xFF35D9E8;
    private static final int TEXT = 0xFFF0F7FA;
    private static final int MUTED = 0xFF91A7B5;

    private final String page;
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
        int panelW = Math.min(650, width - 36);
        int left = (width - panelW) / 2;
        int top = Math.max(18, (height - Math.min(390, height - 36)) / 2);
        int panelH = Math.min(390, height - 36);
        int navY = top + 76;
        int navX = left + 18;
        int navW = Math.max(70, (panelW - 36 - 4 * 6) / 5);

        addRenderableWidget(nav("OVERVIEW", navX, navY, navW));
        addRenderableWidget(nav("ABUSE", navX + navW + 6, navY, navW));
        addRenderableWidget(nav("CHAINS", navX + (navW + 6) * 2, navY, navW));
        addRenderableWidget(nav("DAILY", navX + (navW + 6) * 3, navY, navW));
        addRenderableWidget(nav("ACCOUNTS", navX + (navW + 6) * 4, navY, navW));
        addRenderableWidget(Button.builder(Component.literal("CLOSE"), button ->
                Minecraft.getInstance().gui.setScreen(null))
                .bounds(left + panelW - 92, top + 18, 76, 22).build());

        if (!loaded) DESAdminClient.requestPage(page);
        int rowY = top + 142;
        int rowStep = Math.max(21, Math.min(25, (panelH - 166) / 6));
        int buttonH = Math.min(22, rowStep - 2);
        int shown = Math.min(rows.size(), 6);
        for (int i = 0; i < shown; i++) {
            String[] fields = rows.get(i);
            String label = fields[0];
            String action = fields[1];
            String arg = fields.length > 2 ? fields[2] : "";
            String extra = fields.length > 3 ? fields[3] : "";
            addRenderableWidget(Button.builder(Component.literal(label), button ->
                    activate(action, arg, extra))
                    .bounds(left + 30, rowY + i * rowStep, panelW - 60, buttonH).build());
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
        int panelW = Math.min(650, width - 36);
        int panelH = Math.min(390, height - 36);
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;

        // Paint the complete background first. Calling super last is important:
        // Screen renders its widgets there, so drawing panels after super hides every button.
        graphics.fill(0, 0, width, height, 0x99030A10);
        graphics.fill(left, top, left + panelW, top + panelH, BACKGROUND);
        graphics.fill(left, top, left + panelW, top + 4, CYAN);
        graphics.fill(left + 1, top + 1, left + panelW - 1, top + 70, PANEL);
        graphics.fill(left + 16, top + 16, left + 20, top + 52, CYAN);
        graphics.text(font, Component.literal("DRAGON EMPIRE"), left + 30, top + 16, TEXT);
        graphics.text(font, Component.literal("ADMINISTRATION // CLIENT CONSOLE"), left + 30, top + 34, MUTED);
        graphics.text(font, Component.literal("● LINK READY"), left + panelW - 190, top + 25, CYAN);
        // Avoid an opaque content overlay: batched GUI fills can cover widget visuals.
        // A thin accent rule defines the content area without hiding its buttons.
        graphics.fill(left + 14, top + 108, left + panelW - 14, top + 109, CYAN);
        graphics.fill(left + 14, top + panelH - 17, left + panelW - 14, top + panelH - 16, 0x664B7180);
        graphics.text(font, Component.literal(page), left + 30, top + 122, CYAN);
        if (!loaded) {
            graphics.text(font, Component.literal("REQUESTING LIVE SERVER DATA..."), left + 30, top + 155, TEXT);
        } else if (rows.isEmpty()) {
            graphics.text(font, Component.literal("No entries available on this page."), left + 30, top + 158, MUTED);
        } else if (rows.size() > 6) {
            graphics.text(font, Component.literal("More entries available — use page navigation."), left + 30, top + panelH - 31, MUTED);
        }

        // Render buttons and other widgets above the custom panel backgrounds.
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
