package com.vizpasjuste.mechanicalcrafterpreview.devtest;

import java.util.List;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.Widget;
import dev.emi.emi.runtime.EmiReloadManager;
import dev.emi.emi.screen.RecipeScreen;
import dev.emi.emi.screen.WidgetGroup;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

class EmiViewer implements RecipeViewer {
    @Override
    public String name() {
        return "EMI";
    }

    @Override
    public boolean isReady() {
        return EmiReloadManager.isLoaded();
    }

    @Override
    public void show(ResourceLocation category, ResourceLocation recipe) {
        EmiRecipe found = EmiApi.getRecipeManager().getRecipes().stream()
                .filter(r -> isCategory(r.getCategory().getId(), category))
                .filter(r -> isRecipe(r, recipe))
                .findFirst().orElseThrow(() -> new IllegalStateException("EMI does not list " + recipe + " in " + category));
        EmiApi.displayRecipe(found);
    }

    /** The add-on Create EMI has its own tabs. */
    private static boolean isCategory(ResourceLocation shown, ResourceLocation category) {
        return shown.equals(category) || shown.getNamespace().equals("createemi") && shown.getPath().equals(category.getPath());
    }

    /** By the id that EMI has, or one that a mod made of it, such as toomanyrecipeviewers:/create/something. */
    private static boolean isRecipe(EmiRecipe shown, ResourceLocation recipe) {
        return shown.getBackingRecipe() != null ? shown.getBackingRecipe().id().equals(recipe)
                : shown.getId() != null && shown.getId().getPath().startsWith("/")
                        && shown.getId().getPath().endsWith("/" + recipe.getNamespace() + "/" + recipe.getPath());
    }

    @Override
    public int[] pinButton() {
        for (WidgetGroup group : groups()) {
            for (Widget widget : group.widgets) {
                if (widget.getClass().getSimpleName().equals("EmiPinButton")) {
                    Bounds bounds = widget.getBounds();
                    return new int[] {group.x() + bounds.x() + bounds.width() / 2, group.y() + bounds.y() + bounds.height() / 2};
                }
            }
        }
        throw new IllegalStateException("No pin button in EMI");
    }

    @SuppressWarnings("unchecked")
    private static List<WidgetGroup> groups() {
        try {
            var page = RecipeScreen.class.getDeclaredField("currentPage");
            page.setAccessible(true);
            return (List<WidgetGroup>) page.get(Minecraft.getInstance().screen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
