package com.vizpasjuste.mechanicalcrafterpreview.jei;

import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;
import com.vizpasjuste.mechanicalcrafterpreview.client.PinSupport;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IAdvancedRegistration;
import net.minecraft.resources.ResourceLocation;

/**
 * Adds the pin button next to the recipes that JEI shows for Mechanical Crafters. Only loaded when JEI is installed, or
 * TooManyRecipeViewers, which takes its place.
 */
@JeiPlugin
public class PreviewJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return MechanicalCrafterPreview.id("jei");
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        if (PinSupport.isJeiNewEnough()) {
            JeiPinButtons.register(registration);
        }
    }
}
