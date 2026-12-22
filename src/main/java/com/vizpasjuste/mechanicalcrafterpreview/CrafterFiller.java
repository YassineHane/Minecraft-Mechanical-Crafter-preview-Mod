package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** Puts a recipe's items from a player's inventory into a wall of connected Mechanical Crafters. */
final class CrafterFiller {
    private static final int MAX_NAMES_IN_MESSAGE = 3;

    /** A crafter's place in the wall seen from the front, counted from the top left. */
    private record Cell(int x, int y) {}

    private record Need(MechanicalCrafterBlockEntity crafter, Ingredient ingredient) {}

    private CrafterFiller() {}

    /** Fills in what the player has. Returns what to tell the player, empty when everything went in. */
    static Optional<Component> fill(Player player, MechanicalCrafterBlockEntity clicked, Direction front, CrafterGrid grid) {
        List<MechanicalCrafterBlockEntity> chain = RecipeGridHandler.getAllCraftersOfChain(clicked);
        if (chain == null) {
            return message("no_room"); // Crafters pointing in a circle never craft anything
        }
        if (chain.stream().anyMatch(CrafterFiller::isBusy)) {
            return message("busy");
        }
        Map<Cell, MechanicalCrafterBlockEntity> wall = layOut(chain, front);
        List<Map<Cell, Ingredient>> placements = placements(wall, grid);
        if (placements.isEmpty()) {
            return message("no_room");
        }
        Optional<Map<Cell, Ingredient>> free = placements.stream().filter(p -> !isBlocked(wall, p)).findFirst();
        if (free.isEmpty()) {
            return message("blocked");
        }

        List<Need> needs = new ArrayList<>();
        free.get().forEach((cell, ingredient) -> {
            MechanicalCrafterBlockEntity crafter = wall.get(cell);
            if (!crafter.craftingItemPresent()) {
                needs.add(new Need(crafter, ingredient));
            }
        });
        if (needs.isEmpty()) {
            return message("already_filled");
        }
        // Picky slots choose first, so that "any planks" doesn't use up the oak planks another slot insists on.
        needs.sort(Comparator.comparingInt(need -> need.ingredient.getItems().length));

        Map<Component, Integer> missing = new LinkedHashMap<>();
        for (Need need : needs) {
            ItemStack item = take(player, need.ingredient);
            if (item.isEmpty()) {
                ItemStack[] options = need.ingredient.getItems();
                missing.merge(options.length == 0 ? Component.literal("?") : options[0].getHoverName(), 1, Integer::sum);
                continue;
            }
            ItemStack rest = need.crafter.getInventory().insertItem(0, item, false);
            if (!rest.isEmpty()) {
                player.getInventory().placeItemBackInInventory(rest);
            }
        }
        player.getInventory().setChanged();
        return missing.isEmpty() ? Optional.empty() : Optional.of(missingMessage(missing));
    }

    static Optional<Component> message(String key) {
        return Optional.of(text(key));
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("message." + MechanicalCrafterPreview.MOD_ID + "." + key, args);
    }

    private static Component missingMessage(Map<Component, Integer> missing) {
        MutableComponent names = Component.empty();
        int shown = 0;
        for (Map.Entry<Component, Integer> entry : missing.entrySet()) {
            if (shown == MAX_NAMES_IN_MESSAGE) {
                break;
            }
            names.append((shown == 0 ? "" : ", ") + entry.getValue() + "x ").append(entry.getKey());
            shown++;
        }
        int others = missing.size() - shown;
        return others == 0 ? text("missing", names) : text("missing_more", names, others);
    }

    private static boolean isCovered(MechanicalCrafterBlockEntity crafter) {
        return crafter.craftingItemOrCoverPresent() && !crafter.craftingItemPresent();
    }

    /** An empty, uncovered crafter only turns items away while the wall is crafting. */
    private static boolean isBusy(MechanicalCrafterBlockEntity crafter) {
        return !crafter.craftingItemOrCoverPresent()
                && !crafter.getInventory().insertItem(0, new ItemStack(Items.STONE), true).isEmpty();
    }

