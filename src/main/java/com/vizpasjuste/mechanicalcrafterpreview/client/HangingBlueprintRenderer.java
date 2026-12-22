package com.vizpasjuste.mechanicalcrafterpreview.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.vizpasjuste.mechanicalcrafterpreview.HangingBlueprint;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

/** Draws a blueprint on a wall exactly like the one in your hand, so with your own pinned recipe. */
class HangingBlueprintRenderer extends EntityRenderer<HangingBlueprint> {
    private final BlueprintRenderer board = new BlueprintRenderer();

    HangingBlueprintRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(HangingBlueprint entity, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getDirection().toYRot()));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        board.renderByItem(entity.getItem(), ItemDisplayContext.FIXED, poseStack, buffer, packedLight,
                OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(HangingBlueprint entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
