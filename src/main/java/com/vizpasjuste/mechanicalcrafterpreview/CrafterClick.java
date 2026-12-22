package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.Optional;
import java.util.Set;

import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Right-clicking the front of a Mechanical Crafter while holding the blueprint fills in the pinned recipe. */
final class CrafterClick {
    /** Create gives these their own use on crafters. */
    private static final Set<ResourceLocation> CREATE_TOOLS = Set.of(
            ResourceLocation.fromNamespaceAndPath("create", "wrench"),
            ResourceLocation.fromNamespaceAndPath("create", "crafter_slot_cover"),
            ResourceLocation.fromNamespaceAndPath("create", "mechanical_arm"));
    /** Holding the button clicks again every 4 ticks. Clicks closer together than this count as one. */
    private static final int SAME_CLICK_TICKS = 7;

    private CrafterClick() {}

    /** Runs on both sides, before the block or the held items get the click. */
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        ItemStack mainHand = player.getMainHandItem();
        boolean inMainHand = mainHand.getItem() instanceof BlueprintItem;
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isSpectator() || player.isSecondaryUseActive()
                || !inMainHand && !(player.getOffhandItem().getItem() instanceof BlueprintItem)
                || !(level.getBlockEntity(event.getPos()) instanceof MechanicalCrafterBlockEntity crafter)) {
            return;
        }
        Direction front = level.getBlockState(event.getPos()).getValue(MechanicalCrafterBlock.HORIZONTAL_FACING);
        Optional<ResourceLocation> pinned = MechanicalCrafterPreview.pinnedRecipe(player);
        if (event.getFace() != front || pinned.isEmpty() && !inMainHand
                || CREATE_TOOLS.contains(BuiltInRegistries.ITEM.getKey(mainHand.getItem()))) {
            return;
        }

        long now = level.getGameTime();
        boolean stillHeld = now - player.getData(MechanicalCrafterPreview.LAST_CRAFTER_CLICK) < SAME_CLICK_TICKS;
        // An empty hand takes out the item or cover, as always in Create.
        if (!stillHeld && mainHand.isEmpty() && crafter.craftingItemOrCoverPresent()) {
            return;
        }
        player.setData(MechanicalCrafterPreview.LAST_CRAFTER_CLICK, now);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide || stillHeld) {
            return;
        }
        Optional<CrafterGrid> grid = pinned.flatMap(level.getRecipeManager()::byKey)
                .map(RecipeHolder::value)
                .flatMap(recipe -> CrafterGrid.of(recipe, level.registryAccess()));
        Optional<Component> problem = grid.isEmpty()
                ? CrafterFiller.message("nothing_pinned")
                : CrafterFiller.fill(player, crafter, front, grid.get());
        problem.ifPresent(text -> player.displayClientMessage(text, true));
    }
}
