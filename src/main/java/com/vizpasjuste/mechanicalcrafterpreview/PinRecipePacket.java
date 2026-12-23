package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.Optional;
import java.util.function.Supplier;

import com.vizpasjuste.mechanicalcrafterpreview.client.RecipePin;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * To the server: the player clicked the pin button next to a recipe. To the player: what they have pinned now.
 * Empty means nothing.
 */
public record PinRecipePacket(Optional<ResourceLocation> recipe) {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(MechanicalCrafterPreview.id("main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    static void register() {
        CHANNEL.registerMessage(0, PinRecipePacket.class, PinRecipePacket::write, PinRecipePacket::read, PinRecipePacket::handle);
    }

    public void sendToServer() {
        CHANNEL.sendToServer(this);
    }

    void sendTo(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), this);
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeOptional(recipe, FriendlyByteBuf::writeResourceLocation);
    }

    private static PinRecipePacket read(FriendlyByteBuf buffer) {
        return new PinRecipePacket(buffer.readOptional(FriendlyByteBuf::readResourceLocation));
    }

    private static void handle(PinRecipePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                RecipePin.receive(packet.recipe);
            } else {
                packet.pinFor(player);
            }
        });
        context.setPacketHandled(true);
    }

    private void pinFor(ServerPlayer player) {
        // The client could send anything, so only accept real recipes that fit on a blueprint.
        if (recipe.isEmpty() || player.level().getRecipeManager().byKey(recipe.get())
                .filter(found -> BlueprintSize.smallestFor(found).isPresent()).isPresent()) {
            PinnedRecipe.set(player, recipe);
        }
    }
}
