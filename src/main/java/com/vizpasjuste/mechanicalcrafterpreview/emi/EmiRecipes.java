package com.vizpasjuste.mechanicalcrafterpreview.emi;

import org.jetbrains.annotations.Nullable;

import com.vizpasjuste.mechanicalcrafterpreview.client.RecipePin;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Only loaded when EMI is installed. */
public final class EmiRecipes {
    private EmiRecipes() {}

    /** Whether EMI knows Create's recipes for Mechanical Crafters, wherever it got them. Also true while it is still loading. */
    public static boolean hasCrafterRecipes() {
        var categories = EmiApi.getRecipeManager().getCategories();
        return categories.isEmpty() || categories.stream().anyMatch(category -> RecipePin.isCrafterCategory(category.getId()));
    }

    /**
     * The game's recipe behind what EMI shows, or null if there is none.
     * EMI only finds it when both have the same id. Mods that bring recipes into EMI often give them an id of their own
     * instead, with the real one at the end: TooManyRecipeViewers turns {@code create:a/b} into
     * {@code toomanyrecipeviewers:/create/a/b}, and others put the name of the tab before it.
     */
    @Nullable
    public static RecipeHolder<?> gameRecipe(EmiRecipe shown) {
        RecipeHolder<?> backing = shown.getBackingRecipe();
        ResourceLocation id = shown.getId();
        var level = Minecraft.getInstance().level;
        if (backing != null || id == null || level == null || !id.getPath().startsWith("/")) {
            return backing;
        }
        String rest = id.getPath().substring(1);
        for (int slash = rest.indexOf('/'); slash >= 0; slash = rest.indexOf('/')) {
            ResourceLocation real = ResourceLocation.tryBuild(rest.substring(0, slash), rest.substring(slash + 1));
            var found = real == null ? null : level.getRecipeManager().byKey(real).orElse(null);
            if (found != null) {
                return found;
            }
            rest = rest.substring(slash + 1);
        }
        return null;
    }
}
