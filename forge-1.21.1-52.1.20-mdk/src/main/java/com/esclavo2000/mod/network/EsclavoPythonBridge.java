package com.esclavo2000.mod.network;

import com.esclavo2000.mod.entity.EsclavoEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("null")
public class EsclavoPythonBridge {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 8765;
    private static final ExecutorService IO_POOL = Executors.newCachedThreadPool();

    private static Socket socket;
    private static PrintWriter out;
    private static volatile boolean connected = false;

    public static void connectAsync(MinecraftServer server) {
        if (connected) return;
        IO_POOL.submit(() -> {
            Socket localSocket = null;
            BufferedReader in = null;
            PrintWriter localOut = null;
            try {
                localSocket = new Socket(HOST, PORT);
                localOut = new PrintWriter(
                        new OutputStreamWriter(localSocket.getOutputStream(), StandardCharsets.UTF_8),
                        true
                );
                in = new BufferedReader(
                        new InputStreamReader(localSocket.getInputStream(), StandardCharsets.UTF_8)
                );

                socket = localSocket;
                out = localOut;
                connected = true;

                String line;
                while ((line = in.readLine()) != null) {
                    final String jsonLine = line;
                    server.execute(() -> handleInboundJson(server, jsonLine));
                }
            } catch (Exception ignored) {
                // Reintentará cuando se vuelva a invocar connectAsync
            } finally {
                connected = false;
                out = null;
                socket = null;
                closeQuietly(in, localOut, localSocket);
            }
        });
    }

    public static void disconnect() {
        connected = false;
        Socket currentSocket = socket;
        PrintWriter currentOut = out;
        socket = null;
        out = null;
        closeQuietly(currentOut, currentSocket);
    }

    public static void sendEvent(String eventName, String worldId, JsonObject data) {
        IO_POOL.submit(() -> {
            try {
                Socket currentSocket = socket;
                PrintWriter currentOut = out;
                if (!connected || currentSocket == null || currentSocket.isClosed() || currentOut == null) {
                    return;
                }
                JsonObject root = new JsonObject();
                root.addProperty("event", eventName);
                if (worldId != null && !worldId.isEmpty()) {
                    root.addProperty("world_id", worldId);
                }
                root.add("data", data != null ? data : new JsonObject());
                currentOut.println(root.toString());
            } catch (Exception ignored) {
                connected = false;
            }
        });
    }

    private static void handleInboundJson(MinecraftServer server, String raw) {
        try {
            JsonObject msg = JsonParser.parseString(raw).getAsJsonObject();
            String event = msg.has("event") ? msg.get("event").getAsString() : "";
            JsonObject data = msg.has("data") && msg.get("data").isJsonObject()
                    ? msg.getAsJsonObject("data") : new JsonObject();

            ServerLevel overworld = server.overworld();
            if (overworld == null) return;

            switch (event) {
                case "CHAT_ANNOUNCE" -> {
                    String text = data.has("message") ? data.get("message").getAsString() : "";
                    if (!text.isEmpty()) {
                        server.getPlayerList().broadcastSystemMessage(Component.literal(text), false);
                    }
                }
                case "SPAWN_REWARD" -> {
                    if (data.has("items") && data.get("items").isJsonArray()) {
                        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                            data.getAsJsonArray("items").forEach(el -> {
                                Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(el.getAsString()));
                                if (item != null) {
                                    ItemStack stack = new ItemStack(item);
                                    if (!player.getInventory().add(stack)) {
                                        overworld.addFreshEntity(new ItemEntity(overworld, player.getX(), player.getY(), player.getZ(), stack));
                                    }
                                }
                            });
                        }
                    }
                }
                case "HUD_SYNC" -> {
                    EsclavoEntity.CLIENT_HUD_HEALTH = data.has("health") ? data.get("health").getAsFloat() : EsclavoEntity.CLIENT_HUD_HEALTH;
                    EsclavoEntity.CLIENT_HUD_HUNGER = data.has("hunger") ? data.get("hunger").getAsFloat() : EsclavoEntity.CLIENT_HUD_HUNGER;
                    EsclavoEntity.CLIENT_HUD_NAME = data.has("bot_name") ? data.get("bot_name").getAsString() : EsclavoEntity.CLIENT_HUD_NAME;
                }
                case "PERMANENT_DEATH" -> {
                    String audioId = data.has("audio_event")
                            ? data.get("audio_event").getAsString()
                            : "esclavo2000:sound.permanent_death_alarm";
                    SoundEvent sound = SoundEvent.createVariableRangeEvent(ResourceLocation.parse(audioId));
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        player.playNotifySound(sound, SoundSource.MASTER, 1.0F, 1.0F);
                        player.displayClientMessage(
                                Component.literal("§c[Muerte Definitiva] Esclavo 2000 ha muerto permanentemente en este mundo."),
                                false
                        );
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void closeQuietly(AutoCloseable... closeables) {
        for (AutoCloseable closeable : closeables) {
            if (closeable != null) {
                try {
                    closeable.close();
                } catch (Exception ignored) {
                }
            }
        }
    }
}