package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import com.google.common.collect.MapMaker;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.vizpasjuste.mechanicalcrafterpreview.client.PinSupport;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/** Right-clicking the front of a Mechanical Crafter while holding the blueprint fills in the pinned recipe. */
final class CrafterClick {
    /** Create gives these their own use on crafters. */
    private static final Set<ResourceLocation> CREATE_TOOLS = Set.of(
            new ResourceLocation("create", "wrench"),
            CrafterFiller.SLOT_COVER,
            new ResourceLocation("create", "mechanical_arm"));
    /** Holding the button clicks again every 4 ticks. Clicks closer together than this count as one. */
    private static final int SAME_CLICK_TICKS = 7;
    /**
     * Game time of each player's last click on a crafter with the blueprint. Compares players by identity, because in
     * singleplayer the one on the client and the one on the server count as equal.
     */
    private static final Map<Player, Long> lastClicks = new MapMaker().weakKeys().makeMap();

    private CrafterClick() {}

    /** Runs on both sides, before the block or the held items get the click. */
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        ItemStack mainHand = player.getMainHandItem();
        boolean inMainHand = mainHand.getItem() instanceof BlueprintItem;
        // With one in each hand, the larger one counts
        Optional<BlueprintSize> size = Stream.of(mainHand, player.getOffhandItem())
                .flatMap(stack -> BlueprintItem.sizeOf(stack).stream()).max(Comparator.naturalOrder());
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isSpectator() || player.isSecondaryUseActive()
                || size.isEmpty()
                || !(level.getBlockEntity(event.getPos()) instanceof MechanicalCrafterBlockEntity crafter)) {
            return;
        }
        Direction front = level.getBlockState(event.getPos()).getValue(MechanicalCrafterBlock.HORIZONTAL_FACING);
        Optional<ResourceLocation> pinned = PinnedRecipe.of(player);
        if (event.getFace() != front || pinned.isEmpty() && !inMainHand
                || CREATE_TOOLS.contains(BuiltInRegistries.ITEM.getKey(mainHand.getItem()))) {
            return;
        }

        long now = level.getGameTime();
        boolean stillHeld = now - lastClicks.getOrDefault(player, Long.MIN_VALUE / 2) < SAME_CLICK_TICKS;
        // An empty hand takes out the item or cover, as always in Create.
        if (!stillHeld && mainHand.isEmpty() && crafter.craftingItemOrCoverPresent()) {
            return;
        }
        lastClicks.put(player, now);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (stillHeld) {
            return;
        }
        // Empty too when the recipe has changed since it was pinned, and no longer exists or fits
        Optional<Recipe<?>> recipe = pinned.flatMap(level.getRecipeManager()::byKey).<Recipe<?>>map(r -> r)
                .filter(r -> BlueprintSize.smallestFor(r).isPresent());
        Optional<Component> message = Optional.empty();
        if (level.isClientSide) {
            // Only the player's own game knows which recipe viewer it has
            if (recipe.isEmpty()) {
                message = Optional.of(PinSupport.message());
            }
        } else if (recipe.isPresent()) {
            message = fill(player, crafter, front, recipe.get(), size.get());
        }
        message.ifPresent(text -> player.displayClientMessage(text, true));
    }

    /** Returns what to tell the player, if anything. */
    private static Optional<Component> fill(Player player, MechanicalCrafterBlockEntity crafter, Direction front,
            Recipe<?> recipe, BlueprintSize size) {
        return CrafterGrid.of(recipe, size, player.level().registryAccess())
                .map(grid -> CrafterFiller.fill(player, crafter, front, grid))
                .orElseGet(() -> CrafterFiller.message("needs_size", BlueprintSize.smallestFor(recipe).orElseThrow().label()));
    }
}
