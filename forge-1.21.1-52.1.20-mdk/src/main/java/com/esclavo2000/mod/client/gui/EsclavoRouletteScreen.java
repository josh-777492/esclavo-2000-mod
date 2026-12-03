package com.esclavo2000.mod.client.gui;

import com.esclavo2000.mod.entity.EsclavoEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nonnull;
import java.util.Random;

@SuppressWarnings("null")
public class EsclavoRouletteScreen extends Screen {
    private final Screen parent;
    private final EsclavoEntity entity;
    private String lastResult;
    private final Random random = new Random();

    public EsclavoRouletteScreen(Screen parent, EsclavoEntity entity) {
        super(Component.literal("Ruleta - " + entity.getCustomBotName()));
        this.parent = parent;
        this.entity = entity;
        this.lastResult = "[" + entity.getCustomBotName() + "] Usa 1 Diamante (o mineral de valor) para girar";
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        this.addRenderableWidget(Button.builder(Component.literal("Girar con Diamante / Netherite (+Prob. Raros)"), btn -> {
            this.lastResult = spinDynamic(true);
        }).bounds(cx - 130, cy - 24, 260, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Girar con Hierro / Oro / Bronce (-Prob. Raros)"), btn -> {
            this.lastResult = spinDynamic(false);
        }).bounds(cx - 130, cy + 2, 260, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Volver"), btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(this.parent);
        }).bounds(cx - 50, cy + 34, 100, 20).build());
    }

    private String spinDynamic(boolean highValueItem) {
        // Base: Netherite 5%, Diamante 10%, Oro 30%, Hierro 40%, Bronce 15%
        int roll = random.nextInt(100);
        String prefix = "[" + this.entity.getCustomBotName() + "] ";
        if (highValueItem) {
            if (roll < 10) return prefix + "¡Premio Mayor! Netherite (Probabilidad mejorada)";
            if (roll < 25) return prefix + "¡Ganaste Diamante! (Probabilidad mejorada)";
            if (roll < 55) return prefix + "Ganaste Oro";
            if (roll < 88) return prefix + "Ganaste Hierro";
            return prefix + "Ganaste Bronce";
        } else {
            if (roll < 2) return prefix + "¡Suerte extrema! Netherite";
            if (roll < 7) return prefix + "Ganaste Diamante";
            if (roll < 32) return prefix + "Ganaste Oro";
            if (roll < 77) return prefix + "Ganaste Hierro";
            return prefix + "Ganaste Bronce";
        }
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 24, 0xFFD700);
        graphics.drawCenteredString(this.font, this.lastResult, this.width / 2, this.height / 2 - 48, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}