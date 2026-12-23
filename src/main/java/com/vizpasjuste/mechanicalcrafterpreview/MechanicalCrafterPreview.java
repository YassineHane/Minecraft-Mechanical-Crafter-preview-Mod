package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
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
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);

    private static final Map<BlueprintSize, DeferredItem<BlueprintItem>> BLUEPRINTS = new EnumMap<>(BlueprintSize.class);
    static {
        for (BlueprintSize size : BlueprintSize.values()) {
            BLUEPRINTS.put(size, ITEMS.registerItem(size.itemId, properties -> new BlueprintItem(size, properties),
                    new Item.Properties().stacksTo(1)));
        }
    }

    /** Same settings as vanilla's painting. */
    public static final DeferredHolder<EntityType<?>, EntityType<HangingBlueprint>> HANGING_BLUEPRINT =
            ENTITIES.register("hanging_blueprint", () -> EntityType.Builder
                    .<HangingBlueprint>of(HangingBlueprint::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .eyeHeight(0)
                    .clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE)
                    .build("hanging_blueprint"));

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
        ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(MechanicalCrafterPreview::registerPayloads);
        modBus.addListener(MechanicalCrafterPreview::fillCreativeTabs);
        NeoForge.EVENT_BUS.addListener(CrafterClick::onRightClickBlock);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static BlueprintItem blueprint(BlueprintSize size) {
        return BLUEPRINTS.get(size).get();
    }

    public static Optional<ResourceLocation> pinnedRecipe(Player player) {
        return player.getExistingData(PINNED_RECIPE);
    }

    /** The recipe viewer to name in texts. Only right on the player's side. EMI replaces JEI's screens when both are there. */
    static String recipeViewerName() {
        return ModList.get().isLoaded("emi") ? "EMI" : "JEI";
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(PinRecipePayload.TYPE, PinRecipePayload.STREAM_CODEC, PinRecipePayload::handle);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            BLUEPRINTS.values().forEach(event::accept);
        }
    }
}
