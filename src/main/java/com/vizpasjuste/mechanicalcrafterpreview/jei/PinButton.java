package com.vizpasjuste.mechanicalcrafterpreview.jei;

import java.util.Optional;

import com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;
import com.vizpasjuste.mechanicalcrafterpreview.PinRecipePayload;

import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.buttons.IButtonState;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

class PinButton implements IIconButtonController {
    private final RecipeHolder<?> recipe;
    private final IDrawable icon;
    private final boolean fits;

    PinButton(RecipeHolder<?> recipe, IDrawable icon) {
        this.recipe = recipe;
        this.icon = icon;
        this.fits = CrafterGrid.fits(recipe.value());
    }

    private boolean isPinned() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null
                && MechanicalCrafterPreview.pinnedRecipe(player).filter(recipe.id()::equals).isPresent();
    }

    @Override
    public boolean onPress(IJeiUserInput input) {
        if (!fits) {
            return false;
        }
        // JEI first asks whether the click would be handled, then sends the real one.
        if (!input.isSimulate()) {
            PacketDistributor.sendToServer(
                    new PinRecipePayload(isPinned() ? Optional.empty() : Optional.of(recipe.id())));
        }
        return true;
    }

    @Override
    public void initState(IButtonState state) {
        state.setIcon(icon);
        state.setActive(fits);
        updateState(state);
    }

    @Override
    public void updateState(IButtonState state) {
        state.setForcePressed(isPinned());
    }

    @Override
    public void getTooltips(ITooltipBuilder tooltip) {
        String key = !fits ? "too_large" : isPinned() ? "unpin" : "pin";
        tooltip.add(Component.translatable("gui." + MechanicalCrafterPreview.MOD_ID + "." + key));
    }
}
