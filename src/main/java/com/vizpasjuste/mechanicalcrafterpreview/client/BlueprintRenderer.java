package com.vizpasjuste.mechanicalcrafterpreview.client;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Draws the blueprint in first person and on walls: the board model, then the pinned recipe's result, name and items on top.
 * Every other view (inventory, dropped, other players) uses the plain item model.
 */
class BlueprintRenderer extends BlockEntityWithoutLevelRenderer {
    static final ModelResourceLocation BOARD_MODEL =
            ModelResourceLocation.standalone(MechanicalCrafterPreview.id("item/blueprint_board"));

    // Layout of textures/item/blueprint_board.png, in pixels. Keep in sync with art/GenerateTextures.java.
    private static final float TEXTURE = 256;
    private static final float GRID_LEFT = 45;
    private static final float GRID_TOP = 60;
    private static final float CELL = 33;
    private static final float RESULT_CENTER_X = 39;
    private static final float TITLE_CENTER_X = 142;
    private static final float TITLE_CENTER_Y = 36;
    private static final int TITLE_MAX_WIDTH = 166;
    private static final float TITLE_MAX_SCALE = 2;

    /** Front face of the board model. */
    private static final float FRONT = 8.5F / 16;
    private static final float ICON_SIZE = 29;
    private static final float RESULT_SIZE = 23;
    /** Icons are flattened like in an inventory, with just enough depth left to sort their own faces. */
    private static final float ICON_DEPTH = 1 / 256F;
    /** Keeps the drawing readable at night. */
    private static final int MIN_BLOCK_LIGHT = 9;

    @Nullable
    private Recipe<?> cachedRecipe;
    @Nullable
    private CrafterGrid cachedGrid;

    BlueprintRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        int light = LightTexture.pack(
                Math.max(LightTexture.block(packedLight), MIN_BLOCK_LIGHT), LightTexture.sky(packedLight));

        BakedModel board = minecraft.getModelManager().getModel(BOARD_MODEL);
        poseStack.pushPose();
        // Tilts only the lighting, so that the front is as bright as a board lying in the light.
        poseStack.last().normal().rotateX((float) Math.toRadians(-30));
        minecraft.getItemRenderer().renderModelLists(board, stack, light, packedOverlay, poseStack,
                ItemRenderer.getFoilBufferDirect(buffer, Sheets.cutoutBlockSheet(), true, stack.hasFoil()));
        poseStack.popPose();

        LocalPlayer player = minecraft.player;
        CrafterGrid grid = player == null ? null : pinnedGrid(player);
        if (grid != null) {
            drawTitle(minecraft.font, grid.result(), poseStack, buffer, light);
            drawItems(minecraft.getItemRenderer(), player, grid, poseStack, buffer, light, packedOverlay);
        }
    }

    /** Null when nothing is pinned, or when the pinned recipe no longer exists (changed mods or scripts). */
    @Nullable
    private CrafterGrid pinnedGrid(LocalPlayer player) {
        // Looked up every time because reloading scripts can replace the recipe behind an id.
        Recipe<?> recipe = MechanicalCrafterPreview.pinnedRecipe(player)
                .flatMap(player.level().getRecipeManager()::byKey)
                .<Recipe<?>>map(RecipeHolder::value)
                .orElse(null);
        if (recipe != cachedRecipe) {
            cachedRecipe = recipe;
            cachedGrid = recipe == null ? null : CrafterGrid.of(recipe, player.registryAccess()).orElse(null);
        }
        return cachedGrid;
    }

    private static void drawTitle(Font font, ItemStack result, PoseStack poseStack, MultiBufferSource buffer, int light) {
        Component name = result.getHoverName();
        Component title = withCount(name, result.getCount());
        // Long names shrink to fit. When they would become too small to read the name is cut off, never the count.
        int excess = font.width(title) - TITLE_MAX_WIDTH;
        if (excess > 0) {
            String dots = "...";
            FormattedText start = font.substrByWidth(name, font.width(name) - excess - font.width(dots));
            title = withCount(Component.literal(start.getString() + dots), result.getCount());
        }
        FormattedCharSequence line = Language.getInstance().getVisualOrder(title);
        // Without the empty column after the last letter.
        float width = font.width(line) - 1;
        float scale = Math.min(TITLE_MAX_WIDTH / width, TITLE_MAX_SCALE) / TEXTURE;

        poseStack.pushPose();
        poseStack.translate(TITLE_CENTER_X / TEXTURE, 1 - TITLE_CENTER_Y / TEXTURE, FRONT + 0.002F);
        poseStack.scale(scale, -scale, scale);
        // Letters are 7 pixels tall without their tails.
        font.drawInBatch(line, -width / 2, -3.5F, 0xFFFFFFFF, false, poseStack.last().pose(), buffer,
                Font.DisplayMode.NORMAL, 0, light);
        poseStack.popPose();
    }

    private static Component withCount(Component name, int count) {
        return count > 1
                ? Component.translatable("gui." + MechanicalCrafterPreview.MOD_ID + ".title_with_count", name, count)
                : name;
    }

    private static void drawItems(ItemRenderer itemRenderer, LocalPlayer player, CrafterGrid grid, PoseStack poseStack,
            MultiBufferSource buffer, int light, int overlay) {
        drawItem(itemRenderer, player, grid.result(), RESULT_CENTER_X, TITLE_CENTER_Y, RESULT_SIZE, poseStack, buffer,
                light, overlay);
        for (int i = 0; i < grid.slots().size(); i++) {
            ItemStack shown = IngredientDisplay.choose(grid.slots().get(i), player);
            if (!shown.isEmpty()) {
                float x = GRID_LEFT + (i % CrafterGrid.SIZE + 0.5F) * CELL;
                float y = GRID_TOP + (i / CrafterGrid.SIZE + 0.5F) * CELL;
                drawItem(itemRenderer, player, shown, x, y, ICON_SIZE, poseStack, buffer, light, overlay);
            }
        }
    }

    /** Position of the item's center and its size are in pixels of the board texture. */
    private static void drawItem(ItemRenderer itemRenderer, LocalPlayer player, ItemStack stack, float x, float y,
            float size, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        BakedModel model = itemRenderer.getModel(stack, player.level(), player, 0);

        // Light the icon from above like in an inventory, whichever way the board is facing.
        Matrix3f normal = new Matrix3f();
        if (!model.usesBlockLight()) {
            normal.rotate(Axis.XP.rotationDegrees(-60));
        }
        float scale = size / TEXTURE;
        poseStack.pushPose();
        poseStack.translate(x / TEXTURE, 1 - y / TEXTURE, FRONT + 0.004F);
        poseStack.scale(scale, scale, scale * ICON_DEPTH);
        poseStack.last().normal().set(normal);
        itemRenderer.render(stack, ItemDisplayContext.GUI, false, poseStack, buffer, light, overlay, model);
        poseStack.popPose();
    }
}
