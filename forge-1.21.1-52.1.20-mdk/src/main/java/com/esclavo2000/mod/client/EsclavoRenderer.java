package com.esclavo2000.mod.client;

import com.esclavo2000.mod.EsclavoMod;
import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.entity.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nonnull;
import java.util.Objects;

@Mod.EventBusSubscriber(modid = EsclavoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class EsclavoRenderer extends MobRenderer<EsclavoEntity, EsclavoChibiModel<EsclavoEntity>> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(EsclavoMod.MOD_ID, "textures/entity/esclavo.png");

    public EsclavoRenderer(EntityRendererProvider.Context context) {
        super(
                context,
                new EsclavoChibiModel<>(context.bakeLayer(Objects.requireNonNull(EsclavoChibiModel.LAYER_LOCATION))),
                0.35F
        );
    }

    @Override
    protected void scale(@Nonnull EsclavoEntity entity, @Nonnull PoseStack poseStack, float partialTickTime) {
        super.scale(entity, poseStack, partialTickTime);
        float s = 0.68F; // Escala mini (68% del tamaño normal)
        poseStack.scale(s, s, s);
    }

    @Override
    public ResourceLocation getTextureLocation(@Nonnull EsclavoEntity entity) {
        return Objects.requireNonNull(TEXTURE);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Objects.requireNonNull(ModEntities.ESCLAVO.get()), EsclavoRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(
                Objects.requireNonNull(EsclavoChibiModel.LAYER_LOCATION),
                EsclavoChibiModel::createBodyLayer
        );
    }
}