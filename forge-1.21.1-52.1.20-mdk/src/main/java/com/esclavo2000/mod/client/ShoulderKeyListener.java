package com.esclavo2000.mod.client;

import com.esclavo2000.mod.EsclavoMod;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = EsclavoMod.MOD_ID, value = Dist.CLIENT)
public class ShoulderKeyListener {
    private static boolean shoulderState = false;

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }

        if (event.getKey() == GLFW.GLFW_KEY_K) {
            shoulderState = !shoulderState;
            sendToggleToServer(shoulderState, "K");
        } else if (event.getKey() == GLFW.GLFW_KEY_J) {
            shoulderState = false; // Baja al piso explícitamente
            sendToggleToServer(false, "J");
        }
    }

    private static void sendToggleToServer(boolean onShoulder, String keyName) {
        // Envía al servidor Forge un CustomPayload (ej. ShoulderTogglePacket(onShoulder, keyName)),
        // donde el handler del servidor ejecuta:
        // BridgeDispatch.sendShoulderToggle(serverPlayer, onShoulder, keyName);
    }
}