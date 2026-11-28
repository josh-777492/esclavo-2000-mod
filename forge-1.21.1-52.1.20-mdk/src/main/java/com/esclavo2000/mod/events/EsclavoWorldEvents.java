package com.esclavo2000.mod.events;

import com.esclavo2000.mod.EsclavoMod;
import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.entity.ModEntities;
import com.esclavo2000.mod.network.EsclavoPythonBridge;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@SuppressWarnings("null")
@Mod.EventBusSubscriber(modid = EsclavoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class EsclavoWorldEvents {

    private static final String NBT_PERMANENT_DEAD = "esclavo2000_permanent_dead";
    private static final String NBT_WOOD_DONE = "esclavo2000_mission_wood";
    private static final String NBT_ZOMBIE_COUNT = "esclavo2000_zombie_kills";
    private static final String NBT_ZOMBIE_DONE = "esclavo2000_mission_zombies";
    private static final String NBT_NETHER_DONE = "esclavo2000_mission_nether";

    private static final Map<UUID, Integer> LOGIN_DELAY_TICKS = new HashMap<>();

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        EsclavoPythonBridge.connectAsync(event.getServer());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        LOGIN_DELAY_TICKS.put(player.getUUID(), 60); // 3 segundos (60 ticks) tras cargar

        String worldId = player.serverLevel().getServer().getWorldData().getLevelName();
        EsclavoPythonBridge.sendEvent("WORLD_LOADED", worldId, new JsonObject());
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;

        UUID uuid = player.getUUID();
        if (LOGIN_DELAY_TICKS.containsKey(uuid)) {
            int remaining = LOGIN_DELAY_TICKS.get(uuid) - 1;
            if (remaining > 0) {
                LOGIN_DELAY_TICKS.put(uuid, remaining);
            } else {
                LOGIN_DELAY_TICKS.remove(uuid);
                tryAutoSpawnCompanion(player);
            }
        }

        // Misión 1: Agarra 10 de madera -> Recompensa 1 palo
        CompoundTag data = player.getPersistentData();
        if (!data.getBoolean(NBT_WOOD_DONE)) {
            int totalLogs = 0;
            for (ItemStack stack : player.getInventory().items) {
                if (!stack.isEmpty() && stack.is(ItemTags.LOGS)) {
                    totalLogs += stack.getCount();
                }
            }
            if (totalLogs >= 10) {
                data.putBoolean(NBT_WOOD_DONE, true);
                giveReward(player, new ItemStack(Items.STICK, 1), "¡Misión completada (10 de madera)! Toma 1 palo.");
                sendMissionProgress(player, "WOOD", totalLogs);
            }
        }
    }

    private static void tryAutoSpawnCompanion(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (data.getBoolean(NBT_PERMANENT_DEAD)) {
            player.displayClientMessage(Component.literal("§c[Esclavo 2000] Murió definitivamente en este mundo. Crea un mundo nuevo para tener otro."), false);
            return;
        }

        ServerLevel level = player.serverLevel();
        AABB searchArea = player.getBoundingBox().inflate(128.0D);
        List<EsclavoEntity> existing = level.getEntitiesOfClass(EsclavoEntity.class, searchArea);

        if (existing.isEmpty()) {
            EsclavoEntity bot = ModEntities.ESCLAVO.get().create(level);
            if (bot != null) {
                bot.moveTo(player.getX() + 1.5D, player.getY(), player.getZ() + 1.5D, player.getYRot(), 0.0F);
                bot.tame(player);
                bot.setOrderedToSit(false);
                level.addFreshEntity(bot);
                player.displayClientMessage(Component.literal("§a[" + bot.getCustomBotName() + "]: ¡Hola! Ya estoy aquí para seguirte."), false);
            }
        }
    }

    // Misión 2: Mata 10 zombies -> Recompensa 5 de hierro + Muerte definitiva de Esclavo 2000
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof EsclavoEntity bot && !bot.level().isClientSide) {
            if (bot.getOwner() instanceof ServerPlayer owner) {
                owner.getPersistentData().putBoolean(NBT_PERMANENT_DEAD, true);
                owner.playNotifySound(SoundEvents.WITHER_DEATH, SoundSource.MASTER, 1.0F, 0.8F);
                owner.displayClientMessage(Component.literal("§4[" + bot.getCustomBotName() + "]: He muerto definitivamente en este mundo..."), false);
            }
            return;
        }

        if (event.getEntity() instanceof Zombie && event.getSource().getEntity() instanceof ServerPlayer player) {
            CompoundTag data = player.getPersistentData();
            if (!data.getBoolean(NBT_ZOMBIE_DONE)) {
                int kills = data.getInt(NBT_ZOMBIE_COUNT) + 1;
                data.putInt(NBT_ZOMBIE_COUNT, kills);
                if (kills >= 10) {
                    data.putBoolean(NBT_ZOMBIE_DONE, true);
                    giveReward(player, new ItemStack(Items.IRON_INGOT, 5), "¡Misión completada (10 zombies)! Toma 5 de hierro.");
                    sendMissionProgress(player, "ZOMBIES", kills);
                }
            }
        }
    }

    // Misión 3: Crea un portal al Nether -> Recompensa 1 escudo y 1 casco de hierro
    @SubscribeEvent
    public static void onPortalSpawn(BlockEvent.PortalSpawnEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ServerPlayer nearest = (ServerPlayer) level.getNearestPlayer(
                event.getPos().getX(), event.getPos().getY(), event.getPos().getZ(), 24.0D, false
        );
        if (nearest != null) {
            CompoundTag data = nearest.getPersistentData();
            if (!data.getBoolean(NBT_NETHER_DONE)) {
                data.putBoolean(NBT_NETHER_DONE, true);
                giveReward(nearest, new ItemStack(Items.SHIELD, 1), "¡Portal al Nether detectado! Toma 1 escudo y 1 casco de hierro.");
                giveReward(nearest, new ItemStack(Items.IRON_HELMET, 1), null);
                sendMissionProgress(nearest, "NETHER_PORTAL", 1);
            }
        }
    }

    private static void giveReward(ServerPlayer player, ItemStack reward, String chatMessage) {
        if (!player.getInventory().add(reward)) {
            player.drop(reward, false);
        }
        if (chatMessage != null) {
            player.displayClientMessage(Component.literal("§b[Bitácora] " + chatMessage), false);
        }
    }

    private static void sendMissionProgress(ServerPlayer player, String missionType, int count) {
        String worldId = player.serverLevel().getServer().getWorldData().getLevelName();
        JsonObject payload = new JsonObject();
        payload.addProperty("mission_type", missionType);
        payload.addProperty("count", count);
        EsclavoPythonBridge.sendEvent("MISSION_PROGRESS", worldId, payload);
    }
}