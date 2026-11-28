package com.esclavo2000.mod.entity;

import com.esclavo2000.mod.EsclavoMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = EsclavoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, EsclavoMod.MOD_ID);

    public static final RegistryObject<EntityType<EsclavoEntity>> ESCLAVO =
            ENTITY_TYPES.register("esclavo", () -> EntityType.Builder.of(EsclavoEntity::new, MobCategory.CREATURE)
                    .sized(0.5F, 1.0F)
                    .build("esclavo"));

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }

    @SubscribeEvent
    public static void onAttributeCreate(EntityAttributeCreationEvent event) {
        event.put(ESCLAVO.get(), EsclavoEntity.createAttributes().build());
    }
}