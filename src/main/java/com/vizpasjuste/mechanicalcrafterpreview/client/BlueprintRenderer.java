package com.vizpasjuste.mechanicalcrafterpreview.client;

import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintItem;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintSize;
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
import net.minecraft.network.chat.Style;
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
    /** Where things are on textures/item/blueprint_board_*.png, in pixels. Keep in sync with art/GenerateTextures.java. */
    private record Layout(float titleCenterY, float gridLeft, float gridTop, float cell) {
        static Layout of(BlueprintSize size) {
            return switch (size) {
                case THREE -> new Layout(36, 45, 60, 55);
                case FIVE -> new Layout(36, 45, 60, 33);
                case SEVEN -> new Layout(35, 40, 58, 25);
                case NINE -> new Layout(32, 38, 53, 20);
            };
        }
    }

    // The same on every board
    private static final float TEXTURE = 256;
    private static final float RESULT_CENTER_X = 39;
    private static final float TITLE_CENTER_X = 142;
    private static final int TITLE_MAX_WIDTH = 166;
    private static final float TEXT_MAX_SCALE = 2;

    /** Front face of the board model. */
    private static final float FRONT = 8.5F / 16;
    /** Part of a cell that its item takes up. */
    private static final float ICON_SIZE = 29 / 33F;
    /** Part of the grid's width that text in it takes up. */
    private static final float NOTE_WIDTH = 0.9F;
    private static final float NOTE_LINE_HEIGHT = 11;
    private static final float RESULT_SIZE = 23;
    /** Icons are flattened like in an inventory, with just enough depth left to sort their own faces. */
    private static final float ICON_DEPTH = 1 / 256F;
    /** Keeps the drawing readable at night. */
    private static final int MIN_BLOCK_LIGHT = 9;

    @Nullable
    private Recipe<?> cachedRecipe;
    @Nullable
    private BlueprintSize cachedSize;
    private Optional<CrafterGrid> cachedGrid = Optional.empty();

    static ModelResourceLocation boardModel(BlueprintSize size) {
        return ModelResourceLocation.standalone(MechanicalCrafterPreview.id("item/blueprint_board_" + size.label()));
    }

    BlueprintRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        BlueprintSize size = BlueprintItem.sizeOf(stack).orElse(BlueprintSize.FIVE);
        Layout layout = Layout.of(size);
        int light = LightTexture.pack(
                Math.max(LightTexture.block(packedLight), MIN_BLOCK_LIGHT), LightTexture.sky(packedLight));

        BakedModel board = minecraft.getModelManager().getModel(boardModel(size));
        poseStack.pushPose();
        // Tilts only the lighting, so that the front is as bright as a board lying in the light.
        poseStack.last().normal().rotateX((float) Math.toRadians(-30));
        minecraft.getItemRenderer().renderModelLists(board, stack, light, packedOverlay, poseStack,
                ItemRenderer.getFoilBufferDirect(buffer, Sheets.cutoutBlockSheet(), true, stack.hasFoil()));
        poseStack.popPose();

        LocalPlayer player = minecraft.player;
        Recipe<?> recipe = player == null ? null : pinnedRecipe(player);
        // Empty when the recipe changed since it was pinned and fits on no blueprint any more
        Optional<BlueprintSize> needed = recipe == null ? Optional.empty() : BlueprintSize.smallestFor(recipe);
        if (needed.isEmpty()) {
            drawNote(minecraft.font, PinSupport.note(), size, layout, poseStack, buffer, light);
            return;
        }
        ItemStack result = recipe.getResultItem(player.registryAccess());
        drawTitle(minecraft.font, result, layout, poseStack, buffer, light);
        drawItem(minecraft.getItemRenderer(), player, result, RESULT_CENTER_X, layout.titleCenterY, RESULT_SIZE, poseStack,
                buffer, light, packedOverlay);
        gridOf(recipe, size, player).ifPresentOrElse(
                grid -> drawItems(minecraft.getItemRenderer(), player, grid, layout, poseStack, buffer, light, packedOverlay),
                () -> drawNote(minecraft.font,
                        Component.translatable("gui." + MechanicalCrafterPreview.MOD_ID + ".needs_size", needed.get().label()),
                        size, layout, poseStack, buffer, light));
    }

    /** Null when nothing is pinned, or when the pinned recipe no longer exists (changed mods or scripts). */
    @Nullable
    private static Recipe<?> pinnedRecipe(LocalPlayer player) {
        // Looked up every time because reloading scripts can replace the recipe behind an id.
        return MechanicalCrafterPreview.pinnedRecipe(player)
                .flatMap(player.level().getRecipeManager()::byKey)
                .<Recipe<?>>map(RecipeHolder::value)
                .orElse(null);
    }

    /** Empty when the blueprint is too small for the recipe. */
    private Optional<CrafterGrid> gridOf(Recipe<?> recipe, BlueprintSize size, LocalPlayer player) {
        if (recipe != cachedRecipe || size != cachedSize) {
            cachedRecipe = recipe;
            cachedSize = size;
            cachedGrid = CrafterGrid.of(recipe, size, player.registryAccess());
        }
        return cachedGrid;
    }

    private static void drawTitle(Font font, ItemStack result, Layout layout, PoseStack poseStack,
            MultiBufferSource buffer, int light) {
        Component name = result.getHoverName();
        Component title = withCount(name, result.getCount());
        // Long names shrink to fit. When they would become too small to read the name is cut off, never the count.
        int excess = font.width(title) - TITLE_MAX_WIDTH;
        if (excess > 0) {
            String dots = "...";
            FormattedText start = font.substrByWidth(name, font.width(name) - excess - font.width(dots));
            title = withCount(Component.literal(start.getString() + dots), result.getCount());
        }
        drawText(font, title, TITLE_CENTER_X, layout.titleCenterY, TITLE_MAX_WIDTH, poseStack, buffer, light);
    }

    /** In the middle of the empty grid. All lines are as large as the longest one allows. */
    private static void drawNote(Font font, Component note, BlueprintSize size, Layout layout, PoseStack poseStack,
            MultiBufferSource buffer, int light) {
        float gridWidth = size.cells * layout.cell;
        List<FormattedText> lines = font.getSplitter().splitLines(note, Integer.MAX_VALUE, Style.EMPTY);
        float widest = (float) lines.stream().mapToDouble(font::width).max().orElse(1);
        float scale = Math.min(gridWidth * NOTE_WIDTH / widest, TEXT_MAX_SCALE);
        for (int i = 0; i < lines.size(); i++) {
            float y = layout.gridTop + gridWidth / 2 + (i - (lines.size() - 1) / 2F) * NOTE_LINE_HEIGHT * scale;
            drawText(font, lines.get(i), layout.gridLeft + gridWidth / 2, y, font.width(lines.get(i)) * scale, poseStack,
                    buffer, light);
        }
    }

    /** One line, as large as fits. The position of its center and its width are in pixels of the board texture. */
    private static void drawText(Font font, FormattedText text, float x, float y, float maxWidth, PoseStack poseStack,
            MultiBufferSource buffer, int light) {
        FormattedCharSequence line = Language.getInstance().getVisualOrder(text);
        // Without the empty column after the last letter.
        float width = font.width(line) - 1;
        float scale = Math.min(maxWidth / width, TEXT_MAX_SCALE) / TEXTURE;

        poseStack.pushPose();
        poseStack.translate(x / TEXTURE, 1 - y / TEXTURE, FRONT + 0.002F);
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

    private static void drawItems(ItemRenderer itemRenderer, LocalPlayer player, CrafterGrid grid, Layout layout,
            PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        for (int i = 0; i < grid.slots().size(); i++) {
            ItemStack shown = IngredientDisplay.choose(grid.slots().get(i), player);
            if (!shown.isEmpty()) {
                float x = layout.gridLeft + (i % grid.size() + 0.5F) * layout.cell;
                float y = layout.gridTop + (i / grid.size() + 0.5F) * layout.cell;
                drawItem(itemRenderer, player, shown, x, y, layout.cell * ICON_SIZE, poseStack, buffer, light, overlay);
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
