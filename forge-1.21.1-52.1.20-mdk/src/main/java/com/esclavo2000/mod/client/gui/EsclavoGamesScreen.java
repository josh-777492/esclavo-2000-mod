package com.esclavo2000.mod.client.gui;

import com.esclavo2000.mod.entity.EsclavoEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nonnull;

@SuppressWarnings("null")
public class EsclavoGamesScreen extends Screen {
    private final Screen parent;
    private final EsclavoEntity entity;
    private final String[] gatoBoard = {"", "", "", "", "", "", "", "", ""};
    private final Button[] gatoButtons = new Button[9];
    private String status = "Papel y Lápiz: Elige Gato (3x3) o Timbiriche (8x8 / 10x10)";

    public EsclavoGamesScreen(Screen parent, EsclavoEntity entity) {
        super(Component.literal("Jugar (Papel y Lápiz) - " + entity.getCustomBotName()));
        this.parent = parent;
        this.entity = entity;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int top = 46;

        for (int i = 0; i < 9; i++) {
            final int idx = i;
            int r = i / 3;
            int c = i % 3;
            gatoButtons[i] = Button.builder(Component.literal("-"), btn -> playGatoCell(idx))
                    .bounds(cx - 48 + c * 32, top + r * 24, 30, 22).build();
            this.addRenderableWidget(gatoButtons[i]);
        }

        this.addRenderableWidget(Button.builder(Component.literal("Reiniciar Gato 3x3"), btn -> resetGato())
                .bounds(cx - 110, top + 82, 105, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Timbiriche 8x8"), btn -> {
            this.status = "Timbiriche 8x8 activo: traza líneas rectas para cerrar cuadrados.";
        }).bounds(cx + 5, top + 82, 105, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Timbiriche 10x10"), btn -> {
            this.status = "Timbiriche 10x10 activo: partida larga iniciada.";
        }).bounds(cx - 55, top + 108, 110, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Volver"), btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(this.parent);
        }).bounds(cx - 45, top + 136, 90, 20).build());
    }

    private void playGatoCell(int idx) {
        if (!gatoBoard[idx].isEmpty()) return;
        gatoBoard[idx] = "X";
        gatoButtons[idx].setMessage(Component.literal("X"));

        if (checkWin("X")) {
            this.status = "¡Ganaste la partida de Gato (3x3)!";
            return;
        }

        for (int i = 0; i < 9; i++) {
            if (gatoBoard[i].isEmpty()) {
                gatoBoard[i] = "O";
                gatoButtons[i].setMessage(Component.literal("O"));
                if (checkWin("O")) {
                    this.status = this.entity.getCustomBotName() + " ganó la partida (O).";
                }
                return;
            }
        }
        this.status = "Empate ('Gato').";
    }

    private boolean checkWin(String s) {
        int[][] lines = {
                {0,1,2},{3,4,5},{6,7,8},
                {0,3,6},{1,4,7},{2,5,8},
                {0,4,8},{2,4,6}
        };
        for (int[] l : lines) {
            if (s.equals(gatoBoard[l[0]]) && s.equals(gatoBoard[l[1]]) && s.equals(gatoBoard[l[2]])) {
                return true;
            }
        }
        return false;
    }

    private void resetGato() {
        for (int i = 0; i < 9; i++) {
            gatoBoard[i] = "";
            gatoButtons[i].setMessage(Component.literal("-"));
        }
        this.status = "Tablero 3x3 reiniciado. Tu turno (X).";
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0x58A6FF);
        graphics.drawCenteredString(this.font, this.status, this.width / 2, 30, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}