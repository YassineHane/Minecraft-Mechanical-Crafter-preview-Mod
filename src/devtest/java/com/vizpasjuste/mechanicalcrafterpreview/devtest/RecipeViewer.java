package com.vizpasjuste.mechanicalcrafterpreview.devtest;

import net.minecraft.resources.ResourceLocation;

/** What the automatic test needs from a recipe viewer. All of it is called on the client thread. */
interface RecipeViewer {
    /** The one in this test game: EMI when it is installed, because it then replaces JEI's screens. */
    static RecipeViewer installed() {
        var mods = net.minecraftforge.fml.ModList.get();
        return mods.isLoaded("emi") ? new EmiViewer() : mods.isLoaded("jei") ? new JeiViewer() : new NoViewer();
    }

    /** What the mod should call it. */
    String name();

    /** Whether it has loaded the world's recipes. */
    boolean isReady();

    /** Opens its screen with only this recipe. */
    void show(ResourceLocation category, ResourceLocation recipe);

    /** The centre of our button next to the recipe on screen: x and y in GUI pixels. */
    int[] pinButton();
}
