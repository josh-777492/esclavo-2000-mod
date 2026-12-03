package com.esclavo2000.mod.client.gui;

import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nonnull;

@SuppressWarnings("null")
public class EsclavoFeedScreen extends Screen {

    private final Screen parent;
    private final EsclavoEntity entity;
    private String statusMessage;

    public EsclavoFeedScreen(Screen parent, EsclavoEntity entity) {
        super(Component.literal("Alimentar - " + entity.getName().getString()));
        this.parent = parent;
        this.entity = entity;
        this.statusMessage = "Elige comida de tu inventario para alimentar a " + entity.getName().getString();
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int startY = this.height / 2 - 44;

        this.addRenderableWidget(Button.builder(Component.literal("Dar Pan (+5 hambre)"), btn -> {
            feedFromInventory(new ItemStack(Items.BREAD), "bread", 5);
        }).bounds(cx - 110, startY, 220, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Dar Manzana (+4 hambre)"), btn -> {
            feedFromInventory(new ItemStack(Items.APPLE), "apple", 4);
        }).bounds(cx - 110, startY + 24, 220, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Dar Carne Cocinada (+8 hambre)"), btn -> {
            feedFromInventory(new ItemStack(Items.COOKED_BEEF), "cooked_beef", 8);
        }).bounds(cx - 110, startY + 48, 220, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Dar Cualquier Comida en Mano"), btn -> {
            if (this.minecraft != null && this.minecraft.player != null) {
                LocalPlayer player = this.minecraft.player;
                ItemStack held = player.getMainHandItem();
                FoodProperties food = held.get(DataComponents.FOOD);
                if (food != null) {
                    int nutrition = food.nutrition() > 0 ? food.nutrition() : 4;
                    ModNetwork.sendToServer(this.entity.getId(), "FEED_BOT", String.valueOf(nutrition), "ANY");
                    EsclavoEntity.CLIENT_HUD_HUNGER = Math.min(20.0F, EsclavoEntity.CLIENT_HUD_HUNGER + nutrition);
                    this.statusMessage = "¡Alimento enviado! Hambre actual: " + (int) EsclavoEntity.CLIENT_HUD_HUNGER + "/20";
                } else {
                    this.statusMessage = "No tienes comida en tu mano principal.";
                }
            }
        }).bounds(cx - 110, startY + 72, 220, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Volver al Menú"), btn -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(this.parent);
            }
        }).bounds(cx - 55, startY + 102, 110, 20).build());
    }

    private void feedFromInventory(ItemStack targetType, String itemKey, int fallbackNutrition) {
        if (this.minecraft == null || this.minecraft.player == null) return;

        LocalPlayer player = this.minecraft.player;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(targetType.getItem())) {
                FoodProperties food = stack.get(DataComponents.FOOD);
                int nutrition = (food != null && food.nutrition() > 0) ? food.nutrition() : fallbackNutrition;
                ModNetwork.sendToServer(this.entity.getId(), "FEED_BOT", String.valueOf(nutrition), itemKey);
                EsclavoEntity.CLIENT_HUD_HUNGER = Math.min(20.0F, EsclavoEntity.CLIENT_HUD_HUNGER + nutrition);
                this.statusMessage = "¡Alimentado con " + targetType.getHoverName().getString() + "! Hambre: " + (int) EsclavoEntity.CLIENT_HUD_HUNGER + "/20";
                return;
            }
        }
        this.statusMessage = "No tienes " + targetType.getHoverName().getString() + " en tu inventario.";
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(
                this.font,
                this.title.getString() + " | Hambre: " + (int) EsclavoEntity.CLIENT_HUD_HUNGER + "/20",
                this.width / 2,
                22,
                0x3FB950
        );
        graphics.drawCenteredString(this.font, this.statusMessage, this.width / 2, 38, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}