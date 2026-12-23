package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.crafting.IShapedRecipe;

/**
 * A recipe laid out on the blueprint's square grid.
 *
 * @param size  number of columns, and of rows
 * @param slots size * size ingredients, row by row from the top left
 */
public record CrafterGrid(int size, List<Ingredient> slots, ItemStack result) {
    private record Shape(int width, int height) {}

    /** Whether the recipe has a fixed layout that mechanical crafters can make, whatever its size. */
    public static boolean hasLayout(Recipe<?> recipe) {
        return shapeOf(recipe).isPresent();
    }

    public static boolean fits(Recipe<?> recipe, BlueprintSize blueprint) {
        return shapeOf(recipe).filter(shape -> Math.max(shape.width, shape.height) <= blueprint.cells).isPresent();
    }

    /** Puts the recipe at the bottom of the grid, centred; when it can't be centred exactly it goes left of the centre. */
    public static Optional<CrafterGrid> of(Recipe<?> recipe, BlueprintSize blueprint, RegistryAccess registries) {
        if (!fits(recipe, blueprint)) {
            return Optional.empty();
        }
        int size = blueprint.cells;
        Shape shape = shapeOf(recipe).orElseThrow();
        List<Ingredient> slots = new ArrayList<>(Collections.nCopies(size * size, Ingredient.EMPTY));
        int left = (size - shape.width) / 2;
        int top = size - shape.height;
        List<Ingredient> ingredients = recipe.getIngredients();
        for (int i = 0; i < ingredients.size(); i++) {
            int x = left + i % shape.width;
            int y = top + i / shape.width;
            slots.set(y * size + x, ingredients.get(i));
        }
        return Optional.of(new CrafterGrid(size, List.copyOf(slots), recipe.getResultItem(registries)));
    }

    private static Optional<Shape> shapeOf(Recipe<?> recipe) {
        // Create's mechanical crafting recipes are shaped recipes too.
        if (recipe instanceof IShapedRecipe<?> shaped) {
            return Optional.of(new Shape(shaped.getRecipeWidth(), shaped.getRecipeHeight()));
        }
        // Crafters can also run shapeless recipes with a single ingredient.
        if (recipe instanceof CraftingRecipe && recipe.getIngredients().size() == 1) {
            return Optional.of(new Shape(1, 1));
        }
        return Optional.empty();
    }
}
