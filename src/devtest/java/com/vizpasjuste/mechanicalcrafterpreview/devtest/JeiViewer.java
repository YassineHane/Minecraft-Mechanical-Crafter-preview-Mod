package com.vizpasjuste.mechanicalcrafterpreview.devtest;

import java.util.List;

import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;

class JeiViewer implements RecipeViewer {
    @Override
    public String name() {
        return "JEI";
    }

    @Override
    public boolean isReady() {
        return DevJeiPlugin.runtime != null;
    }

    @Override
    public void show(ResourceLocation category, ResourceLocation recipe) {
        show(DevJeiPlugin.runtime.getRecipeManager().getRecipeType(category).orElseThrow(), recipe);
    }

    private <T> void show(RecipeType<T> type, ResourceLocation recipe) {
        var recipes = DevJeiPlugin.runtime.getRecipeManager();
        IRecipeCategory<T> category = recipes.getRecipeCategory(type);
        List<T> found = recipes.createRecipeLookup(type).get()
                .filter(r -> r instanceof Recipe<?> listed && listed.getId().equals(recipe)).toList();
        if (found.isEmpty()) {
            throw new IllegalStateException("JEI does not list " + recipe + " in " + type.getUid());
        }
        DevJeiPlugin.runtime.getRecipesGui().showRecipes(category, found, List.of());
    }

    /** The one right above the bookmark button. */
    @Override
    public int[] pinButton() {
        IRecipeLayoutDrawable<?> layout = visibleLayout();
        Rect2i area = layout.getSideButtonArea(1);
        Rect2i panel = layout.getRect();
        return new int[] {
                panel.getX() + area.getX() + area.getWidth() / 2,
                panel.getY() + area.getY() + area.getHeight() / 2};
    }

    /** JEI's API for this version can't tell what is on screen, so this looks inside. */
    private static IRecipeLayoutDrawable<?> visibleLayout() {
        try {
            var gui = DevJeiPlugin.runtime.getRecipesGui();
            Object layouts = gui.getClass().getMethod("getRecipeLayouts").invoke(gui);
            var field = layouts.getClass().getDeclaredField("recipeLayoutsWithButtons");
            field.setAccessible(true);
            Object first = ((List<?>) field.get(layouts)).get(0);
            var getter = first.getClass().getMethod("getRecipeLayout");
            getter.setAccessible(true);
            return (IRecipeLayoutDrawable<?>) getter.invoke(first);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
