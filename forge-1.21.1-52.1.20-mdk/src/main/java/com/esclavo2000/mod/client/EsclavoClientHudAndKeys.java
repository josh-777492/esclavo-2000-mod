package com.esclavo2000.mod.client;

import com.esclavo2000.mod.EsclavoMod;
import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Objects;

@Mod.EventBusSubscriber(modid = EsclavoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class EsclavoClientHudAndKeys {

    @SubscribeEvent
    public static void onRenderHud(CustomizeGuiOverlayEvent.Chat event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) return;

        AABB box = Objects.requireNonNull(player.getBoundingBox().inflate(64.0D));
        List<EsclavoEntity> nearby = player.level().getEntitiesOfClass(EsclavoEntity.class, box);
        if (nearby.isEmpty()) return;

        EsclavoEntity bot = nearby.get(0);
        String name = bot.getCustomBotName();
        float hp = bot.getHealth();
        float maxHp = bot.getMaxHealth();

        GuiGraphics graphics = Objects.requireNonNull(event.getGuiGraphics());
        Font font = Objects.requireNonNull(mc.font);
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        // Posición junto a la barra de vida del jugador (izquierda del hotbar)
        int x = (screenWidth / 2) - 91;
        int y = screenHeight - 52;
        int barWidth = 81;
        int filled = (int) ((hp / Math.max(1.0F, maxHp)) * barWidth);

        graphics.drawString(font, name + " (" + (int) hp + "/" + (int) maxHp + ")", x, y - 10, 0x58A6FF);
        graphics.fill(x, y, x + barWidth, y + 6, 0xAA161B22);
        graphics.fill(x, y, x + filled, y + 6, 0xFF3FB950);
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        if (event.getKey() != GLFW.GLFW_KEY_K && event.getKey() != GLFW.GLFW_KEY_J) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.screen != null || player == null) return;

        AABB box = Objects.requireNonNull(player.getBoundingBox().inflate(12.0D));
        List<EsclavoEntity> nearby = player.level().getEntitiesOfClass(EsclavoEntity.class, box);
        if (!nearby.isEmpty()) {
            ModNetwork.sendToServer(nearby.get(0).getId(), "TOGGLE_SHOULDER", "", "");
        }
    }
}