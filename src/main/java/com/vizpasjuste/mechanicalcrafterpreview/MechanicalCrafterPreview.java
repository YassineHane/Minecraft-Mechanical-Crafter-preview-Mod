package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.Optional;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(MechanicalCrafterPreview.MOD_ID)
public class MechanicalCrafterPreview {
    public static final String MOD_ID = "mechanical_crafter_preview";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);

    public static final DeferredItem<BlueprintItem> BLUEPRINT =
            ITEMS.registerItem("mechanical_crafter_blueprint", BlueprintItem::new, new Item.Properties().stacksTo(1));

    /**
     * Id of the recipe a player has pinned. Absent when nothing is pinned. Saved with the player,
     * kept on death, and only sent to the player it belongs to.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ResourceLocation>> PINNED_RECIPE =
            ATTACHMENTS.register("pinned_recipe", () -> AttachmentType
                    .<ResourceLocation>builder(() -> {
                        throw new IllegalStateException("The pinned recipe has no default value");
                    })
                    .serialize(ResourceLocation.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, ResourceLocation.STREAM_CODEC)
                    .build());

    /** Game time of the last click on a crafter with the blueprint. Not saved. */
    static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> LAST_CRAFTER_CLICK =
            ATTACHMENTS.register("last_crafter_click", () -> AttachmentType.builder(() -> Long.MIN_VALUE / 2).build());

    public MechanicalCrafterPreview(IEventBus modBus) {
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(MechanicalCrafterPreview::registerPayloads);
        modBus.addListener(MechanicalCrafterPreview::fillCreativeTabs);
        NeoForge.EVENT_BUS.addListener(CrafterClick::onRightClickBlock);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static Optional<ResourceLocation> pinnedRecipe(Player player) {
        return player.getExistingData(PINNED_RECIPE);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(PinRecipePayload.TYPE, PinRecipePayload.STREAM_CODEC, PinRecipePayload::handle);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(BLUEPRINT);
        }
    }
}
