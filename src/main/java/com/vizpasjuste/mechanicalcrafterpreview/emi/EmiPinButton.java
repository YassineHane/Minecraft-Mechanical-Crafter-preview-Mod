package com.vizpasjuste.mechanicalcrafterpreview.emi;

import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.vizpasjuste.mechanicalcrafterpreview.client.RecipePin;

import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** As large as EMI's own buttons. Dark while the recipe is pinned, with a faded icon when it can't be. */
class EmiPinButton extends Widget {
    private static final int SIZE = 12;
    /** Where vanilla's buttons are in its widgets texture, from the top, and how large they are there. */
    private static final int DARK = 46;
    private static final int NORMAL = 66;
    private static final int HOVERED = 86;
    private static final int TEXTURE_WIDTH = 200;
    private static final int TEXTURE_HEIGHT = 20;
    private static final int BORDER = 4;

    private final RecipePin pin;
    private final Bounds bounds;

    EmiPinButton(RecipePin pin, int x, int y) {
        this.pin = pin;
        this.bounds = new Bounds(x, y, SIZE, SIZE);
    }

    @Override
    public Bounds getBounds() {
        return bounds;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        int background = !pin.canPin() || pin.isPinned() ? DARK
                : bounds.contains(mouseX, mouseY) ? HOVERED : NORMAL;
        graphics.blitNineSliced(AbstractWidget.WIDGETS_LOCATION, bounds.x(), bounds.y(), SIZE, SIZE, BORDER,
                TEXTURE_WIDTH, TEXTURE_HEIGHT, 0, background);
        int margin = (SIZE - RecipePin.ICON_SIZE) / 2;
        graphics.setColor(1, 1, 1, pin.canPin() ? 1 : 0.4F);
        RenderSystem.enableBlend();
        graphics.blit(RecipePin.ICON, bounds.x() + margin, bounds.y() + margin, 0, 0,
                RecipePin.ICON_SIZE, RecipePin.ICON_SIZE, RecipePin.ICON_SIZE, RecipePin.ICON_SIZE);
        graphics.setColor(1, 1, 1, 1);
    }

    @Override
    public List<ClientTooltipComponent> getTooltip(int mouseX, int mouseY) {
        return pin.tooltip().stream().map(Component::getVisualOrderText).map(ClientTooltipComponent::create).toList();
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0 || !pin.canPin()) {
            return false;
        }
        pin.toggle();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        return true;
    }
}
