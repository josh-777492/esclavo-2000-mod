package com.esclavo2000.mod.entity;

import com.esclavo2000.mod.client.gui.EsclavoMainMenuScreen;
import com.esclavo2000.mod.network.EsclavoPythonBridge;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import javax.annotation.Nonnull;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

@SuppressWarnings("all")
public class EsclavoEntity extends TamableAnimal {
public static final List<String> JOKES_AND_LINES = List.of(
            "¿Qué le regalas a un niño sin brazos por Navidad? Nada, no podría abrirlo de todos modos.",
            "Acertijo: Platica entre curas: te intercambio dos de cinco por uno de diez (No hablan de dinero).",
            "¿Cómo llamas a un perro sin patas? En realidad no importa cómo lo llames, no va a venir de todos modos.",
            "Chiste fuerte: Sabes en que se parece un creeper y un niño de irak en guerra...? que los dos explotan.",
            "Acertijo: Cual es la nota musical favorita de un cura? (La Menor).",
            "En mi casa todos tocan un instrumento, mi madre el guitarra, yo la tambor, mi hermana piano y mi padre la viola.",
            "Que es lo que desea un niño ucraniano cuando ve una estrella fugaz... que sea una estrella fugaz",
            "Mama mama! me duele la cabeza. - Yyyyy normal con ese tumor",
            "¿Porqué corrieron al Papa delMcDonald' -Porque entendió mal eso del menú infantil",
            "Mama me das una galleta? - estan arriba del refri - pero mama no tengo galletas - aah pues si no hay brazos no hay galleta",
            "un niño le pregunta a su madre - mama que crees que seria de grande? - nada, tienes cancer"
            
    );


