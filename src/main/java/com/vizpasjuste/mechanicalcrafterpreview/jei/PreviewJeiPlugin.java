package com.vizpasjuste.mechanicalcrafterpreview.jei;

import org.jetbrains.annotations.Nullable;

import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;
import com.vizpasjuste.mechanicalcrafterpreview.client.RecipePin;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.advanced.IRecipeButtonControllerFactory;
import mezz.jei.api.registration.IAdvancedRegistration;
import net.minecraft.resources.ResourceLocation;

/** Adds the pin button next to the recipes that JEI shows for Mechanical Crafters. */
@JeiPlugin
public class PreviewJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return MechanicalCrafterPreview.id("jei");
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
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
