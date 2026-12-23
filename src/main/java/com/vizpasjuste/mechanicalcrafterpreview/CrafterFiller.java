package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Puts a recipe's items from a player's inventory and active backpack into a wall of connected Mechanical Crafters, and
 * covers the rest.
 */
final class CrafterFiller {
    static final ResourceLocation SLOT_COVER = new ResourceLocation("create", "crafter_slot_cover");
    private static final int MAX_NAMES_IN_MESSAGE = 3;

    /** A crafter's place in the wall seen from the front, counted from the top left. */
    private record Cell(int x, int y) {}

    private record Need(MechanicalCrafterBlockEntity crafter, Ingredient ingredient) {}

    private CrafterFiller() {}

    /**
     * Fills in what the player has, and covers the unused crafters if the wall is no bigger than the blueprint's grid.
     * Returns what to tell the player, empty when everything went in. Covers the player doesn't have are not mentioned.
     */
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
        boolean fitsBlueprint = fitsBlueprint(wall.keySet(), grid);
        // Covers come off where the recipe needs them. Bigger walls don't get new ones, so there a place without covers is better.
        Optional<Map<Cell, Ingredient>> free = placements.stream().filter(p -> !isBlocked(wall, p))
                .min(Comparator.comparing(p -> !fitsBlueprint && needsCovered(wall, p)));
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
        ActiveBackpack backpack = ActiveBackpack.of(player);
        List<MechanicalCrafterBlockEntity> unused = fitsBlueprint ? unused(wall, free.get()) : List.of();
        if (needs.isEmpty()) {
            return coverAll(player, backpack, unused, front) ? Optional.empty() : message("already_filled");
        }
        // All of them before the first item goes in, or the crafters could start on half a recipe
        needs.stream().map(Need::crafter).filter(CrafterFiller::isCovered).forEach(crafter -> click(player, crafter, front, ItemStack.EMPTY));
        // Picky slots choose first, so that "any planks" doesn't use up the oak planks another slot insists on.
        // A backpack that is itself an ingredient goes last, after what is inside it.
        needs.sort(Comparator.comparing((Need need) -> backpack.isIngredient(need.ingredient))
                .thenComparingInt(need -> need.ingredient.getItems().length));

        Map<Component, Integer> missing = new LinkedHashMap<>();
        for (Need need : needs) {
            ItemStack item = take(player, backpack, need.ingredient);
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
        coverAll(player, backpack, unused, front);
        player.getInventory().setChanged();
        return missing.isEmpty() ? Optional.empty() : Optional.of(missingMessage(missing));
    }

    private static boolean fitsBlueprint(Set<Cell> cells, CrafterGrid grid) {
        return cells.stream().allMatch(cell -> cell.x < grid.size() && cell.y < grid.size());
    }

    /** The crafters that the recipe leaves empty and that have no cover yet. */
    private static List<MechanicalCrafterBlockEntity> unused(Map<Cell, MechanicalCrafterBlockEntity> wall,
            Map<Cell, Ingredient> placement) {
        return wall.entrySet().stream()
                .filter(entry -> !placement.containsKey(entry.getKey()) && !entry.getValue().craftingItemOrCoverPresent())
                .map(Map.Entry::getValue).toList();
    }

    /** Puts slot covers on the crafters for as long as the player has any. Returns whether it placed at least one. */
    private static boolean coverAll(Player player, ActiveBackpack backpack, List<MechanicalCrafterBlockEntity> crafters,
            Direction front) {
        boolean placed = false;
        for (MechanicalCrafterBlockEntity crafter : crafters) {
            ItemStack cover = carriedCover(player);
            boolean fromBackpack = cover.isEmpty();
            if (fromBackpack) {
                cover = backpack.take(CrafterFiller::isCover, true);
            }
            if (cover.isEmpty()) {
                break;
            }
            placed |= click(player, crafter, front, cover);
            if (fromBackpack && cover.isEmpty()) {
                backpack.take(CrafterFiller::isCover, false); // Create used up the simulated one
            }
        }
        return placed;
    }