    private static final int TICKS_PER_5_MINUTES = 6000;
    private static final String DASHBOARD_EVENT_URL = "http://127.0.0.1:8765/evento";
    private static final HttpClient DASHBOARD_HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(350))
            .build();

    private static final EntityDataAccessor<String> DATA_BOT_NAME =
            SynchedEntityData.defineId(EsclavoEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_HUNGER =
            SynchedEntityData.defineId(EsclavoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_ON_SHOULDER =
            SynchedEntityData.defineId(EsclavoEntity.class, EntityDataSerializers.BOOLEAN);

    public static volatile String CLIENT_HUD_NAME = "Esclavo 2000";
    public static volatile float CLIENT_HUD_HEALTH = 20.0F;
    public static volatile float CLIENT_HUD_HUNGER = 20.0F;

    private final SimpleContainer protectionInventory = new SimpleContainer(9);
    private final SimpleContainer smartCraftInventory = new SimpleContainer(9);
    private final List<Integer> unusedPhraseIndices = new ArrayList<>();
    private final Random random = new Random();

    // Golpes restantes por slot de protectionInventory
    private final int[] slotRemainingHits = new int[9];
    private final Item[] slotTrackedItems = new Item[9];

    private String lastEquipmentSignature = "";
    private boolean hasProtectionActive = false;
    private int equipmentCooldownTicks = 0;

    private float lastReportedHealth = -1.0F;
    private float lastReportedHunger = -1.0F;
    private int syncTicker = 0;
    private int banterTickCounter = 0;
    private String currentActionLabel = "FOLLOW_PLAYER";

    public EsclavoEntity(EntityType<? extends TamableAnimal> entityType, Level level) {
        super(entityType, level);
        this.setTame(false, false);
        this.setCustomName(Component.literal("Esclavo 2000"));
        this.setCustomNameVisible(true);
        refillPhrasePool();
    }

    private void refillPhrasePool() {
        unusedPhraseIndices.clear();
        for (int i = 0; i < JOKES_AND_LINES.size(); i++) {
            unusedPhraseIndices.add(i);
        }
    }

    @Override
    protected void defineSynchedData(@Nonnull SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BOT_NAME, "Esclavo 2000");
        builder.define(DATA_HUNGER, 20.0F);
        builder.define(DATA_ON_SHOULDER, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.2D, 3.0F, 2.0F));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    protected boolean doesEmitEquipEvent(@Nonnull EquipmentSlot slot) {
        return false;
    }

    @Override
    protected boolean canRide(@Nonnull Entity vehicle) {
        return vehicle instanceof Player || super.canRide(vehicle);
    }

    private int getMaxHitsForStack(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.getItem() instanceof ArmorItem armor) {
            var mat = armor.getMaterial();
            if (mat == ArmorMaterials.NETHERITE) return 45;
            if (mat == ArmorMaterials.DIAMOND) return 32;
            if (mat == ArmorMaterials.IRON) return 18;
            if (mat == ArmorMaterials.CHAIN) return 14;
            if (mat == ArmorMaterials.GOLD) return 10;
            if (mat == ArmorMaterials.LEATHER) return 8;
            return 16;
        }
        if (stack.getItem() instanceof ShieldItem) {
            return 24;
        }
        return 0;
    }

    private void refreshDurabilityCountersFromInventory() {
        for (int i = 0; i < protectionInventory.getContainerSize(); i++) {
            ItemStack s = protectionInventory.getItem(i);
            if (s.isEmpty()) {
                slotTrackedItems[i] = null;
                slotRemainingHits[i] = 0;
            } else if (slotTrackedItems[i] != s.getItem() || slotRemainingHits[i] <= 0) {
                slotTrackedItems[i] = s.getItem();
                slotRemainingHits[i] = getMaxHitsForStack(s);
            }
        }
    }

    private float consumeArmorHitsOnDamage(float incomingDamage) {
        refreshDurabilityCountersFromInventory();

        int activePieces = 0;
        int brokenPieces = 0;
        List<String> brokenNames = new ArrayList<>();

        for (int i = 0; i < protectionInventory.getContainerSize(); i++) {
            ItemStack stack = protectionInventory.getItem(i);
            if (stack.isEmpty()) continue;

            boolean isProt = (stack.getItem() instanceof ArmorItem) || (stack.getItem() instanceof ShieldItem);
            if (!isProt) continue;

            activePieces++;
            slotRemainingHits[i]--;

            if (slotRemainingHits[i] <= 0) {
                brokenPieces++;
                brokenNames.add(stack.getHoverName().getString());

                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(
                            new ItemParticleOption(ParticleTypes.ITEM, stack.copy()),
                            this.getX(), this.getY() + 0.6D, this.getZ(),
                            10, 0.25D, 0.25D, 0.25D, 0.06D
                    );
                }
                this.playSound(SoundEvents.ITEM_BREAK, 0.9F, 1.0F);
                protectionInventory.setItem(i, ItemStack.EMPTY);
                slotTrackedItems[i] = null;
                slotRemainingHits[i] = 0;
            }
        }

        if (brokenPieces > 0) {
            lastEquipmentSignature = "";
            equipmentCooldownTicks = 0;
            syncProtectionEquipmentIfChanged();

            if (this.getOwner() instanceof ServerPlayer owner) {
                owner.sendSystemMessage(Component.literal(
                        "§c[" + this.getCustomBotName() + "]: Se rompió tu protección: §f"
                                + String.join(", ", brokenNames)
                ));
            }
            sendDashboardTelemetry("ARMOR_BROKEN", List.of(
                    "Piezas rotas: " + String.join(", ", brokenNames),
                    "Daño normal restaurado si no quedan piezas"
            ));
        }

        if (activePieces <= 0) {
            return incomingDamage;
        }

        // Reducción moderada (máx. 36% con 4+ piezas) para que siga recibiendo daño
        float reduction = Math.min(0.36F, activePieces * 0.09F);
        return Math.max(0.5F, incomingDamage * (1.0F - reduction));
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide) {
            if (equipmentCooldownTicks > 0) {
                equipmentCooldownTicks--;
            } else {
                syncProtectionEquipmentIfChanged();
            }

            if (this.isOnShoulderMode()) {
                this.getNavigation().stop();
                this.setDeltaMovement(0.0D, 0.0D, 0.0D);
                ServerPlayer carrier = null;
                if (this.getVehicle() instanceof ServerPlayer sp) {
                    carrier = sp;
                } else if (this.getOwner() instanceof ServerPlayer owner) {
                    carrier = owner;
                } else {
                    Player nearest = this.level().getNearestPlayer(this, 24.0D);
                    if (nearest instanceof ServerPlayer spNearest) {
                        carrier = spNearest;
                    }
                }

                if (carrier != null) {
                    if (!this.isPassenger() || this.getVehicle() != carrier) {
                        this.startRiding(carrier, true);
                        carrier.connection.send(new ClientboundSetPassengersPacket(carrier));
                    }
                    carrier.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, true, false));
                    carrier.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 0, true, false));
                    this.setPos(carrier.getX(), carrier.getY() + carrier.getEyeHeight() - 0.15D, carrier.getZ());
                    this.fallDistance = 0.0F;
                }
            } else if (this.isTame() && !this.isOrderedToSit() && this.getOwner() instanceof Player owner) {
                if (this.distanceToSqr(owner) > 256.0D) {
                    this.getNavigation().stop();
                    this.teleportTo(owner.getX() + 1.2D, owner.getY(), owner.getZ() + 1.2D);
                }
            }

            if (this.isTame()) {
                banterTickCounter++;
                if (banterTickCounter >= TICKS_PER_5_MINUTES) {
                    banterTickCounter = 0;
                    tellJokeOrPhrase(this.getOwner() instanceof ServerPlayer sp ? sp : null, true);
                }
            }

            syncTicker++;
            float currentHp = this.getHealth();
            float currentHunger = this.getBotHunger();
            CLIENT_HUD_NAME = this.getCustomBotName();
            CLIENT_HUD_HEALTH = currentHp;
            CLIENT_HUD_HUNGER = currentHunger;

            if (Math.abs(currentHp - this.lastReportedHealth) >= 0.05F
                    || Math.abs(currentHunger - this.lastReportedHunger) >= 0.05F) {
                this.lastReportedHealth = currentHp;
                this.lastReportedHunger = currentHunger;
                syncTicker = 0;
                sendDashboardTelemetry(this.currentActionLabel, List.of(
                        "Estado: " + this.currentActionLabel,
                        "Salud: " + String.format("%.1f", currentHp) + "/20",
                        "Hambre: " + String.format("%.1f", currentHunger) + "/20"
                ));
            }
        }
    }

    private void syncProtectionEquipmentIfChanged() {
        StringBuilder sig = new StringBuilder();
        for (int i = 0; i < protectionInventory.getContainerSize(); i++) {
            ItemStack s = protectionInventory.getItem(i);
            sig.append(i).append(':').append(s.isEmpty() ? "empty" : s.getItem().toString()).append(';');
        }
        String currentSig = sig.toString();
        if (currentSig.equals(lastEquipmentSignature)) {
            return;
        }
        lastEquipmentSignature = currentSig;
        equipmentCooldownTicks = 20;
        refreshDurabilityCountersFromInventory();

        ItemStack head = ItemStack.EMPTY;
        ItemStack chest = ItemStack.EMPTY;
        ItemStack legs = ItemStack.EMPTY;
        ItemStack feet = ItemStack.EMPTY;
        ItemStack offhand = ItemStack.EMPTY;

        boolean equipped = false;
        for (int i = 0; i < protectionInventory.getContainerSize(); i++) {
            ItemStack stack = protectionInventory.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof ArmorItem armor) {
                switch (armor.getEquipmentSlot()) {
                    case HEAD -> head = stack.copy();
                    case CHEST -> chest = stack.copy();
                    case LEGS -> legs = stack.copy();
                    case FEET -> feet = stack.copy();
                    default -> {}
                }
                equipped = true;
            } else if (stack.getItem() instanceof ShieldItem) {
                offhand = stack.copy();
                equipped = true;
            }
        }

        if (!ItemStack.matches(this.getItemBySlot(EquipmentSlot.HEAD), head)) {
            this.setItemSlot(EquipmentSlot.HEAD, head);
        }
        if (!ItemStack.matches(this.getItemBySlot(EquipmentSlot.CHEST), chest)) {
            this.setItemSlot(EquipmentSlot.CHEST, chest);
        }
        if (!ItemStack.matches(this.getItemBySlot(EquipmentSlot.LEGS), legs)) {
            this.setItemSlot(EquipmentSlot.LEGS, legs);
        }
        if (!ItemStack.matches(this.getItemBySlot(EquipmentSlot.FEET), feet)) {
            this.setItemSlot(EquipmentSlot.FEET, feet);
        }
        if (!ItemStack.matches(this.getItemBySlot(EquipmentSlot.OFFHAND), offhand)) {
            this.setItemSlot(EquipmentSlot.OFFHAND, offhand);
        }

        this.setDropChance(EquipmentSlot.HEAD, 0.0F);
        this.setDropChance(EquipmentSlot.CHEST, 0.0F);
        this.setDropChance(EquipmentSlot.LEGS, 0.0F);
        this.setDropChance(EquipmentSlot.FEET, 0.0F);
        this.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
        this.hasProtectionActive = equipped;
    }

    public void handleServerAction(ServerPlayer player, String action, String arg1, String arg2) {
        switch (action) {
            case "SPIN_ROULETTE" -> spinRouletteDiamond(player);
            case "GAME_DECISION" -> {
                this.currentActionLabel = "PLAY_GAME_" + arg1;
                sendDashboardTelemetry(this.currentActionLabel, List.of("Juego: " + arg1, "Decisión: " + arg2));
            }
            case "OPEN_ARMOR" -> {
                this.currentActionLabel = "EQUIP_ARMOR";
                sendDashboardTelemetry("EQUIP_ARMOR", List.of("Jugador abrió inventario de protección del bot"));
                player.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x1, id, inv, this.protectionInventory, 1),
                        Component.literal("Protección: Pon un Casco o Escudo")
                ));
            }
            case "OPEN_SMART_CRAFT" -> {
                this.currentActionLabel = "SMART_CRAFT_MENU";
                sendDashboardTelemetry("SMART_CRAFT_MENU", List.of("Jugador abrió mesa de Crafteo Inteligente BFS"));
                player.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x1, id, inv, this.smartCraftInventory, 1) {
                            @Override
                            public void removed(@Nonnull Player pClose) {
                                super.removed(pClose);
                                if (pClose instanceof ServerPlayer sp) {
                                    craftWithBlindBfs(sp);
                                }
                            }
                        },
                        Component.literal("Pon materiales y cierra (ESC) para BFS")
                ));
            }
            case "TOGGLE_SHOULDER" -> toggleShoulderMount(player);
            case "TELL_JOKE" -> tellJokeOrPhrase(player, false);
            case "MINE_BFS" -> runBlindBfsXrayMining(player);
            case "RENAME_BOT" -> {
                if (!arg1.isBlank()) {
                    this.setCustomBotName(arg1);
                    player.sendSystemMessage(Component.literal("§a[Esclavo 2000] Nombre cambiado a: " + arg1));
                    sendDashboardTelemetry("RENAME_BOT", List.of("Nombre actualizado a: " + arg1));
                }
            }
        }
    }

    private void toggleShoulderMount(ServerPlayer player) {
        if (this.isOnShoulderMode() || this.isPassenger() || this.getVehicle() != null) {
            this.setOnShoulderMode(false);
            this.stopRiding();
            this.teleportTo(player.getX() + 1.0D, player.getY(), player.getZ() + 1.0D);
            player.connection.send(new ClientboundSetPassengersPacket(player));
            this.currentActionLabel = "FOLLOW_PLAYER";
            player.sendSystemMessage(Component.literal("§e[" + this.getCustomBotName() + "]: Bajé de tu hombro."));
        } else {
            this.setOrderedToSit(false);
            this.getNavigation().stop();
            this.setDeltaMovement(0.0D, 0.0D, 0.0D);
            this.setPos(player.getX(), player.getY() + player.getEyeHeight() - 0.15D, player.getZ());
            boolean mounted = this.startRiding(player, true);
            if (!mounted) {
                player.ejectPassengers();
                mounted = this.startRiding(player, true);
            }
            if (mounted) {
                player.connection.send(new ClientboundSetPassengersPacket(player));
            }
            this.setOnShoulderMode(mounted);
            this.currentActionLabel = mounted ? "ON_SHOULDER" : "FOLLOW_PLAYER";
            player.sendSystemMessage(Component.literal(
                    mounted
                            ? "§a[" + this.getCustomBotName() + "]: ¡Subí a tu hombro!"
                            : "§c[" + this.getCustomBotName() + "]: No pude subir a tu hombro ahora mismo."
            ));
        }
        sendDashboardTelemetry(this.currentActionLabel, List.of(
                this.isOnShoulderMode()
                        ? this.getCustomBotName() + " subió al hombro de " + player.getName().getString()
                        : this.getCustomBotName() + " bajó al piso junto a " + player.getName().getString()
        ));
    }

    @Override
    public boolean canRiderInteract() {
        return true;
    }

    private void spinRouletteDiamond(ServerPlayer player) {
        boolean paid = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(Items.DIAMOND)) {
                stack.shrink(1);
                paid = true;
                break;
            }
        }
        if (!paid) {
            player.sendSystemMessage(Component.literal("§c[Ruleta - " + this.getCustomBotName() + "]: Necesitas al menos 1 Diamante en tu inventario."));
            return;
        }

        ItemStack[] pool = {
                new ItemStack(Items.NETHERITE_INGOT, 1),
                new ItemStack(Items.DIAMOND, 2),
                new ItemStack(Items.EMERALD, 4),
                new ItemStack(Items.GOLD_INGOT, 5),
                new ItemStack(Items.IRON_INGOT, 8),
                new ItemStack(Items.REDSTONE, 12),
                new ItemStack(Items.LAPIS_LAZULI, 10),
                new ItemStack(Items.COAL, 16)
        };
        ItemStack prize = pool[random.nextInt(pool.length)].copy();
        if (!player.getInventory().add(prize)) {
            player.drop(prize, false);
        }
        this.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.2F);
        this.currentActionLabel = "ROULETTE_SPIN";
        player.sendSystemMessage(Component.literal("§6[Ruleta - " + this.getCustomBotName() + "]: ¡Entregaste 1 Diamante y ganaste " + prize.getCount() + "x " + prize.getHoverName().getString() + "!"));
        sendDashboardTelemetry("ROULETTE_SPIN", List.of("Jugador apostó 1 Diamante", "Premio entregado: " + prize.getCount() + "x " + prize.getHoverName().getString()));
    }

    private static class CraftStateNode {
        final Map<Item, Integer> items;
        final List<ItemStack> craftedHistory;

        CraftStateNode(Map<Item, Integer> items, List<ItemStack> craftedHistory) {
            this.items = items;
            this.craftedHistory = craftedHistory;
        }

        String stateSignature() {
            TreeMap<String, Integer> sorted = new TreeMap<>();
            for (Map.Entry<Item, Integer> e : items.entrySet()) {
                if (e.getValue() > 0) sorted.put(e.getKey().toString(), e.getValue());
            }
            return sorted.toString();
        }
    }

    private void craftWithBlindBfs(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;

        Map<Item, Integer> initialCounts = new HashMap<>();
        int totalInputItems = 0;
        for (int i = 0; i < this.smartCraftInventory.getContainerSize(); i++) {
            ItemStack s = this.smartCraftInventory.getItem(i);
            if (!s.isEmpty()) {
                initialCounts.merge(s.getItem(), s.getCount(), Integer::sum);
                totalInputItems += s.getCount();
            }
        }

        if (totalInputItems == 0) {
            player.sendSystemMessage(Component.literal("§e[Crafteo BFS]: No colocaste materiales en el menú."));
            return;
        }

        List<RecipeHolder<CraftingRecipe>> allRecipes = server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING);
        Queue<CraftStateNode> queue = new ArrayDeque<>();
        Set<String> visitedStates = new HashSet<>();

        CraftStateNode root = new CraftStateNode(initialCounts, List.of());
        queue.add(root);
        visitedStates.add(root.stateSignature());

        CraftStateNode bestGoalNode = null;
        int statesExplored = 0;
        int maxStates = 1200;

        while (!queue.isEmpty() && statesExplored < maxStates) {
            CraftStateNode current = queue.poll();
            statesExplored++;

            if (!current.craftedHistory.isEmpty()) {
                bestGoalNode = current;
                ItemStack lastMade = current.craftedHistory.get(current.craftedHistory.size() - 1);
                if (current.craftedHistory.size() >= 2 || isFinalUsefulItem(lastMade)) {
                    break;
                }
            }

            for (RecipeHolder<CraftingRecipe> holder : allRecipes) {
                CraftingRecipe recipe = holder.value();
                ItemStack result = recipe.getResultItem(server.registryAccess());
                if (result.isEmpty()) continue;

                Map<Item, Integer> nextItems = tryApplyRecipeToCounts(current.items, recipe);
                if (nextItems != null) {
                    nextItems.merge(result.getItem(), result.getCount(), Integer::sum);
                    List<ItemStack> nextHistory = new ArrayList<>(current.craftedHistory);
                    nextHistory.add(result.copy());

                    CraftStateNode nextNode = new CraftStateNode(nextItems, nextHistory);
                    String sig = nextNode.stateSignature();
                    if (!visitedStates.contains(sig)) {
                        visitedStates.add(sig);
                        queue.add(nextNode);
                    }
                }
            }
        }

        this.smartCraftInventory.clearContent();

        if (bestGoalNode != null) {
            for (Map.Entry<Item, Integer> entry : bestGoalNode.items.entrySet()) {
                int qty = entry.getValue();
                while (qty > 0) {
                    int give = Math.min(qty, entry.getKey().getDefaultMaxStackSize());
                    ItemStack outStack = new ItemStack(entry.getKey(), give);
                    if (!player.getInventory().add(outStack)) player.drop(outStack, false);
                    qty -= give;
                }
            }

            ItemStack finalItem = bestGoalNode.craftedHistory.get(bestGoalNode.craftedHistory.size() - 1);
            List<String> stepsText = new ArrayList<>();
            for (ItemStack st : bestGoalNode.craftedHistory) {
                stepsText.add(st.getCount() + "x " + st.getHoverName().getString());
            }

            this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.2F);
            this.currentActionLabel = "SMART_CRAFT_BFS";
            player.sendSystemMessage(Component.literal(
                    "§a[Crafteo BFS - " + this.getCustomBotName() + "]: Analicé " + totalInputItems
                            + " materiales (" + statesExplored + " estados BFS) y crafteé: §f"
                            + String.join(" -> ", stepsText)
            ));
            sendDashboardTelemetry("SMART_CRAFT_BFS", List.of(
                    "Crafteo BFS (" + statesExplored + " estados): " + String.join(" -> ", stepsText),
                    "Resultado final: " + finalItem.getHoverName().getString()
            ));
        } else {
            for (Map.Entry<Item, Integer> entry : initialCounts.entrySet()) {
                int qty = entry.getValue();
                while (qty > 0) {
                    int give = Math.min(qty, entry.getKey().getDefaultMaxStackSize());
                    ItemStack back = new ItemStack(entry.getKey(), give);
                    if (!player.getInventory().add(back)) player.drop(back, false);
                    qty -= give;
                }
            }
            player.sendSystemMessage(Component.literal("§e[Crafteo BFS]: Analicé " + totalInputItems + " ítems pero no coinciden con ninguna receta (materiales devueltos)."));
        }
    }

    private boolean isFinalUsefulItem(ItemStack stack) {
        String id = stack.getItem().toString();
        return id.contains("pickaxe") || id.contains("sword") || id.contains("axe")
                || id.contains("shovel") || id.contains("helmet") || id.contains("chestplate")
                || id.contains("crafting_table") || id.contains("furnace") || id.contains("torch");
    }

    @Nullable
    private Map<Item, Integer> tryApplyRecipeToCounts(Map<Item, Integer> currentCounts, CraftingRecipe recipe) {
        Map<Item, Integer> copy = new HashMap<>(currentCounts);
        for (Ingredient ing : recipe.getIngredients()) {
            if (ing.isEmpty()) continue;
            boolean matched = false;
            for (Map.Entry<Item, Integer> entry : copy.entrySet()) {
                if (entry.getValue() > 0 && ing.test(new ItemStack(entry.getKey()))) {
                    entry.setValue(entry.getValue() - 1);
                    matched = true;
                    break;
                }
            }
            if (!matched) return null;
        }
        return copy;
    }

    public void runBlindBfsXrayMining(ServerPlayer player) {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        final int radius = 30;
        BlockPos start = this.blockPosition();
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();

        queue.add(start);
        visited.add(start.asLong());

        BlockPos foundOre = null;
        String foundOreName = null;
        int explored = 0;

        int[][] dirs = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            explored++;

            BlockState state = serverLevel.getBlockState(current);
            String oreName = identifyAnyOre(state.getBlock());
            if (oreName != null) {
                foundOre = current;
                foundOreName = oreName;
                break;
            }

            for (int[] d : dirs) {
                int nx = current.getX() + d[0];
                int ny = current.getY() + d[1];
                int nz = current.getZ() + d[2];

                if (Math.abs(nx - start.getX()) > radius
                        || Math.abs(ny - start.getY()) > radius
                        || Math.abs(nz - start.getZ()) > radius) {
                    continue;
                }

                long packed = BlockPos.asLong(nx, ny, nz);
                if (!visited.contains(packed)) {
                    visited.add(packed);
                    queue.add(new BlockPos(nx, ny, nz));
                }
            }
        }

        this.currentActionLabel = "XRAY_BFS_30";
        if (foundOre != null) {
            if (this.isOnShoulderMode() || this.isPassenger()) {
                this.setOnShoulderMode(false);
                this.stopRiding();
            }
            this.setOrderedToSit(false);
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
            this.swing(InteractionHand.MAIN_HAND);

            Block oreBlock = serverLevel.getBlockState(foundOre).getBlock();
            Item dropItem = getOreDropItem(oreBlock);
            serverLevel.destroyBlock(foundOre, false);

            if (dropItem != Items.AIR) {
                ItemStack minedStack = new ItemStack(dropItem, 1);
                if (!player.getInventory().add(minedStack)) {
                    player.drop(minedStack, false);
                }
            }

            this.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.1F);
            player.sendSystemMessage(Component.literal(
                    "§a[" + this.getCustomBotName() + " X-Ray BFS]: ¡Primer mineral encontrado en 30 bloques: §e"
                            + foundOreName + "§a en [" + foundOre.getX() + ", " + foundOre.getY() + ", " + foundOre.getZ()
                            + "] (nodos BFS analizados: " + explored + ")!"
            ));
            sendDashboardTelemetry("XRAY_BFS_30", List.of(
                    "Minería BFS: Extrajo " + foundOreName + " (" + explored + " nodos analizados)",
                    "Coordenadas: [" + foundOre.getX() + ", " + foundOre.getY() + ", " + foundOre.getZ() + "]"
            ));
        } else {
            player.sendSystemMessage(Component.literal(
                    "§c[" + this.getCustomBotName() + " X-Ray BFS]: Analicé " + explored
                            + " bloques en un radio de 30 alrededor de mí y no hay menas."
            ));
            sendDashboardTelemetry("XRAY_BFS_30", List.of("Minería BFS: Sin menas en radio de 30 (" + explored + " nodos)"));
        }
    }

    private String identifyAnyOre(Block block) {
        if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) return "DIAMANTE";
        if (block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE) return "ESMERALDA";
        if (block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE || block == Blocks.NETHER_GOLD_ORE) return "ORO";
        if (block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE) return "HIERRO";
        if (block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE) return "REDSTONE";
        if (block == Blocks.LAPIS_ORE || block == Blocks.DEEPSLATE_LAPIS_ORE) return "LAPISLÁZULI";
        if (block == Blocks.COPPER_ORE || block == Blocks.DEEPSLATE_COPPER_ORE) return "COBRE";
        if (block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE) return "CARBÓN";
        if (block == Blocks.ANCIENT_DEBRIS) return "ESCOMBROS ANCESTRALES";
        return null;
    }

    private Item getOreDropItem(Block block) {
        if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) return Items.DIAMOND;
        if (block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE) return Items.EMERALD;
        if (block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE || block == Blocks.NETHER_GOLD_ORE) return Items.RAW_GOLD;
        if (block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE) return Items.RAW_IRON;
        if (block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE) return Items.REDSTONE;
        if (block == Blocks.LAPIS_ORE || block == Blocks.DEEPSLATE_LAPIS_ORE) return Items.LAPIS_LAZULI;
        if (block == Blocks.COPPER_ORE || block == Blocks.DEEPSLATE_COPPER_ORE) return Items.RAW_COPPER;
        if (block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE) return Items.COAL;
        if (block == Blocks.ANCIENT_DEBRIS) return Items.ANCIENT_DEBRIS;
        return Items.AIR;
    }

    public void tellJokeOrPhrase(@Nullable ServerPlayer targetPlayer, boolean periodic) {
        if (this.level().isClientSide) return;
        if (unusedPhraseIndices.isEmpty()) refillPhrasePool();
        int pickIdx = random.nextInt(unusedPhraseIndices.size());
        String line = JOKES_AND_LINES.get(unusedPhraseIndices.remove(pickIdx));

        String formatted = (periodic ? "§b[" : "§e[") + this.getCustomBotName() + "]: §f" + line;
        if (targetPlayer != null) {
            targetPlayer.sendSystemMessage(Component.literal(formatted));
        } else if (this.getOwner() instanceof ServerPlayer owner) {
            owner.sendSystemMessage(Component.literal(formatted));
        }

        this.currentActionLabel = periodic ? "IDLE_BANTER" : "TELL_JOKE";
        sendDashboardTelemetry(this.currentActionLabel, List.of(line));
    }

    public void sendDashboardTelemetry(String action, List<String> decisionNodes) {
        MinecraftServer server = this.getServer();
        String worldId = server != null ? server.getWorldData().getLevelName() : "default_world";

        JsonObject hpData = new JsonObject();
        hpData.addProperty("bot_name", this.getCustomBotName());
        hpData.addProperty("health", this.getHealth());
        hpData.addProperty("max_health", this.getMaxHealth());
        hpData.addProperty("hunger", this.getBotHunger());
        hpData.addProperty("action", action);
        EsclavoPythonBridge.sendEvent("HEALTH_SYNC", worldId, hpData);

        JsonObject trace = new JsonObject();
        trace.addProperty("active", true);
        trace.addProperty("context", action);
        trace.addProperty("bot_name", this.getCustomBotName());
        trace.addProperty("health", this.getHealth());
        trace.addProperty("hunger", this.getBotHunger());
        JsonArray nodesArr = new JsonArray();
        for (String step : decisionNodes) nodesArr.add(step);
        trace.add("nodes", nodesArr);
        EsclavoPythonBridge.sendEvent("BFS_TRACE_UPDATE", worldId, trace);

        String detalle = decisionNodes.isEmpty() ? action : String.join(" | ", decisionNodes);
        String jugadaBot = "";
        if (action.startsWith("PLAY_GAME_") && decisionNodes.size() >= 2) {
            jugadaBot = decisionNodes.get(1).replace("Decisión:", "").trim();
        }

        JsonObject dashPayload = new JsonObject();
        dashPayload.addProperty("tipo", action);
        dashPayload.addProperty("actor", this.getCustomBotName());
        dashPayload.addProperty("detalle", detalle);
        dashPayload.addProperty("jugada_bot", jugadaBot);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(DASHBOARD_EVENT_URL))
                .timeout(Duration.ofMillis(500))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(dashPayload.toString(), StandardCharsets.UTF_8))
                .build();
        DASHBOARD_HTTP.sendAsync(req, HttpResponse.BodyHandlers.discarding());
    }

    @Override
    public boolean hurt(@Nonnull DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player && !player.isShiftKeyDown()) {
            ItemStack weapon = player.getMainHandItem();
            boolean holdingWeapon = weapon.is(ItemTags.SWORDS) || weapon.is(ItemTags.AXES);
            if (!holdingWeapon) return false;
        }

        float adjustedAmount = amount;
        if (!this.level().isClientSide) {
            adjustedAmount = consumeArmorHitsOnDamage(amount);
        }

        boolean result = super.hurt(source, adjustedAmount);
        if (!this.level().isClientSide && result) {
            sendDashboardTelemetry("DAMAGED", List.of(
                    "Daño base: " + String.format("%.1f", amount) + " -> aplicado: " + String.format("%.1f", adjustedAmount),
                    "Vida restante: " + String.format("%.1f", this.getHealth())
            ));
        }
        return result;
    }

    @Override
    public InteractionResult mobInteract(@Nonnull Player player, @Nonnull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;

        ItemStack held = player.getItemInHand(hand);
        FoodProperties food = held.get(DataComponents.FOOD);

        if (food != null) {
            if (!this.level().isClientSide) {
                int nutrition = food.nutrition() > 0 ? food.nutrition() : 4;
                float newHunger = Math.min(20.0F, this.getBotHunger() + nutrition);
                this.setBotHunger(newHunger);

                float instantHeal = Math.max(4.0F, nutrition * 1.0F);
                this.setHealth(Math.min(this.getMaxHealth(), this.getHealth() + instantHeal));
                this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, false));

                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.playSound(SoundEvents.GENERIC_EAT, 1.0F, 1.0F);
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 0.8D, this.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);
                }
                player.sendSystemMessage(Component.literal("§a[" + this.getCustomBotName() + "]: ¡Ñam! Vida: " + (int) this.getHealth() + "/20 | Hambre: " + (int) newHunger + "/20"));
                sendDashboardTelemetry("FEED_DIRECT", List.of("Jugador alimentó al bot (" + held.getHoverName().getString() + ")", "Vida: " + this.getHealth() + " | Hambre: " + newHunger));
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (!this.level().isClientSide && !this.isTame()) {
            this.tame(player);
            this.setOrderedToSit(false);
            this.navigation.stop();
        }

        if (this.level().isClientSide) {
            openMainMenuClient();
        }

        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @OnlyIn(Dist.CLIENT)
    private void openMainMenuClient() {
        Minecraft.getInstance().setScreen(new EsclavoMainMenuScreen(this));
    }

    public String getCustomBotName() {
        return this.entityData.get(DATA_BOT_NAME);
    }

    public void setCustomBotName(String name) {
        this.entityData.set(DATA_BOT_NAME, name);
        this.setCustomName(Component.literal(name));
        this.setCustomNameVisible(true);
    }

    public float getBotHunger() {
        return this.entityData.get(DATA_HUNGER);
    }

    public void setBotHunger(float hunger) {
        this.entityData.set(DATA_HUNGER, Math.max(0.0F, Math.min(20.0F, hunger)));
    }

    public boolean isOnShoulderMode() {
        return this.entityData.get(DATA_ON_SHOULDER);
    }

    public void setOnShoulderMode(boolean onShoulder) {
        this.entityData.set(DATA_ON_SHOULDER, onShoulder);
    }

    @Override
    public void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("BotName", this.getCustomBotName());
        tag.putFloat("BotHunger", this.getBotHunger());
        tag.putBoolean("OnShoulder", this.isOnShoulderMode());
        tag.putIntArray("SlotHits", this.slotRemainingHits);
    }

    @Override
    public void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BotName")) this.setCustomBotName(tag.getString("BotName"));
        if (tag.contains("BotHunger")) this.setBotHunger(tag.getFloat("BotHunger"));
        if (tag.contains("OnShoulder")) this.setOnShoulderMode(tag.getBoolean("OnShoulder"));
        if (tag.contains("SlotHits")) {
            int[] loaded = tag.getIntArray("SlotHits");
            for (int i = 0; i < Math.min(loaded.length, this.slotRemainingHits.length); i++) {
                this.slotRemainingHits[i] = loaded[i];
            }
        }
    }

    @Override
    public boolean isFood(@Nonnull ItemStack stack) {
        return stack.get(DataComponents.FOOD) != null;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(@Nonnull ServerLevel level, @Nonnull AgeableMob otherParent) {
        return null;
    }
}
