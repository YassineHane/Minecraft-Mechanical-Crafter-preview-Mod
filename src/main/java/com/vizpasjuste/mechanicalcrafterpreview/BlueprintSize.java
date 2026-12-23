package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.Arrays;
import java.util.Optional;

import net.minecraft.world.item.crafting.Recipe;

/** The blueprints, from small to large. Each is made from the one before it. */
public enum BlueprintSize {
    // The 5x5 one has no size in its id because it was once the only one.
    THREE(3, "mechanical_crafter_blueprint_3x3"),
    FIVE(5, "mechanical_crafter_blueprint"),
    SEVEN(7, "mechanical_crafter_blueprint_7x7"),
    NINE(9, "mechanical_crafter_blueprint_9x9");

    public static final BlueprintSize LARGEST = NINE;

    /** Crafters along one side of the grid. */
    public final int cells;
    final String itemId;

    BlueprintSize(int cells, String itemId) {
        this.cells = cells;
        this.itemId = itemId;
    }

    /** Empty when the recipe is too large for every blueprint, or has no fixed layout. */
    public static Optional<BlueprintSize> smallestFor(Recipe<?> recipe) {
        return Arrays.stream(values()).filter(size -> CrafterGrid.fits(recipe, size)).findFirst();
    }

    /** For example "5x5". */
    public String label() {
        return cells + "x" + cells;
    }
}
