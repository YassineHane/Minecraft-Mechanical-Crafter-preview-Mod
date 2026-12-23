package com.vizpasjuste.mechanicalcrafterpreview.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public class BlueprintExtensions implements IClientItemExtensions {
    private BlueprintRenderer renderer;

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        // Created on first use: Minecraft's renderers don't exist yet when this is registered.
        if (renderer == null) {
            renderer = new BlueprintRenderer();
        }
        return renderer;
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm, ItemStack stack,
            float partialTick, float equipProcess, float swingProcess) {
        BlueprintHandPose.apply(poseStack, player, arm, stack, partialTick, equipProcess, swingProcess);
        return true;
    }
}
