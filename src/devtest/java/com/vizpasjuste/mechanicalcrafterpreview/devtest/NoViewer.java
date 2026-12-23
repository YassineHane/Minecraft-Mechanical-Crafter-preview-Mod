package com.vizpasjuste.mechanicalcrafterpreview.devtest;

import net.minecraft.resources.ResourceLocation;

class NoViewer implements RecipeViewer {
    @Override
    public String name() {
        return "none";
    }

    @Override
    public boolean isReady() {
        return true;
    }

    @Override
    public void show(ResourceLocation category, ResourceLocation recipe) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int[] pinButton() {
        throw new UnsupportedOperationException();
    }
}
