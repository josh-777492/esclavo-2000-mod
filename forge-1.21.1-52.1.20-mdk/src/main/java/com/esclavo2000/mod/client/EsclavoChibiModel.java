package com.esclavo2000.mod.client;

import com.esclavo2000.mod.EsclavoMod;
import com.esclavo2000.mod.entity.EsclavoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nonnull;
import java.util.Objects;

@SuppressWarnings("null")
public class EsclavoChibiModel<T extends EsclavoEntity> extends HierarchicalModel<T> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            Objects.requireNonNull(ResourceLocation.fromNamespaceAndPath(EsclavoMod.MOD_ID, "esclavo_chibi")), "main");

    private final ModelPart root;
    private final ModelPart bodyRoot;
    private final ModelPart head;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;
    private final ModelPart tail;

    public EsclavoChibiModel(ModelPart root) {
        this.root = root;
        this.bodyRoot = root.getChild("body_root");
        this.head = this.bodyRoot.getChild("head");
        this.leftArm = this.bodyRoot.getChild("left_arm");
        this.rightArm = this.bodyRoot.getChild("right_arm");
        this.leftLeg = this.bodyRoot.getChild("left_leg");
        this.rightLeg = this.bodyRoot.getChild("right_leg");
        this.tail = this.bodyRoot.getChild("tail");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition root = meshdefinition.getRoot();

        PartDefinition bodyRoot = root.addOrReplaceChild("body_root",
                CubeListBuilder.create(),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        PartDefinition head = bodyRoot.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5F, -8.5F, -4.5F, 9.0F, 8.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 17).addBox(-5.0F, -9.2F, -5.0F, 10.0F, 4.0F, 10.0F, new CubeDeformation(0.2F))
                        .texOffs(36, 0).addBox(-1.5F, -8.2F, -5.5F, 3.0F, 2.5F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, -9.0F, 0.0F));

        head.addOrReplaceChild("left_ear",
                CubeListBuilder.create()
                        .texOffs(28, 17).addBox(-1.5F, -4.0F, -1.0F, 3.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(3.5F, -8.5F, 0.0F, 0.0F, 0.0F, 0.25F));

        head.addOrReplaceChild("right_ear",
                CubeListBuilder.create()
                        .texOffs(28, 17).addBox(-1.5F, -4.0F, -1.0F, 3.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-3.5F, -8.5F, 0.0F, 0.0F, 0.0F, -0.25F));

        bodyRoot.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 31).addBox(-3.5F, 0.0F, -2.0F, 7.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, -9.0F, 0.0F));

        bodyRoot.addOrReplaceChild("left_arm",
                CubeListBuilder.create()
                        .texOffs(22, 31).addBox(0.0F, -1.0F, -1.5F, 2.5F, 5.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(3.5F, -8.0F, 0.0F));

        bodyRoot.addOrReplaceChild("right_arm",
                CubeListBuilder.create()
                        .texOffs(22, 31).addBox(-2.5F, -1.0F, -1.5F, 2.5F, 5.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-3.5F, -8.0F, 0.0F));

        bodyRoot.addOrReplaceChild("left_leg",
                CubeListBuilder.create()
                        .texOffs(34, 31).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(1.8F, -4.0F, 0.0F));

        bodyRoot.addOrReplaceChild("right_leg",
                CubeListBuilder.create()
                        .texOffs(34, 31).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-1.8F, -4.0F, 0.0F));

        bodyRoot.addOrReplaceChild("tail",
                CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-2.0F, -2.0F, 0.0F, 4.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -5.5F, 2.0F, -0.35F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override
    public void setupAnim(@Nonnull T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);

        this.head.yRot = netHeadYaw * ((float) Math.PI / 180F);
        this.head.xRot = headPitch * ((float) Math.PI / 180F);

        this.rightLeg.xRot = Mth.cos(limbSwing * 0.6662F) * 1.1F * limbSwingAmount;
        this.leftLeg.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.1F * limbSwingAmount;

        this.rightArm.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 0.9F * limbSwingAmount;
        this.leftArm.xRot = Mth.cos(limbSwing * 0.6662F) * 0.9F * limbSwingAmount;

        this.tail.yRot = Mth.cos(ageInTicks * 0.25F) * 0.25F;
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void renderToBuffer(@Nonnull PoseStack poseStack, @Nonnull VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.root().render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}