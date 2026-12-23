package com.vizpasjuste.mechanicalcrafterpreview.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintItem;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintSize;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * Where the board is in first person: low and turned a little at rest, moved up with the whole board
 * on screen while right-click is held.
 */
final class BlueprintHandPose {
    private static final float RAISE_TICKS = 4;
    /** Half the height of what the hand camera (70 degree field of view) sees, one block away. */
    private static final float VIEW_HALF_HEIGHT = (float) Math.tan(Math.toRadians(35));
    /** On ultrawide screens the board stays where it would be on a 16:9 screen. */
    private static final float MAX_ASPECT = 16 / 9F;

    private static final float BOARD_SIZE = 0.88F;
    /** The 9x9 board is larger, or its items would be too small to tell apart. */
    private static final float LARGE_BOARD_SIZE = 1.1F;
    private static final float REST_DISTANCE = 1.5F;
    private static final float RAISED_DISTANCE = 1.0F;

    /** Raise progress per hand, from 0 to 1, for the current and the previous tick. */
    private static final float[] progress = new float[2];
    private static final float[] previous = new float[2];

    private BlueprintHandPose() {}

    static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) {
            return;
        }
        LocalPlayer player = minecraft.player;
        for (InteractionHand hand : InteractionHand.values()) {
            int i = hand.ordinal();
            boolean raised = player != null && player.isUsingItem() && player.getUsedItemHand() == hand
                    && player.getUseItem().getItem() instanceof BlueprintItem;
            previous[i] = progress[i];
            progress[i] = Mth.clamp(progress[i] + (raised ? 1 : -1) / RAISE_TICKS, 0, 1);
        }
    }

    static void apply(PoseStack poseStack, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick,
            float equip, float swing) {
        boolean large = BlueprintItem.sizeOf(stack).filter(size -> size == BlueprintSize.NINE).isPresent();
        float boardSize = large ? LARGE_BOARD_SIZE : BOARD_SIZE;
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        float linear = Mth.lerp(partialTick, previous[hand.ordinal()], progress[hand.ordinal()]);
        float raise = linear * linear * (3 - 2 * linear);
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;

        Window window = Minecraft.getInstance().getWindow();
        float aspect = Math.min((float) window.getWidth() / window.getHeight(), MAX_ASPECT);
        float restX = aspect * VIEW_HALF_HEIGHT * REST_DISTANCE - 0.42F;
        float raisedX = aspect * VIEW_HALF_HEIGHT * RAISED_DISTANCE - boardSize / 2 - 0.08F;

        float x = Mth.lerp(raise, restX, raisedX);
        float y = Mth.lerp(raise, -0.52F, 0.02F);
        float z = -Mth.lerp(raise, REST_DISTANCE, RAISED_DISTANCE);
        float turn = Mth.lerp(raise, 20, 7);
        float lean = Mth.lerp(raise, -4, 0);

        // Slides in from below when equipped, and dips a little when the arm swings.
        float dip = -0.6F * equip - 0.15F * Mth.sin(swing * Mth.PI);
        poseStack.translate(side * x, y + dip, z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-side * turn));
        poseStack.mulPose(Axis.XP.rotationDegrees(lean));
        poseStack.scale(boardSize, boardSize, boardSize);
    }
}
