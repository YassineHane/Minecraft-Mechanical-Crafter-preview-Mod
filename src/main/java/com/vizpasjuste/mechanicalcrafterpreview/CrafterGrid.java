package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;

/**
 * A recipe laid out on the blueprint's square grid.
 *
 * @param slots SIZE * SIZE ingredients, row by row from the top left
 */
public record CrafterGrid(List<Ingredient> slots, ItemStack result) {
    public static final int SIZE = 5;

    private record Shape(int width, int height) {}

    /** Whether the recipe has a fixed layout that mechanical crafters can make, whatever its size. */
    public static boolean hasLayout(Recipe<?> recipe) {
        return shapeOf(recipe).isPresent();
    }

    public static boolean fits(Recipe<?> recipe) {
        return shapeOf(recipe).filter(shape -> shape.width <= SIZE && shape.height <= SIZE).isPresent();
    }

    /** Puts the recipe at the bottom of the grid, centred; when it can't be centred exactly it goes left of the centre. */
    public static Optional<CrafterGrid> of(Recipe<?> recipe, HolderLookup.Provider registries) {
        if (!fits(recipe)) {
            return Optional.empty();
        }
        Shape shape = shapeOf(recipe).orElseThrow();
        List<Ingredient> slots = new ArrayList<>(Collections.nCopies(SIZE * SIZE, Ingredient.EMPTY));
        int left = (SIZE - shape.width) / 2;
        int top = SIZE - shape.height;
        List<Ingredient> ingredients = recipe.getIngredients();
        for (int i = 0; i < ingredients.size(); i++) {
            int x = left + i % shape.width;
            int y = top + i / shape.width;
            slots.set(y * SIZE + x, ingredients.get(i));
        }
        return Optional.of(new CrafterGrid(List.copyOf(slots), recipe.getResultItem(registries)));
    }

    private static Optional<Shape> shapeOf(Recipe<?> recipe) {
        // Create's mechanical crafting recipes are shaped recipes too.
        if (recipe instanceof ShapedRecipe shaped) {
            return Optional.of(new Shape(shaped.getWidth(), shaped.getHeight()));
        }
        // Crafters can also run shapeless recipes with a single ingredient.
        if (recipe instanceof CraftingRecipe && recipe.getIngredients().size() == 1) {
            return Optional.of(new Shape(1, 1));
        }
        return Optional.empty();
    }
}
