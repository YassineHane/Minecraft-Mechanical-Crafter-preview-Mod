package com.vizpasjuste.mechanicalcrafterpreview.emi;

import com.vizpasjuste.mechanicalcrafterpreview.client.RecipePin;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;

/**
 * Adds the pin button next to the recipes that EMI shows for Mechanical Crafters. Create has no EMI plugin: EMI takes
 * these recipes over from JEI, but not the buttons that mods add there. Only loaded when EMI is installed.
 */
@EmiEntrypoint
public class PreviewEmiPlugin implements EmiPlugin {
    /** EMI's own buttons start this far to the right of the recipe, and are stacked from the bottom up. */
    private static final int BUTTON_MARGIN = 5;

    @Override
    public void register(EmiRegistry registry) {
        registry.addRecipeDecorator((recipe, widgets) ->
                RecipePin.of(recipe.getCategory().getId(), EmiRecipes.gameRecipe(recipe))
                        .ifPresent(pin -> widgets.add(new EmiPinButton(pin, widgets.getWidth() + BUTTON_MARGIN, 0))));
    }
}
