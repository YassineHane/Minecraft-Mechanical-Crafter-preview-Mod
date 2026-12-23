package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.vizpasjuste.mechanicalcrafterpreview.client.BlueprintExtensions;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * Shows the holder's pinned recipe. Holding right-click raises it, like a shield (but it blocks nothing).
 * Sneaking and right-clicking a wall hangs it there, see {@link HangingBlueprint}.
 */
public class BlueprintItem extends Item {
    private static final ResourceLocation MECHANICAL_CRAFTER =
            new ResourceLocation("create", "mechanical_crafter");

    private final BlueprintSize size;

    public BlueprintItem(BlueprintSize size, Properties properties) {
        super(properties);
        this.size = size;
    }

    /** Empty when the item is not a blueprint. */
    public static Optional<BlueprintSize> sizeOf(ItemStack stack) {
        return stack.getItem() instanceof BlueprintItem blueprint ? Optional.of(blueprint.size) : Optional.empty();
    }

    /**
     * Mechanical Crafters accept any item that is right-clicked onto them, even from the offhand.
     * Stopping here, before the block gets the click, keeps the blueprint out of the crafter.
     * {@link CrafterClick} has already handled the clicks that fill in the recipe.
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(
                context.getLevel().getBlockState(context.getClickedPos()).getBlock());
        return block.equals(MECHANICAL_CRAFTER) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    /** Only while sneaking, because a plain right-click near a wall is for raising the board. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        Direction face = context.getClickedFace();
        BlockPos pos = context.getClickedPos().relative(face);
        ItemStack stack = context.getItemInHand();
        if (player == null || !player.isSecondaryUseActive() || face.getAxis().isVertical()
                || !player.mayUseItemAt(pos, face, stack)) {
            return InteractionResult.PASS;
        }
        HangingBlueprint hanging = new HangingBlueprint(level, pos, face, stack.copyWithCount(1));
        if (!hanging.survives()) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            hanging.playPlacementSound();
            level.gameEvent(player, GameEvent.ENTITY_PLACE, hanging.position());
            level.addFreshEntity(hanging);
        }
        stack.shrink(1);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    /** Only the pose: blocking damage depends on the SHIELD_BLOCK action, which this item doesn't have. */
    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        for (String line : List.of("pin", "raise", "fill", "hang")) {
            // Only the first line names the recipe viewer
            tooltip.add(Component.translatable("tooltip." + MechanicalCrafterPreview.MOD_ID + "." + line,
                    MechanicalCrafterPreview.recipeViewerName())
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    /** Only called in the player's game, never on a dedicated server. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new BlueprintExtensions());
    }
}
