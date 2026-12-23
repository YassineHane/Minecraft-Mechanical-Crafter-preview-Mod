package com.vizpasjuste.mechanicalcrafterpreview;

import java.util.EnumMap;
import java.util.Map;

import com.vizpasjuste.mechanicalcrafterpreview.client.ClientSetup;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(MechanicalCrafterPreview.MOD_ID)
public class MechanicalCrafterPreview {
    public static final String MOD_ID = "mechanical_crafter_preview";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);

    private static final Map<BlueprintSize, RegistryObject<BlueprintItem>> BLUEPRINTS = new EnumMap<>(BlueprintSize.class);
    static {
        for (BlueprintSize size : BlueprintSize.values()) {
            BLUEPRINTS.put(size, ITEMS.register(size.itemId,
                    () -> new BlueprintItem(size, new Item.Properties().stacksTo(1))));
        }
    }

    /** Same settings as vanilla's painting. */
    public static final RegistryObject<EntityType<HangingBlueprint>> HANGING_BLUEPRINT =
            ENTITIES.register("hanging_blueprint", () -> EntityType.Builder
                    .<HangingBlueprint>of(HangingBlueprint::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE)
                    .build("hanging_blueprint"));

    // Newer versions of Forge pass the context to the constructor instead, but older ones can't
    @SuppressWarnings("removal")
    public MechanicalCrafterPreview() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(MechanicalCrafterPreview::fillCreativeTabs);
        PinRecipePacket.register();
        PinnedRecipe.register();
        MinecraftForge.EVENT_BUS.addListener(CrafterClick::onRightClickBlock);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientSetup.register(modBus);
        }
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public static BlueprintItem blueprint(BlueprintSize size) {
        return BLUEPRINTS.get(size).get();
    }

    /** The recipe viewer to name in texts. Only right on the player's side. EMI replaces JEI's screens when both are there. */
    static String recipeViewerName() {
        return ModList.get().isLoaded("emi") ? "EMI" : "JEI";
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            BLUEPRINTS.values().forEach(event::accept);
        }
    }
}
