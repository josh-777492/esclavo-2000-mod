package com.esclavo2000.mod.client.gui;

import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.network.EsclavoPythonBridge;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nonnull;

@SuppressWarnings("null")
public class EsclavoMainMenuScreen extends Screen {

    private final EsclavoEntity entity;
    private EditBox nameInput;

    public EsclavoMainMenuScreen(EsclavoEntity entity) {
        super(Component.literal("-MENU- " + entity.getCustomBotName()));
        this.entity = entity;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int startY = 26;
        int btnW = 200;
        int btnH = 20;
        int gap = 22;

        // 1. Ruleta (1 diamante + probabilidad dinámica)
        this.addRenderableWidget(Button.builder(Component.literal("1. Ruleta (1 Diamante)"), btn -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new EsclavoRouletteScreen(this, this.entity));
            }
        }).bounds(centerX - btnW / 2, startY, btnW, btnH).build());

        // 2. Jugar (Papel y Lápiz: Gato 3x3 / Timbiriche 8x8 o 10x10)
        this.addRenderableWidget(Button.builder(Component.literal("2. Jugar (Papel y Lápiz)"), btn -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new EsclavoGamesScreen(this, this.entity));
            }
        }).bounds(centerX - btnW / 2, startY + gap, btnW, btnH).build());

        // 3. Protección (Equipar armadura / casco -> escudo completo)
        this.addRenderableWidget(Button.builder(Component.literal("3. Protección (Armadura / Escudo)"), btn -> {
            this.entity.requestOpenArmorMenu();
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 2, btnW, btnH).build());

        // 4. Hombro (Subir / Bajar — también con teclas K o J)
        this.addRenderableWidget(Button.builder(Component.literal("4. Subir / Bajar del Hombro (K/J)"), btn -> {
            this.entity.requestToggleShoulder();
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 3, btnW, btnH).build());

        // 5. Alimentar (Barra 0 a 20 desde el menú)
        this.addRenderableWidget(Button.builder(
                Component.literal("5. Alimentar (" + (int) this.entity.getBotHunger() + "/20)"),
                btn -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new EsclavoFeedScreen(this, this.entity));
                    }
                }
        ).bounds(centerX - btnW / 2, startY + gap * 4, btnW, btnH).build());

        // 6. Acertijos / Humor negro sin repetir desde Python
        this.addRenderableWidget(Button.builder(Component.literal("6. Acertijos / Chiste"), btn -> {
            EsclavoPythonBridge.sendEvent("REQUEST_JOKE", null, new JsonObject());
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 5, btnW, btnH).build());

        // 7. Búsqueda de minerales (Minero Automático Ciego - BFS)
        this.addRenderableWidget(Button.builder(Component.literal("7. Minero Ciego (BFS)"), btn -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new EsclavoMinerBfsScreen(this, this.entity));
            }
        }).bounds(centerX - btnW / 2, startY + gap * 6, btnW, btnH).build());

        // 8. Crafteo inteligente (BFS)
        this.addRenderableWidget(Button.builder(Component.literal("8. Crafteo Inteligente (BFS)"), btn -> {
            this.entity.requestOpenSmartCraftMenu();
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 7, btnW, btnH).build());

        // 9. Cambio de nombre editable en cualquier momento
        int renameY = startY + gap * 8 + 4;
        this.nameInput = new EditBox(this.font, centerX - btnW / 2, renameY, 136, 20, Component.literal("Nuevo nombre"));
        this.nameInput.setMaxLength(24);
        this.nameInput.setValue(this.entity.getCustomBotName());
        this.addRenderableWidget(this.nameInput);

        this.addRenderableWidget(Button.builder(Component.literal("Renombrar"), btn -> {
            String newName = this.nameInput.getValue().trim();
            if (!newName.isEmpty()) {
                this.entity.requestRename(newName);
            }
        }).bounds(centerX + 40, renameY, 60, 20).build());
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, "-MENU- " + this.entity.getCustomBotName(), this.width / 2, 10, 0x58A6FF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}