package com.vizpasjuste.mechanicalcrafterpreview.client;

import java.util.Arrays;

import com.vizpasjuste.mechanicalcrafterpreview.BlueprintItem;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintSize;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = MechanicalCrafterPreview.MOD_ID, dist = Dist.CLIENT)
public class ClientSetup {
    /** Vanilla multiplies movement by 0.2 while an item is in use. */
    private static final float USE_ITEM_SLOWDOWN = 0.2F;

    public ClientSetup(IEventBus modBus) {
        modBus.addListener(ClientSetup::registerExtensions);
        modBus.addListener(ClientSetup::registerModels);
        modBus.addListener(ClientSetup::registerRenderers);
        NeoForge.EVENT_BUS.addListener(ClientSetup::onClientTick);
        NeoForge.EVENT_BUS.addListener(ClientSetup::onMovementInput);
    }

    private static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new BlueprintExtensions(), Arrays.stream(BlueprintSize.values())
                .map(MechanicalCrafterPreview::blueprint).toArray(Item[]::new));
    }

    private static void registerModels(ModelEvent.RegisterAdditional event) {
        for (BlueprintSize size : BlueprintSize.values()) {
            event.register(BlueprintRenderer.boardModel(size));
        }
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MechanicalCrafterPreview.HANGING_BLUEPRINT.get(), HangingBlueprintRenderer::new);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        BlueprintHandPose.tick();
    }

    /** Runs right before vanilla slows the player down, so this cancels it out. */
    private static void onMovementInput(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        if (player.isUsingItem() && !player.isPassenger() && player.getUseItem().getItem() instanceof BlueprintItem) {
            event.getInput().leftImpulse /= USE_ITEM_SLOWDOWN;
            event.getInput().forwardImpulse /= USE_ITEM_SLOWDOWN;
        }
    }
}
