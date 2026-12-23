package com.vizpasjuste.mechanicalcrafterpreview.client;

import com.vizpasjuste.mechanicalcrafterpreview.BlueprintItem;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintSize;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Everything that only exists in the player's game. Never loaded on a dedicated server. */
public final class ClientSetup {
    /** Vanilla multiplies movement by 0.2 while an item is in use. */
    private static final float USE_ITEM_SLOWDOWN = 0.2F;

    private ClientSetup() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(ClientSetup::registerModels);
        modBus.addListener(ClientSetup::registerRenderers);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onMovementInput);
    }

    private static void registerModels(ModelEvent.RegisterAdditional event) {
        for (BlueprintSize size : BlueprintSize.values()) {
            event.register(BlueprintRenderer.boardModel(size));
        }
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MechanicalCrafterPreview.HANGING_BLUEPRINT.get(), HangingBlueprintRenderer::new);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            BlueprintHandPose.tick();
        }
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
