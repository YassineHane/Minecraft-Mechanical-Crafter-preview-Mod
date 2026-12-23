package com.vizpasjuste.mechanicalcrafterpreview.client;

import java.util.ArrayList;
import java.util.List;

import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;
import com.vizpasjuste.mechanicalcrafterpreview.emi.EmiRecipes;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.fml.ModList;

/** Whether this player's game has a recipe viewer that can pin recipes, and what to tell them when it doesn't. */
public enum PinSupport {
    READY,
    NO_VIEWER,
    /** Create only gives its recipes to JEI, so EMI needs something next to it that passes them on. */
    EMI_ALONE,
    OLD_JEI;

    /** The first version where mods can add buttons to recipes. */
    private static final String MIN_JEI = "15.40";

    /** TooManyRecipeViewers counts as JEI here, because it takes its place. It only works with EMI. */
    public static PinSupport current() {
        if (ModList.get().isLoaded("emi")) {
            return EmiRecipes.hasCrafterRecipes() ? READY : EMI_ALONE;
        }
        if (!ModList.get().isLoaded("jei")) {
            return NO_VIEWER;
        }
        return isJeiNewEnough() ? READY : OLD_JEI;
    }

    public static boolean isJeiNewEnough() {
        return ModList.get().getModContainerById("jei").filter(jei ->
                jei.getModInfo().getVersion().compareTo(new DefaultArtifactVersion(MIN_JEI)) >= 0).isPresent();
    }

    /** The recipe viewer to name in texts. EMI replaces JEI's screens when both are there. */
    private static String viewerName() {
        return ModList.get().isLoaded("emi") ? "EMI" : "JEI";
    }

    /** For above the hotbar, when there is no recipe to fill in. */
    public static Component message() {
        return current().text("message");
    }

    /** For on the board, when there is no recipe to show. */
    static Component note() {
        return current().text("board");
    }

    /** What the blueprint item says about itself. */
    public static List<Component> tooltip() {
        return tooltip(Screen.hasShiftDown());
    }

    public static List<Component> tooltip(boolean shiftDown) {
        PinSupport support = current();
        List<Component> lines = new ArrayList<>();
        lines.add(support.text("tooltip").withStyle(support == READY ? ChatFormatting.GRAY : ChatFormatting.RED));
        if (support != READY && shiftDown) {
            String details = "tooltip." + MechanicalCrafterPreview.MOD_ID + ".details";
            lines.add(support.text("details").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(details + ".install").withStyle(ChatFormatting.GRAY));
            lines.add(Component.empty());
            lines.add(support == OLD_JEI ? Component.translatable(details + ".new_jei", MIN_JEI) : Component.translatable(details + ".jei"));
            lines.add(Component.translatable(details + ".emi"));
            return lines;
        }
        if (support != READY) {
            lines.add(Component.translatable("tooltip." + MechanicalCrafterPreview.MOD_ID + ".hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        for (String line : List.of("raise", "fill", "hang")) {
            lines.add(Component.translatable("tooltip." + MechanicalCrafterPreview.MOD_ID + "." + line)
                    .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private MutableComponent text(String place) {
        return Component.translatable("pinning." + MechanicalCrafterPreview.MOD_ID + "." + name().toLowerCase(java.util.Locale.ROOT)
                + "." + place, this == READY ? viewerName() : MIN_JEI);
    }
}
