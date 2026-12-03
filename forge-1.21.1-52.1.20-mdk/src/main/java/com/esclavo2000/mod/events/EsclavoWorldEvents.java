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
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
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
    private static final String NBT_MISSION_STAGE = "esclavo2000_mission_stage";
    private static final String NBT_ANNOUNCED_ARRAY = "esclavo2000_announced_missions";

    private static final String NBT_ZOMBIE_COUNT = "esclavo2000_zombie_kills";
    private static final String NBT_SKELETON_COUNT = "esclavo2000_skeleton_kills";
    private static final String NBT_BLAZE_COUNT = "esclavo2000_blaze_kills";
    private static final String NBT_ENDERMAN_COUNT = "esclavo2000_enderman_kills";

    private static final int TOTAL_MISSIONS = 15;
    private static final Map<UUID, Integer> LOGIN_DELAY_TICKS = new HashMap<>();

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        EsclavoPythonBridge.connectAsync(event.getServer());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        LOGIN_DELAY_TICKS.put(player.getUUID(), 60); // 3 segundos tras cargar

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
                announceMissionIfNeverShown(player);
            }
            return;
        }

        CompoundTag data = player.getPersistentData();
        int stage = data.getInt(NBT_MISSION_STAGE);
        if (stage == 0) {
            stage = 1;
            data.putInt(NBT_MISSION_STAGE, 1);
        }

        announceMissionIfNeverShown(player);

        switch (stage) {
            case 1 -> {
                int logs = countLogs(player);
                if (logs >= 6) {
                    giveReward(player, new ItemStack(Items.BREAD, 4), "¡Misión 1 completada (6 de madera)! Toma 4 Panes.");
                    sendMissionProgress(player, "MISSION_1_WOOD", logs);
                    advanceToStage(player, 2);
                }
            }
            case 4 -> {
                int cobble = countItem(player, Items.COBBLESTONE);
                if (cobble >= 16) {
                    giveReward(player, new ItemStack(Items.STONE_SWORD, 1), "¡Misión 4 completada (16 de Adoquín)! Toma 1 Espada de Piedra y 4 Manzanas.");
                    giveReward(player, new ItemStack(Items.APPLE, 4), null);
                    sendMissionProgress(player, "MISSION_4_COBBLESTONE", cobble);
                    advanceToStage(player, 5);
                }
            }
            case 6 -> {
                int coal = countItem(player, Items.COAL);
                if (coal >= 10) {
                    giveReward(player, new ItemStack(Items.TORCH, 16), "¡Misión 6 completada (10 de Carbón)! Toma 16 Antorchas y 4 Filetes Cocinados.");
                    giveReward(player, new ItemStack(Items.COOKED_BEEF, 4), null);
                    sendMissionProgress(player, "MISSION_6_COAL", coal);
                    advanceToStage(player, 7);
                }
            }
            case 8 -> {
                int iron = countItem(player, Items.IRON_INGOT);
                if (iron >= 8) {
                    giveReward(player, new ItemStack(Items.SHIELD, 1), "¡Misión 8 completada (8 Lingotes de Hierro)! Toma 1 Escudo.");
                    sendMissionProgress(player, "MISSION_8_IRON", iron);
                    advanceToStage(player, 9);
                }
            }
            case 12 -> {
                int diamonds = countItem(player, Items.DIAMOND);
                if (diamonds >= 3) {
                    giveReward(player, new ItemStack(Items.GOLDEN_APPLE, 1), "¡Misión 12 completada (3 Diamantes)! Toma 1 Manzana Dorada y 8 Lingotes de Oro.");
                    giveReward(player, new ItemStack(Items.GOLD_INGOT, 8), null);
                    sendMissionProgress(player, "MISSION_12_DIAMONDS", diamonds);
                    advanceToStage(player, 13);
                }
            }
        }
    }

    // Misiones de crafteo específico (Misiones 2, 3, 5, 7 y 9)
    @SubscribeEvent
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        CompoundTag data = player.getPersistentData();
        int stage = data.getInt(NBT_MISSION_STAGE);
        ItemStack crafted = event.getCrafting();
        if (crafted.isEmpty()) return;

        if (stage == 2 && crafted.is(Items.STICK)) {
            giveReward(player, new ItemStack(Items.CRAFTING_TABLE, 1), "¡Misión 2 completada (Crafteaste Palos)! Toma 1 Mesa de Crafteo.");
            sendMissionProgress(player, "MISSION_2_CRAFT_STICK", 1);
            advanceToStage(player, 3);
        } else if (stage == 3 && crafted.is(Items.WOODEN_PICKAXE)) {
            giveReward(player, new ItemStack(Items.TORCH, 8), "¡Misión 3 completada (Pico de Madera)! Toma 8 Antorchas.");
            sendMissionProgress(player, "MISSION_3_WOOD_PICKAXE", 1);
            advanceToStage(player, 4);
        } else if (stage == 5 && crafted.is(Items.STONE_PICKAXE)) {
            giveReward(player, new ItemStack(Items.FURNACE, 1), "¡Misión 5 completada (Pico de Piedra)! Toma 1 Horno.");
            sendMissionProgress(player, "MISSION_5_STONE_PICKAXE", 1);
            advanceToStage(player, 6);
        } else if (stage == 7 && crafted.is(Items.CHEST)) {
            giveReward(player, new ItemStack(Items.WHITE_BED, 1), "¡Misión 7 completada (Cofre)! Toma 1 Cama.");
            sendMissionProgress(player, "MISSION_7_CRAFT_CHEST", 1);
            advanceToStage(player, 8);
        } else if (stage == 9 && crafted.is(Items.IRON_PICKAXE)) {
            giveReward(player, new ItemStack(Items.BUCKET, 1), "¡Misión 9 completada (Pico de Hierro)! Toma 1 Cubeta y 6 Filetes Cocinados.");
            giveReward(player, new ItemStack(Items.COOKED_BEEF, 6), null);
            sendMissionProgress(player, "MISSION_9_IRON_PICKAXE", 1);
            advanceToStage(player, 10);
        }
    }

    // Misiones de combate (Misiones 10, 11, 14 y 15)
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof EsclavoEntity bot && !bot.level().isClientSide) {
            if (bot.getOwner() instanceof ServerPlayer owner) {
                owner.getPersistentData().putBoolean(NBT_PERMANENT_DEAD, true);
                owner.playNotifySound(SoundEvents.WITHER_DEATH, SoundSource.MASTER, 1.0F, 0.8F);
                owner.displayClientMessage(Component.literal("§4[" + bot.getCustomBotName() + "]: He muerto definitivamente en este mundo no mames..."), false);
            }
            return;
        }

        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        CompoundTag data = player.getPersistentData();
        int stage = data.getInt(NBT_MISSION_STAGE);

        if (stage == 10 && event.getEntity() instanceof Zombie) {
            int kills = data.getInt(NBT_ZOMBIE_COUNT) + 1;
            data.putInt(NBT_ZOMBIE_COUNT, kills);
            if (kills >= 10) {
                giveReward(player, new ItemStack(Items.IRON_CHESTPLATE, 1), "¡Misión 10 completada (10 Zombies)! Toma 1 Pechera de Hierro.");
                sendMissionProgress(player, "MISSION_10_ZOMBIES", kills);
                advanceToStage(player, 11);
            }
        } else if (stage == 11 && event.getEntity() instanceof Skeleton) {
            int kills = data.getInt(NBT_SKELETON_COUNT) + 1;
            data.putInt(NBT_SKELETON_COUNT, kills);
            if (kills >= 8) {
                giveReward(player, new ItemStack(Items.BOW, 1), "¡Misión 11 completada (8 Esqueletos)! Toma 1 Arco y 32 Flechas.");
                giveReward(player, new ItemStack(Items.ARROW, 32), null);
                sendMissionProgress(player, "MISSION_11_SKELETONS", kills);
                advanceToStage(player, 12);
            }
        } else if (stage == 14) {
            if (event.getEntity() instanceof Blaze) {
                data.putInt(NBT_BLAZE_COUNT, data.getInt(NBT_BLAZE_COUNT) + 1);
            } else if (event.getEntity() instanceof EnderMan) {
                data.putInt(NBT_ENDERMAN_COUNT, data.getInt(NBT_ENDERMAN_COUNT) + 1);
            }
            int blazes = data.getInt(NBT_BLAZE_COUNT);
            int endermans = data.getInt(NBT_ENDERMAN_COUNT);
            if (blazes >= 6 && endermans >= 6) {
                giveReward(player, new ItemStack(Items.NETHERITE_INGOT, 1), "¡Misión 14 completada (6 Blazes y 6 Endermans)! Toma 1 Lingote de Netherite.");
                sendMissionProgress(player, "MISSION_14_BLAZE_ENDERMAN", blazes + endermans);
                advanceToStage(player, 15);
            }
        } else if (stage == 15 && event.getEntity() instanceof WitherBoss) {
            giveReward(player, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1), "¡Misión 15 completada (Wither derrotado)! Toma 1 Manzana Dorada Encantada y 3 Bloques de Diamante. ¡Has terminado todas las misiones!");
            giveReward(player, new ItemStack(Items.DIAMOND_BLOCK, 3), null);
            sendMissionProgress(player, "MISSION_15_WITHER", 1);
            advanceToStage(player, 16);
        }
    }

    // Misión 13: Portal al Nether
    @SubscribeEvent
    public static void onPortalSpawn(BlockEvent.PortalSpawnEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ServerPlayer nearest = (ServerPlayer) level.getNearestPlayer(
                event.getPos().getX(), event.getPos().getY(), event.getPos().getZ(), 24.0D, false
        );
        if (nearest != null) {
            CompoundTag data = nearest.getPersistentData();
            if (data.getInt(NBT_MISSION_STAGE) == 13) {
                giveReward(nearest, new ItemStack(Items.DIAMOND_HELMET, 1), "¡Misión 13 completada (Portal al Nether)! Toma 1 Casco de Diamante y 8 de Obsidiana.");
                giveReward(nearest, new ItemStack(Items.OBSIDIAN, 8), null);
                sendMissionProgress(nearest, "MISSION_13_NETHER_PORTAL", 1);
                advanceToStage(nearest, 14);
            }
        }
    }

    private static int countLogs(ServerPlayer player) {
        int total = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(ItemTags.LOGS)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static int countItem(ServerPlayer player, Item target) {
        int total = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(target)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void advanceToStage(ServerPlayer player, int nextStage) {
        CompoundTag data = player.getPersistentData();
        data.putInt(NBT_MISSION_STAGE, nextStage);
        announceMissionIfNeverShown(player);
    }

    private static boolean wasMissionAlreadyAnnounced(CompoundTag data, int stage) {
        int[] announced = data.getIntArray(NBT_ANNOUNCED_ARRAY);
        for (int id : announced) {
            if (id == stage) return true;
        }
        return false;
    }

    private static void markMissionAnnounced(CompoundTag data, int stage) {
        int[] oldArr = data.getIntArray(NBT_ANNOUNCED_ARRAY);
        int[] newArr = new int[oldArr.length + 1];
        System.arraycopy(oldArr, 0, newArr, 0, oldArr.length);
        newArr[oldArr.length] = stage;
        data.putIntArray(NBT_ANNOUNCED_ARRAY, newArr);
    }

    private static void announceMissionIfNeverShown(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        int stage = data.getInt(NBT_MISSION_STAGE);
        if (stage <= 0) {
            stage = 1;
            data.putInt(NBT_MISSION_STAGE, 1);
        }
        if (stage > TOTAL_MISSIONS || wasMissionAlreadyAnnounced(data, stage)) {
            return;
        }

        String missionText = switch (stage) {
            case 1 -> "§a[Misión 1/15 • Muy Básica]: §fConsigue 6 bloques de madera en tu inventario. §7(Recompensa: 4 Panes)";
            case 2 -> "§a[Misión 2/15 • Muy Básica]: §fCraftea Palos. §7(Recompensa: 1 Mesa de Crafteo)";
            case 3 -> "§a[Misión 3/15 • Básica]: §fCraftea 1 Pico de Madera. §7(Recompensa: 8 Antorchas)";
            case 4 -> "§a[Misión 4/15 • Básica]: §fPica y junta 16 de Adoquín. §7(Recompensa: Espada de Piedra + 4 Manzanas)";
            case 5 -> "§a[Misión 5/15 • Básica]: §fCraftea 1 Pico de Piedra. §7(Recompensa: 1 Horno)";
            case 6 -> "§a[Misión 6/15 • Básica]: §fConsigue 10 de Carbón en tu inventario. §7(Recompensa: 16 Antorchas + 4 Filetes)";
            case 7 -> "§e[Misión 7/15 • Intermedia]: §fCraftea 1 Cofre. §7(Recompensa: 1 Cama)";
            case 8 -> "§e[Misión 8/15 • Intermedia]: §fFunde y junta 8 Lingotes de Hierro. §7(Recompensa: 1 Escudo)";
            case 9 -> "§e[Misión 9/15 • Intermedia]: §fCraftea 1 Pico de Hierro. §7(Recompensa: 1 Cubeta + 6 Filetes)";
            case 10 -> "§e[Misión 10/15 • Intermedia]: §fElimina 10 Zombies. §7(Recompensa: 1 Pechera de Hierro)";
            case 11 -> "§6[Misión 11/15 • Avanzada]: §fElimina 8 Esqueletos. §7(Recompensa: 1 Arco + 32 Flechas)";
            case 12 -> "§6[Misión 12/15 • Avanzada]: §fConsigue 3 Diamantes en tu inventario. §7(Recompensa: Manzana Dorada + 8 de Oro)";
            case 13 -> "§c[Misión 13/15 • Difícil]: §fConstruye y enciende un Portal al Nether. §7(Recompensa: Casco de Diamante + 8 Obsidiana)";
            case 14 -> "§d[Misión 14/15 • Muy Difícil]: §fElimina 6 Blazes y 6 Endermans. §7(Recompensa: 1 Lingote de Netherite)";
            case 15 -> "§4[Misión 15/15 • Jefe Final]: §fInvoca y derrota al Wither. §7(Recompensa: Manzana Dorada Encantada + 3 Bloques de Diamante)";
            default -> "";
        };

        if (!missionText.isEmpty()) {
            markMissionAnnounced(data, stage);
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.1F);
            player.displayClientMessage(Component.literal(missionText), false);
        }
    }

    private static void tryAutoSpawnCompanion(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (data.getBoolean(NBT_PERMANENT_DEAD)) {
            player.displayClientMessage(Component.literal("§c[Esclavo 2000] Murió definitivamente en este mundo no mames lo mataste. Crea un mundo nuevo para tener otro."), false);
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
                player.displayClientMessage(Component.literal("§a[" + bot.getCustomBotName() + "]: ¡Hola! Ya ando aquí para seguirte amo ."), false);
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