    /**
     * As if the player clicked with that item, so that Create does the work: a cover is placed, and used up outside creative
     * mode. An empty hand takes the cover off and puts it in the inventory, or drops it when that is full.
     */
    private static boolean click(Player player, MechanicalCrafterBlockEntity crafter, Direction front, ItemStack item) {
        BlockPos pos = crafter.getBlockPos();
        // Create looks at what is in the hand, so it has to be there for a moment
        Inventory inventory = player.getInventory();
        ItemStack held = inventory.items.get(inventory.selected);
        inventory.items.set(inventory.selected, item);
        try {
            return crafter.getBlockState().use(player.level(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(pos.getCenter(), front, pos, false)).consumesAction();
        } finally {
            ItemStack left = inventory.items.get(inventory.selected);
            inventory.items.set(inventory.selected, held);
            if (left != item && !left.isEmpty()) {
                // The cover that came off went into the empty hand, and the player's game was told so
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                            ClientboundContainerSetSlotPacket.PLAYER_INVENTORY, 0, inventory.selected, held));
                }
                inventory.placeItemBackInInventory(left);
            }
        }
    }

    /** The first stack of slot covers in the inventory. Unlike ingredients, creative players must carry one. */
    private static ItemStack carriedCover(Player player) {
        Inventory inventory = player.getInventory();
        return Stream.concat(inventory.items.stream(), inventory.offhand.stream())
                .filter(CrafterFiller::isCover)
                .findFirst().orElse(ItemStack.EMPTY);
    }

    private static boolean isCover(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(SLOT_COVER);
    }

    static Optional<Component> message(String key, Object... args) {
        return Optional.of(text(key, args));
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
                .map(i -> i % grid.size()).sorted().toArray();
        int firstPlusLast = columns.length == 0 ? 0 : columns[0] + columns[columns.length - 1];

        List<Cell> offsets = new ArrayList<>();
        for (int y = 1 - grid.size(); y < height; y++) {
            for (int x = 1 - grid.size(); x < width; x++) {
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
                    placement.put(new Cell(offset.x + i % grid.size(), offset.y + i / grid.size()),
                            grid.slots().get(i));
                }
            }
            if (wall.keySet().containsAll(placement.keySet())) {
                placements.add(placement);
            }
        }
        return placements;
    }

    /** Whether an item that doesn't belong there is in the way. */
    private static boolean isBlocked(Map<Cell, MechanicalCrafterBlockEntity> wall, Map<Cell, Ingredient> placement) {
        return wall.entrySet().stream().anyMatch(entry -> {
            MechanicalCrafterBlockEntity crafter = entry.getValue();
            Ingredient wanted = placement.get(entry.getKey());
            return crafter.craftingItemPresent() && (wanted == null || !wanted.test(crafter.getInventory().getItem(0)));
        });
    }

    private static boolean needsCovered(Map<Cell, MechanicalCrafterBlockEntity> wall, Map<Cell, Ingredient> placement) {
        return placement.keySet().stream().anyMatch(cell -> isCovered(wall.get(cell)));
    }

    /** One matching item out of the inventory, else out of the backpack. Creative players get items they don't carry for free. */
    private static ItemStack take(Player player, ActiveBackpack backpack, Ingredient ingredient) {
        Inventory inventory = player.getInventory();
        for (List<ItemStack> stacks : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack stack : stacks) {
                if (!stack.isEmpty() && ingredient.test(stack)) {
                    return player.getAbilities().instabuild ? stack.copyWithCount(1) : stack.split(1);
                }
            }
        }
        ItemStack packed = backpack.take(ingredient, player.getAbilities().instabuild);
        if (!packed.isEmpty()) {
            return packed;
        }
        ItemStack[] options = ingredient.getItems();
        return player.getAbilities().instabuild && options.length > 0 ? options[0].copyWithCount(1) : ItemStack.EMPTY;
    }
}
