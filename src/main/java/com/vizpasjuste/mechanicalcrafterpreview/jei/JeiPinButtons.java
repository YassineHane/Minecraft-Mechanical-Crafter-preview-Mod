package com.vizpasjuste.mechanicalcrafterpreview.jei;

import org.jetbrains.annotations.Nullable;

import com.vizpasjuste.mechanicalcrafterpreview.client.RecipePin;

import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.advanced.IRecipeButtonControllerFactory;
import mezz.jei.api.registration.IAdvancedRegistration;

/** Apart from the plugin, because older versions of JEI don't have these classes. */
final class JeiPinButtons {
    private JeiPinButtons() {}

    static void register(IAdvancedRegistration registration) {
        IDrawable icon = registration.getJeiHelpers().getGuiHelper()
                .drawableBuilder(RecipePin.ICON, 0, 0, RecipePin.ICON_SIZE, RecipePin.ICON_SIZE)
                .setTextureSize(RecipePin.ICON_SIZE, RecipePin.ICON_SIZE)
                .build();
        registration.addRecipeButtonFactory(new IRecipeButtonControllerFactory() {
            @Override
            @Nullable
            public <T> IIconButtonController createButtonController(IRecipeLayoutDrawable<T> layout) {
                return RecipePin.of(layout.getRecipeCategory().getRecipeType().getUid(), layout.getRecipe())
                        .map(pin -> new JeiPinButton(pin, icon)).orElse(null);
            }
        });
    }
}
