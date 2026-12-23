package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.function.Predicate;

import com.mojang.logging.LogUtils;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.EmptyHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;

/**
 * The backpack that Sophisticated Backpacks' own key opens: the first one worn, else in the offhand, else in the inventory.
 * Other backpacks are never used. Empty when there is none or the mod isn't installed.
 */
record ActiveBackpack(ItemStack stack, IItemHandler contents) {
    private static final ActiveBackpack NONE = new ActiveBackpack(ItemStack.EMPTY, EmptyHandler.INSTANCE);

    /** Only loaded when the mod is there. */
    private static final class Finder {
        static ItemStack find(Player player) {
            ItemStack[] found = {ItemStack.EMPTY};
            PlayerInventoryProvider.get().runOnBackpacks(player, (backpack, handler, identifier, slot) -> {
                found[0] = backpack;
                return true; // Stop at the first one
            });
            return found[0];
        }
    }

    static ActiveBackpack of(Player player) {
        if (!ModList.get().isLoaded("sophisticatedbackpacks")) {
            return NONE;
        }
        try {
            ItemStack stack = Finder.find(player);
            IItemHandler contents = stack.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
            return contents == null ? NONE : new ActiveBackpack(stack, contents);
        } catch (LinkageError | RuntimeException e) {
            // Not an official API, so another version may differ. The inventory still works.
            LogUtils.getLogger().warn("Could not look into the player's backpack", e);
            return NONE;
        }
    }

    /** Whether the backpack itself could be used up as this ingredient, as when upgrading it. */
    boolean isIngredient(Ingredient ingredient) {
        return !stack.isEmpty() && ingredient.test(stack);
    }

    /** One matching item, which stays in the backpack when only simulated. */
    ItemStack take(Predicate<ItemStack> wanted, boolean simulate) {
        // The stack is empty once the backpack itself went into a crafter
        for (int slot = 0; !stack.isEmpty() && slot < contents.getSlots(); slot++) {
            ItemStack item = contents.getStackInSlot(slot);
            if (!item.isEmpty() && wanted.test(item)) {
                ItemStack taken = contents.extractItem(slot, 1, simulate);
                if (!taken.isEmpty()) {
                    return taken;
                }
            }
        }
        return ItemStack.EMPTY;
    }
}
