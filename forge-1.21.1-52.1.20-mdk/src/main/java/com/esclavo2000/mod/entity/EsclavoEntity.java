package com.esclavo2000.mod.entity;

import com.esclavo2000.mod.client.gui.EsclavoMainMenuScreen;
import com.esclavo2000.mod.network.EsclavoPythonBridge;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import javax.annotation.Nonnull;

@SuppressWarnings("null")
public class EsclavoEntity extends TamableAnimal {

    private static final EntityDataAccessor<String> DATA_BOT_NAME =
            SynchedEntityData.defineId(EsclavoEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_HUNGER =
            SynchedEntityData.defineId(EsclavoEntity.class, EntityDataSerializers.FLOAT);

    public static volatile String CLIENT_HUD_NAME = "Esclavo 2000";
    public static volatile float CLIENT_HUD_HEALTH = 20.0F;
    public static volatile float CLIENT_HUD_HUNGER = 20.0F;

    private final SimpleContainer smartCraftInventory = new SimpleContainer(27);
    private final SimpleContainer protectionInventory = new SimpleContainer(9);
    private float lastReportedHealth = -1.0F;

    public EsclavoEntity(EntityType<? extends TamableAnimal> entityType, Level level) {
        super(entityType, level);
        this.setTame(false, false);
        this.setCustomName(Component.literal("Esclavo 2000"));
        this.setCustomNameVisible(true);
    }

    @Override
    protected void defineSynchedData(@Nonnull SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BOT_NAME, "Esclavo 2000");
        builder.define(DATA_HUNGER, 20.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.15D, 3.0F, 2.0F));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide) {
            ItemStack headItem = this.getItemBySlot(EquipmentSlot.HEAD);
            if (!headItem.isEmpty() && headItem.getItem() instanceof ArmorItem) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 3, true, false));
                this.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 40, 1, true, false));
            }

            float currentHp = this.getHealth();
            CLIENT_HUD_NAME = this.getCustomBotName();
            CLIENT_HUD_HEALTH = currentHp;
            CLIENT_HUD_HUNGER = this.getBotHunger();

            if (Math.abs(currentHp - this.lastReportedHealth) >= 0.05F) {
                this.lastReportedHealth = currentHp;
                MinecraftServer server = this.getServer();
                String worldId = server != null
                        ? server.getWorldData().getLevelName()
                        : "default_world";
                JsonObject hpData = new JsonObject();
                hpData.addProperty("health", currentHp);
                hpData.addProperty("hunger", this.getBotHunger());
                hpData.addProperty("bot_name", this.getCustomBotName());
                EsclavoPythonBridge.sendEvent("HEALTH_SYNC", worldId, hpData);
            }
        }
    }

    @Override
    public boolean hurt(@Nonnull DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player && !player.isShiftKeyDown()) {
            ItemStack weapon = player.getMainHandItem();
            boolean holdingWeapon = weapon.is(ItemTags.SWORDS)
                    || weapon.is(ItemTags.AXES);
            if (!holdingWeapon) {
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    public InteractionResult mobInteract(@Nonnull Player player, @Nonnull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);
        FoodProperties food = held.get(DataComponents.FOOD);

        if (food != null) {
            if (!this.level().isClientSide) {
                float newHunger = Math.min(20.0F, this.getBotHunger() + food.nutrition());
                this.setBotHunger(newHunger);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.playSound(SoundEvents.GENERIC_EAT, 1.0F, 1.0F);
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 0.8D, this.getZ(), 6, 0.3D, 0.3D, 0.3D, 0.05D);
                }
                JsonObject data = new JsonObject();
                data.addProperty("food_value", food.nutrition());
                EsclavoPythonBridge.sendEvent("FEED_ATTEMPT", null, data);
                player.displayClientMessage(Component.literal(this.getCustomBotName() + ": ¡Ñam! Hambre: " + (int) newHunger + "/20"), true);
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

    public static void syncClientHudState(String botName, float health, float hunger) {
        CLIENT_HUD_NAME = botName;
        CLIENT_HUD_HEALTH = health;
        CLIENT_HUD_HUNGER = hunger;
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

    public void requestFeedFromMenu(int nutrition) {
        float newHunger = Math.min(20.0F, this.getBotHunger() + nutrition);
        this.setBotHunger(newHunger);
        this.playSound(SoundEvents.GENERIC_EAT, 1.0F, 1.0F);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.HEART,
                    this.getX(),
                    this.getY() + 0.8D,
                    this.getZ(),
                    6,
                    0.3D,
                    0.3D,
                    0.3D,
                    0.05D
            );
        }
        JsonObject data = new JsonObject();
        data.addProperty("food_value", nutrition);
        EsclavoPythonBridge.sendEvent("FEED_ATTEMPT", null, data);
    }

    public void requestRename(String newName) {
        this.setCustomBotName(newName);
        JsonObject data = new JsonObject();
        data.addProperty("name", newName);
        EsclavoPythonBridge.sendEvent("RENAME_BOT", null, data);
    }

    public void requestToggleShoulder() {
        Player owner = this.getOwner() instanceof Player p ? p : this.level().getNearestPlayer(this, 8.0D);
        if (owner == null) {
            return;
        }

        boolean nowOnShoulder;
        if (this.isPassenger() && this.getVehicle() == owner) {
            this.stopRiding();
            nowOnShoulder = false;
        } else {
            this.startRiding(owner, true);
            nowOnShoulder = true;
        }

        JsonObject data = new JsonObject();
        data.addProperty("on_shoulder", nowOnShoulder);
        EsclavoPythonBridge.sendEvent("SHOULDER_TOGGLE", null, data);
    }

    public void requestOpenArmorMenu() {
        Player owner = this.getOwner() instanceof Player p ? p : this.level().getNearestPlayer(this, 8.0D);
        if (owner != null && !this.level().isClientSide) {
            owner.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x1, id, inv, this.protectionInventory, 1),
                    Component.literal("Protección (Coloca un Casco)")
            ));
        }
    }

    public void requestOpenSmartCraftMenu() {
        Player owner = this.getOwner() instanceof Player p ? p : this.level().getNearestPlayer(this, 8.0D);
        if (owner != null && !this.level().isClientSide) {
            owner.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> ChestMenu.threeRows(id, inv, this.smartCraftInventory),
                    Component.literal("Crafteo Inteligente (BFS)")
            ));
        }
    }

    @Override
    public void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("BotName", this.getCustomBotName());
        tag.putFloat("BotHunger", this.getBotHunger());
    }

    @Override
    public void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BotName")) {
            this.setCustomBotName(tag.getString("BotName"));
        }
        if (tag.contains("BotHunger")) {
            this.setBotHunger(tag.getFloat("BotHunger"));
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