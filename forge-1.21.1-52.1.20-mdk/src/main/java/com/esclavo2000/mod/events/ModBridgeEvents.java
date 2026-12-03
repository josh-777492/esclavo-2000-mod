package com.esclavo2000.mod.events;

import com.esclavo2000.mod.EsclavoMod;
import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.entity.ModEntities;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;

@SuppressWarnings("null")
public class ModBridgeEvents {
    private int woodCollected = 0;
    private int zombiesKilled = 0;
    private boolean netherPortalReported = false;

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String worldId = player.serverLevel().dimension().location().toString();
        Map<String, Object> data = new HashMap<>();
        data.put("player_name", player.getName().getString());
        EsclavoMod.getBridge().sendEvent("WORLD_LOADED", worldId, data);
    }

    @SubscribeEvent
    public void onItemPickup(PlayerEvent.ItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack stack = event.getStack();
        if (stack.is(Items.OAK_LOG) || stack.is(Items.SPRUCE_LOG) || stack.is(Items.BIRCH_LOG)
                || stack.is(Items.JUNGLE_LOG) || stack.is(Items.ACACIA_LOG) || stack.is(Items.DARK_OAK_LOG)
                || stack.is(Items.MANGROVE_LOG) || stack.is(Items.CHERRY_LOG)) {
            woodCollected += stack.getCount();
            String worldId = player.serverLevel().dimension().location().toString();
            EsclavoMod.getBridge().sendEvent(
                "MISSION_PROGRESS",
                worldId,
                Map.of("mission_type", "WOOD", "count", woodCollected)
            );
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof EsclavoEntity bot && !bot.level().isClientSide) {
            String worldId = bot.level().dimension().location().toString();
            EsclavoMod.getBridge().sendEvent(
                "ENTITY_DIED",
                worldId,
                Map.of(
                    "bot_name", bot.getCustomBotName(),
                    "health", 0.0D
                )
            );
            return;
        }

        if (event.getEntity() instanceof Zombie
                && event.getSource().getEntity() instanceof ServerPlayer player) {
            zombiesKilled++;
            String worldId = player.serverLevel().dimension().location().toString();
            EsclavoMod.getBridge().sendEvent(
                "MISSION_PROGRESS",
                worldId,
                Map.of("mission_type", "ZOMBIES", "count", zombiesKilled)
            );
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        var server = event.getServer();
        if (!netherPortalReported) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.level().dimension() == Level.NETHER) {
                    netherPortalReported = true;
                    String worldId = player.serverLevel().dimension().location().toString();
                    EsclavoMod.getBridge().sendEvent(
                        "MISSION_PROGRESS",
                        worldId,
                        Map.of("mission_type", "NETHER_PORTAL", "count", 1)
                    );
                    break;
                }
            }
        }

        JsonObject msg;
        while ((msg = EsclavoMod.getBridge().pollIncoming()) != null) {
            handlePythonMessage(server, msg);
        }
    }

    private void handlePythonMessage(net.minecraft.server.MinecraftServer server, JsonObject msg) {
        String eventName = msg.has("event") ? msg.get("event").getAsString() : "";
        JsonObject data = msg.has("data") && msg.get("data").isJsonObject()
            ? msg.getAsJsonObject("data")
            : new JsonObject();

        switch (eventName) {
            case "SPAWN_BOT" -> {
                String botName = data.has("bot_name") ? data.get("bot_name").getAsString() : "Esclavo 2000";
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    if (player.level() instanceof ServerLevel level) {
                        EsclavoEntity spawned = ModEntities.ESCLAVO.get().spawn(
                                level,
                                player.blockPosition().offset(2, 0, 0),
                                MobSpawnType.MOB_SUMMONED
                        );
                        if (spawned != null) {
                            spawned.setCustomBotName(botName);
                            spawned.tame(player);
                        }
                    }
                    player.sendSystemMessage(
                        Component.literal("[" + botName + "] ha aparecido cerca de ti.")
                    );
                }
            }
            case "CHAT_ANNOUNCE" -> {
                String text = data.has("message") ? data.get("message").getAsString() : "";
                if (!text.isBlank()) {
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        player.sendSystemMessage(Component.literal(text));
                    }
                }
            }
            case "SPAWN_REWARD" -> {
                if (data.has("items") && data.get("items").isJsonArray()) {
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        for (JsonElement el : data.getAsJsonArray("items")) {
                            String itemId = el.getAsString();
                            ItemStack reward = resolveRewardItem(itemId);
                            if (!reward.isEmpty()) {
                                player.getInventory().add(reward);
                            }
                        }
                    }
                }
            }
            case "PERMANENT_DEATH" -> {
                String audioEvent = data.has("audio_event") ? data.get("audio_event").getAsString() : "";
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    player.sendSystemMessage(
                        Component.literal("Muerte definitiva activada en este mundo. Audio: " + audioEvent)
                    );
                }
            }
            case "HUD_SYNC" -> {
                EsclavoEntity.CLIENT_HUD_NAME = data.has("bot_name") ? data.get("bot_name").getAsString() : EsclavoEntity.CLIENT_HUD_NAME;
                EsclavoEntity.CLIENT_HUD_HEALTH = data.has("health") ? data.get("health").getAsFloat() : EsclavoEntity.CLIENT_HUD_HEALTH;
                EsclavoEntity.CLIENT_HUD_HUNGER = data.has("hunger") ? data.get("hunger").getAsFloat() : EsclavoEntity.CLIENT_HUD_HUNGER;
            }
            default -> EsclavoMod.LOGGER.debug("Evento Python no manejado aún: {}", eventName);
        }
    }

    private ItemStack resolveRewardItem(String itemId) {
        return switch (itemId) {
            case "minecraft:stick" -> new ItemStack(Items.STICK, 1);
            case "minecraft:iron_ingot" -> new ItemStack(Items.IRON_INGOT, 1);
            case "minecraft:shield" -> new ItemStack(Items.SHIELD, 1);
            case "minecraft:iron_helmet" -> new ItemStack(Items.IRON_HELMET, 1);
            default -> ItemStack.EMPTY;
        };
    }
}