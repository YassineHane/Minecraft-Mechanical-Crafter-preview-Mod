package com.vizpasjuste.mechanicalcrafterpreview.jei;

import com.vizpasjuste.mechanicalcrafterpreview.client.RecipePin;

import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.buttons.IButtonState;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.inputs.IJeiUserInput;

class JeiPinButton implements IIconButtonController {
    private final RecipePin pin;
    private final IDrawable icon;

    JeiPinButton(RecipePin pin, IDrawable icon) {
        this.pin = pin;
        this.icon = icon;
    }

    @Override
    public boolean onPress(IJeiUserInput input) {
        // JEI first asks whether the click would be handled, then sends the real one.
        if (!input.isSimulate()) {
            pin.toggle();
        }
        return pin.canPin();
    }

    @Override
    public void initState(IButtonState state) {
        state.setIcon(icon);
        state.setActive(pin.canPin());
        updateState(state);
    }

    @Override
    public void updateState(IButtonState state) {
        state.setForcePressed(pin.isPinned());
    }

    @Override
    public void getTooltips(ITooltipBuilder tooltip) {
        pin.tooltip().forEach(tooltip::add);
    }
}
