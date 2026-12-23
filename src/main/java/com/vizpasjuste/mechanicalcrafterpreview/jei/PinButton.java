package com.vizpasjuste.mechanicalcrafterpreview.jei;

import java.util.Optional;

import com.vizpasjuste.mechanicalcrafterpreview.BlueprintSize;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;
import com.vizpasjuste.mechanicalcrafterpreview.PinRecipePayload;

import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.buttons.IButtonState;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

class PinButton implements IIconButtonController {
    private final RecipeHolder<?> recipe;
    private final IDrawable icon;
    /** The smallest blueprint that can show the recipe. Empty when none can. */
    private final Optional<BlueprintSize> needed;

    PinButton(RecipeHolder<?> recipe, IDrawable icon) {
        this.recipe = recipe;
        this.icon = icon;
        this.needed = BlueprintSize.smallestFor(recipe.value());
    }

    private boolean isPinned() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null
                && MechanicalCrafterPreview.pinnedRecipe(player).filter(recipe.id()::equals).isPresent();
    }

    @Override
    public boolean onPress(IJeiUserInput input) {
        if (needed.isEmpty()) {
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
        state.setActive(needed.isPresent());
        updateState(state);
    }

    @Override
    public void updateState(IButtonState state) {
        state.setForcePressed(isPinned());
    }

    @Override
    public void getTooltips(ITooltipBuilder tooltip) {
        if (needed.isEmpty()) {
            tooltip.add(text("too_large", BlueprintSize.LARGEST.label()));
            return;
        }
        tooltip.add(text(isPinned() ? "unpin" : "pin"));
        if (needed.get() != BlueprintSize.values()[0]) {
            String key = needed.get() == BlueprintSize.LARGEST ? "needs_size" : "needs_size_or_larger";
            tooltip.add(text(key, needed.get().label()).withStyle(ChatFormatting.GRAY));
        }
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("gui." + MechanicalCrafterPreview.MOD_ID + "." + key, args);
    }
}