    private static Map<Cell, MechanicalCrafterBlockEntity> layOut(List<MechanicalCrafterBlockEntity> chain, Direction front) {
        // To the right for someone looking at the front
        Direction right = front.getCounterClockWise();
        int left = Integer.MAX_VALUE;
        int top = Integer.MIN_VALUE;
        for (MechanicalCrafterBlockEntity crafter : chain) {
            left = Math.min(left, along(crafter.getBlockPos(), right));
            top = Math.max(top, crafter.getBlockPos().getY());
        }
        Map<Cell, MechanicalCrafterBlockEntity> wall = new HashMap<>();
        for (MechanicalCrafterBlockEntity crafter : chain) {
            BlockPos pos = crafter.getBlockPos();
            wall.put(new Cell(along(pos, right) - left, top - pos.getY()), crafter);
        }
        return wall;
    }

    private static int along(BlockPos pos, Direction direction) {
        return pos.getX() * direction.getStepX() + pos.getZ() * direction.getStepZ();
    }

    /**
     * Every place in the wall with a crafter for each item, best first: as low as possible, then closest to the centre,
     * then left. On a wall as big as the blueprint's grid the first one is what the blueprint shows.
     */
    private static List<Map<Cell, Ingredient>> placements(Map<Cell, MechanicalCrafterBlockEntity> wall, CrafterGrid grid) {
        int width = wall.keySet().stream().mapToInt(Cell::x).max().orElse(0) + 1;
        int height = wall.keySet().stream().mapToInt(Cell::y).max().orElse(0) + 1;
        // The recipe's own columns count, not the grid's, so that it is also centred on walls of other widths
        int[] columns = IntStream.range(0, grid.slots().size()).filter(i -> !grid.slots().get(i).isEmpty())
                .map(i -> i % CrafterGrid.SIZE).sorted().toArray();
        int firstPlusLast = columns.length == 0 ? 0 : columns[0] + columns[columns.length - 1];

        List<Cell> offsets = new ArrayList<>();
        for (int y = 1 - CrafterGrid.SIZE; y < height; y++) {
            for (int x = 1 - CrafterGrid.SIZE; x < width; x++) {
                offsets.add(new Cell(x, y));
            }
        }
        // Places equally far from the centre stay in order, left one first
        offsets.sort(Comparator.comparingInt((Cell o) -> -o.y)
                .thenComparingInt(o -> Math.abs(2 * o.x + firstPlusLast - (width - 1))));

        List<Map<Cell, Ingredient>> placements = new ArrayList<>();
        for (Cell offset : offsets) {
            Map<Cell, Ingredient> placement = new LinkedHashMap<>();
            for (int i = 0; i < grid.slots().size(); i++) {
                if (!grid.slots().get(i).isEmpty()) {
                    placement.put(new Cell(offset.x + i % CrafterGrid.SIZE, offset.y + i / CrafterGrid.SIZE),
                            grid.slots().get(i));
                }
            }
            if (wall.keySet().containsAll(placement.keySet())) {
                placements.add(placement);
            }
        }
        return placements;
    }

    /** Whether a cover or an item that doesn't belong there is in the way. */
    private static boolean isBlocked(Map<Cell, MechanicalCrafterBlockEntity> wall, Map<Cell, Ingredient> placement) {
        return wall.entrySet().stream().anyMatch(entry -> {
            MechanicalCrafterBlockEntity crafter = entry.getValue();
            Ingredient wanted = placement.get(entry.getKey());
            if (crafter.craftingItemPresent()) {
                return wanted == null || !wanted.test(crafter.getInventory().getItem(0));
            }
            return wanted != null && isCovered(crafter);
        });
    }

    /** One matching item out of the inventory. Creative players get items they don't carry for free. */
    private static ItemStack take(Player player, Ingredient ingredient) {
        Inventory inventory = player.getInventory();
        for (List<ItemStack> stacks : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack stack : stacks) {
                if (!stack.isEmpty() && ingredient.test(stack)) {
                    return player.hasInfiniteMaterials() ? stack.copyWithCount(1) : stack.split(1);
                }
            }
        }
        ItemStack[] options = ingredient.getItems();
        return player.hasInfiniteMaterials() && options.length > 0 ? options[0].copyWithCount(1) : ItemStack.EMPTY;
    }
}
