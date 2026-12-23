package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.Optional;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * Id of the recipe a player has pinned. Saved with the player in the data that Forge keeps on death, and only sent to
 * the player it belongs to. Their game makes a new player on joining, respawning and changing dimension, so it is sent
 * again then.
 */
public final class PinnedRecipe {
    private static final String KEY = MechanicalCrafterPreview.MOD_ID + ":pinned_recipe";

    private PinnedRecipe() {}

    static void register() {
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> send(event.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> send(event.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> send(event.getEntity()));
    }

    /** Empty when nothing is pinned. On the client only known for the player's own character. */
    public static Optional<ResourceLocation> of(Player player) {
        String id = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getString(KEY);
        return id.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(id));
    }

    /** On the server this also tells the player's game. */
    public static void set(Player player, Optional<ResourceLocation> recipe) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        recipe.ifPresentOrElse(id -> persisted.putString(KEY, id.toString()), () -> persisted.remove(KEY));
        data.put(Player.PERSISTED_NBT_TAG, persisted); // It was not in there yet if it was empty
        send(player);
    }

    private static void send(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            new PinRecipePacket(of(player)).sendTo(serverPlayer);
        }
    }
}
