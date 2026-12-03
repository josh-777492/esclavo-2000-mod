package com.esclavo2000.mod.client.gui;

import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.network.EsclavoPythonBridge;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nonnull;

@SuppressWarnings("null")
public class EsclavoMinerBfsScreen extends Screen {
    private final Screen parent;
    private final EsclavoEntity entity;
    private boolean hardMode = false;
    private String oreFilter = "ALL";

    public EsclavoMinerBfsScreen(Screen parent, EsclavoEntity entity) {
        super(Component.literal("Minero Ciego (BFS) - " + entity.getCustomBotName()));
        this.parent = parent;
        this.entity = entity;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        this.addRenderableWidget(Button.builder(Component.literal("Modo: Fácil (20 bloques)"), btn -> {
            this.hardMode = !this.hardMode;
            btn.setMessage(Component.literal(this.hardMode ? "Modo: Difícil (100 bloques)" : "Modo: Fácil (20 bloques)"));
        }).bounds(cx - 110, cy - 36, 220, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Filtro Libro: Todos (Hierro/Oro/Diamante)"), btn -> {
            this.oreFilter = switch (this.oreFilter) {
                case "ALL" -> "DIAMOND";
                case "DIAMOND" -> "GOLD";
                case "GOLD" -> "IRON";
                default -> "ALL";
            };
            btn.setMessage(Component.literal("Filtro Libro: " + this.oreFilter));
        }).bounds(cx - 110, cy - 10, 220, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Iniciar Minería BFS (1 Diamante)"), btn -> {
            JsonObject data = new JsonObject();
            data.addProperty("active", true);
            data.addProperty("context", "MINING_BFS");
            data.addProperty("difficulty", this.hardMode ? "HARD" : "EASY");
            data.addProperty("filter", this.oreFilter);
            data.addProperty("bot_name", this.entity.getCustomBotName());
            EsclavoPythonBridge.sendEvent("BFS_TRACE_UPDATE", null, data);
            this.onClose();
        }).bounds(cx - 110, cy + 16, 220, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Volver"), btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(this.parent);
        }).bounds(cx - 50, cy + 44, 100, 20).build());
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 24, 0x3FB950);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}