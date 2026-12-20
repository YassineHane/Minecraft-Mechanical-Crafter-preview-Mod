package com.vizpasjuste.mechanicalcrafterpreview.client;

import net.minecraft.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/** Picks which item to show for a slot that accepts several, such as "any planks". */
final class IngredientDisplay {
    private static final long CYCLE_MILLIS = 1000;

    private IngredientDisplay() {}

    /** One the player is carrying if there is one, otherwise each accepted item in turn. */
    static ItemStack choose(Ingredient ingredient, Player player) {
        ItemStack[] options = ingredient.getItems();
        if (options.length == 0) {
            return ItemStack.EMPTY;
        }
        if (options.length == 1) {
            return options[0];
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack carried = inventory.getItem(i);
            if (!carried.isEmpty() && ingredient.test(carried)) {
                return carried;
            }
        }
        return options[(int) (Util.getMillis() / CYCLE_MILLIS % options.length)];
    }
}
