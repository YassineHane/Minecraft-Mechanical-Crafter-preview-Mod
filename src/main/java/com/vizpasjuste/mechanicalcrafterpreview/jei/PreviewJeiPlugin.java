package com.vizpasjuste.mechanicalcrafterpreview.jei;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.advanced.IRecipeButtonControllerFactory;
import mezz.jei.api.registration.IAdvancedRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Adds the pin button next to the recipes that JEI shows for Mechanical Crafters. */
@JeiPlugin
public class PreviewJeiPlugin implements IModPlugin {
    private static final int ICON_SIZE = 9;
    private static final Set<ResourceLocation> CRAFTER_CATEGORIES = Set.of(
            ResourceLocation.fromNamespaceAndPath("create", "mechanical_crafting"),
            // Regular shaped recipes made in crafters, including any that are too big for a crafting table
            ResourceLocation.fromNamespaceAndPath("create", "automatic_shaped"));

    @Override
    public ResourceLocation getPluginUid() {
        return MechanicalCrafterPreview.id("jei");
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        IDrawable icon = registration.getJeiHelpers().getGuiHelper()
                .drawableBuilder(MechanicalCrafterPreview.id("textures/gui/pin.png"), 0, 0, ICON_SIZE, ICON_SIZE)
                .setTextureSize(ICON_SIZE, ICON_SIZE)
                .build();
        registration.addRecipeButtonFactory(new IRecipeButtonControllerFactory() {
            @Override
            @Nullable
            public <T> IIconButtonController createButtonController(IRecipeLayoutDrawable<T> layout) {
                if (CRAFTER_CATEGORIES.contains(layout.getRecipeCategory().getRecipeType().getUid())
                        && layout.getRecipe() instanceof RecipeHolder<?> holder
                        && CrafterGrid.hasLayout(holder.value())) {
                    return new PinButton(holder, icon);
                }
                return null;
            }
        });
    }
}
