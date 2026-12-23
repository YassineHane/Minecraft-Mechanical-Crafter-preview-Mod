package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.Optional;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent when the player clicks the pin button next to a recipe. Empty means unpin. */
public record PinRecipePayload(Optional<ResourceLocation> recipe) implements CustomPacketPayload {
    public static final Type<PinRecipePayload> TYPE = new Type<>(MechanicalCrafterPreview.id("pin_recipe"));
    public static final StreamCodec<ByteBuf, PinRecipePayload> STREAM_CODEC =
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).map(PinRecipePayload::new, PinRecipePayload::recipe);

    @Override
    public Type<PinRecipePayload> type() {
        return TYPE;
    }

    static void handle(PinRecipePayload payload, IPayloadContext context) {
        Player player = context.player();
        if (payload.recipe.isEmpty()) {
            player.removeData(MechanicalCrafterPreview.PINNED_RECIPE);
            return;
        }
        ResourceLocation id = payload.recipe.get();
        // The client could send anything, so only accept real recipes that fit on a blueprint.
        player.level().getRecipeManager().byKey(id)
                .filter(holder -> BlueprintSize.smallestFor(holder.value()).isPresent())
                .ifPresent(holder -> player.setData(MechanicalCrafterPreview.PINNED_RECIPE, id));
    }
}
