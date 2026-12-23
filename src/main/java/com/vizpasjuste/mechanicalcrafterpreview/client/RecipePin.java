package com.vizpasjuste.mechanicalcrafterpreview.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.vizpasjuste.mechanicalcrafterpreview.BlueprintSize;
import com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;
import com.vizpasjuste.mechanicalcrafterpreview.PinRecipePacket;
import com.vizpasjuste.mechanicalcrafterpreview.PinnedRecipe;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;

/**
 * What the pin button next to a recipe does and says, whichever recipe viewer shows it. To support another viewer, add a
 * plugin for it that calls {@link #of} for each recipe and draws a button for the result, like the jei and emi packages.
 */
public final class RecipePin {
    public static final ResourceLocation ICON = MechanicalCrafterPreview.id("textures/gui/pin.png");
    public static final int ICON_SIZE = 9;

    /** Create's own ids. Viewers that take over its recipes keep them. */
    private static final Set<ResourceLocation> CRAFTER_CATEGORIES = Set.of(
            new ResourceLocation("create", "mechanical_crafting"),
            // Regular shaped recipes made in crafters, including any that are too big for a crafting table
            new ResourceLocation("create", "automatic_shaped"));

    private final Recipe<?> recipe;
    /** The smallest blueprint that can show the recipe. Empty when none can. */
    private final Optional<BlueprintSize> needed;

    private RecipePin(Recipe<?> recipe) {
        this.recipe = recipe;
        this.needed = BlueprintSize.smallestFor(recipe);
    }

    /**
     * Empty when the recipe should have no pin button.
     *
     * @param category the id of the tab that the viewer shows the recipe in
     * @param recipe   the game's recipe behind what the viewer shows, or anything else if there is none
     */
    public static Optional<RecipePin> of(ResourceLocation category, @Nullable Object recipe) {
        return isCrafterCategory(category) && recipe instanceof Recipe<?> found
                && CrafterGrid.hasLayout(found) ? Optional.of(new RecipePin(found)) : Optional.empty();
    }

    /** Whether Mechanical Crafters make the recipes in that tab. */
    public static boolean isCrafterCategory(ResourceLocation id) {
        return CRAFTER_CATEGORIES.contains(id);
    }

    /** False when the recipe is too large for every blueprint. The button is greyed out then. */
    public boolean canPin() {
        return needed.isPresent();
    }

    public boolean isPinned() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null
                && PinnedRecipe.of(player).filter(recipe.getId()::equals).isPresent();
    }

    /** The server says what the player has pinned now. */
    public static void receive(Optional<ResourceLocation> recipe) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            PinnedRecipe.set(player, recipe);
        }
    }

    /** Pins the recipe, or unpins it if it is the pinned one. */
    public void toggle() {
        if (canPin()) {
            new PinRecipePacket(isPinned() ? Optional.empty() : Optional.of(recipe.getId())).sendToServer();
        }
    }

    public List<Component> tooltip() {
        if (needed.isEmpty()) {
            return List.of(text("too_large", BlueprintSize.LARGEST.label()));
        }
        List<Component> lines = new ArrayList<>();
        lines.add(text(isPinned() ? "unpin" : "pin"));
        if (needed.get() != BlueprintSize.values()[0]) {
            String key = needed.get() == BlueprintSize.LARGEST ? "needs_size" : "needs_size_or_larger";
            lines.add(text(key, needed.get().label()).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("gui." + MechanicalCrafterPreview.MOD_ID + "." + key, args);
    }
}
