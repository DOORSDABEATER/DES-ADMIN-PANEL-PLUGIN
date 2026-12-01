package com.dragonempire.admin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AdminPanelScreen extends Screen {
    private static final int BACKGROUND = 0xF20A1019;
    private static final int PANEL = 0xF414202C;
    private static final int PANEL_ALT = 0xF51B2A38;
    private static final int CYAN = 0xFF35D9E8;
    private static final int TEXT = 0xFFF0F7FA;
    private static final int MUTED = 0xFF91A7B5;

    private String page = "OVERVIEW";

    public AdminPanelScreen() {
        super(Component.literal("Dragon Empire Admin Panel"));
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
        addRenderableWidget(nav("DAILY USE", navX + 354, navY, navW));
        addRenderableWidget(nav("ACCOUNTS", navX + 472, navY, navW));
        addRenderableWidget(Button.builder(Component.literal("CLOSE"), button ->
                Minecraft.getInstance().gui.setScreen(null))
                .bounds(left + 548, top + 18, 82, 22).build());
    }

    private Button nav(String label, int x, int y, int w) {
        return Button.builder(Component.literal(label), button -> {
            page = label;
            Minecraft.getInstance().gui.setScreen(new AdminPanelScreen(label));
        }).bounds(x, y, w, 22).build();
    }

    private AdminPanelScreen(String page) {
        this();
        this.page = page;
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

        if ("OVERVIEW".equals(page)) {
            drawCard(graphics, left + 30, top + 150, 184, "ADMIN ABUSE", "Built-in tools and command controls");
            drawCard(graphics, left + 232, top + 150, 184, "COMMAND CHAINS", "Your private saved sequences");
            drawCard(graphics, left + 434, top + 150, 184, "DAILY USE", "Teleport and world utilities");
            drawCard(graphics, left + 30, top + 232, 184, "ACCOUNT MANAGEMENT", "Player tools and account details");
            drawCard(graphics, left + 232, top + 232, 184, "ACTIVITY LOG", "Review recent admin actions");
            graphics.text(font, Component.literal("Paper server remains the authority for every admin action."),
                    left + 30, top + panelH - 38, MUTED);
        } else {
            graphics.fill(left + 30, top + 158, left + panelW - 30, top + 238, PANEL_ALT);
            graphics.text(font, Component.literal("WAITING FOR SERVER DATA"), left + 48, top + 178, TEXT);
            graphics.text(font, Component.literal("This page is connected to the client shell. Its server-side"),
                    left + 48, top + 198, MUTED);
            graphics.text(font, Component.literal("data and action handlers are the next implementation stage."),
                    left + 48, top + 214, MUTED);
        }
    }

    private void drawCard(GuiGraphicsExtractor graphics, int x, int y, int w, String title, String subtitle) {
        graphics.fill(x, y, x + w, y + 66, PANEL_ALT);
        graphics.fill(x, y, x + 3, y + 66, CYAN);
        graphics.text(font, Component.literal(title), x + 12, y + 12, TEXT);
        graphics.text(font, Component.literal(subtitle), x + 12, y + 34, MUTED);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
