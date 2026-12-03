package com.esclavo2000.mod.client.gui;

import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.network.ModNetwork;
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
        super(Component.literal("-MENU- " + entity.getName().getString()));
        this.entity = entity;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int startY = 30;
        int btnW = 210;
        int btnH = 20;
        int gap = 24;

        // 1. Ruleta directa: quita 1 diamante del inventario y da un mineral al azar
        this.addRenderableWidget(Button.builder(Component.literal("1. Ruleta (1 Diamante -> Mineral al azar)"), btn -> {
            ModNetwork.sendToServer(this.entity.getId(), "SPIN_ROULETTE", "HIGH", "");
            this.onClose();
        }).bounds(centerX - btnW / 2, startY, btnW, btnH).build());

        // 2. Jugar (Gato / Timbiriche directo sin pedir papel ni lápiz)
        this.addRenderableWidget(Button.builder(Component.literal("2. Jugar (Gato / Timbiriche)"), btn -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new EsclavoGamesScreen(this, this.entity));
            }
        }).bounds(centerX - btnW / 2, startY + gap, btnW, btnH).build());

        // 3. Protección (Abre mini menú / inventario real para darle armadura y escudo)
        this.addRenderableWidget(Button.builder(Component.literal("3. Protección (Dar Armadura / Escudo)"), btn -> {
            ModNetwork.sendToServer(this.entity.getId(), "OPEN_ARMOR", "", "");
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 2, btnW, btnH).build());

        // 4. Hombro
        this.addRenderableWidget(Button.builder(Component.literal("4. Subir / Bajar del Hombro"), btn -> {
            ModNetwork.sendToServer(this.entity.getId(), "TOGGLE_SHOULDER", "", "");
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 3, btnW, btnH).build());

        // 5. Acertijos / Chistes en el chat
        this.addRenderableWidget(Button.builder(Component.literal("5. Acertijos / Chiste"), btn -> {
            ModNetwork.sendToServer(this.entity.getId(), "TELL_JOKE", "", "");
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 4, btnW, btnH).build());

        // 6. Minero Ciego (BFS) directo
        this.addRenderableWidget(Button.builder(Component.literal("6. Minero Ciego (Buscar Mineral BFS)"), btn -> {
            ModNetwork.sendToServer(this.entity.getId(), "MINE_BFS", "HARD", "ALL");
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 5, btnW, btnH).build());

        // 7. Crafteo Inteligente (Abre menú con slots para darle materiales y craftear)
        this.addRenderableWidget(Button.builder(Component.literal("7. Crafteo Inteligente (Dar Materiales)"), btn -> {
            ModNetwork.sendToServer(this.entity.getId(), "OPEN_SMART_CRAFT", "", "");
            this.onClose();
        }).bounds(centerX - btnW / 2, startY + gap * 6, btnW, btnH).build());

        // 8. Renombrar
        int renameY = startY + gap * 7 + 4;
        this.nameInput = new EditBox(this.font, centerX - btnW / 2, renameY, 144, 20, Component.literal("Nuevo nombre"));
        this.nameInput.setMaxLength(24);
        this.nameInput.setValue(this.entity.getName().getString());
        this.addRenderableWidget(this.nameInput);

        this.addRenderableWidget(Button.builder(Component.literal("Renombrar"), btn -> {
            String newName = this.nameInput.getValue().trim();
            if (!newName.isEmpty()) {
                ModNetwork.sendToServer(this.entity.getId(), "RENAME_BOT", newName, "");
                EsclavoEntity.CLIENT_HUD_NAME = newName;
                this.onClose();
            }
        }).bounds(centerX + 43, renameY, 62, 20).build());
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // Evita el desenfoque borroso de Minecraft 1.21.1
    }

    @Override
    public void renderBackground(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x77000000);
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, "-MENU- " + this.entity.getName().getString(), this.width / 2, 12, 0x58A6FF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}