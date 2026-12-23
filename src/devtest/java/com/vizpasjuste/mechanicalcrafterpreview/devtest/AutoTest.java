package com.vizpasjuste.mechanicalcrafterpreview.devtest;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintItem;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintSize;
import com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;
import com.vizpasjuste.mechanicalcrafterpreview.client.PinSupport;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Plays through the mod on its own, logs PASS/FAIL lines and saves screenshots. Started by the runs in build.gradle.
 * The normal test plays recipes, pin, board, walls, hang and persistence in one world, or only the part that is asked for.
 * The parts pack (inside a copy of the modpack) and photos (only takes pictures for the mod's page) have their own runs.
 * So has the part viewers, for all combinations of recipe viewers.
 *
 * To keep it short: wait for ticks or for a condition instead of a fixed time, and let one scene check several things.
 */
@Mod(value = "mechanical_crafter_preview_devtest", dist = Dist.CLIENT)
public class AutoTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "autotest";
    private static final String SLOT_COVER = "create:crafter_slot_cover";
    private static final String PISTON = "minecraft:piston";
    private static final String GENERATOR = "mechanical_crafter_preview_devtest:generator";
    private static final String PLANKS_EVEN = "mechanical_crafter_preview_devtest:planks_even";
    private static final String GIANT_WHEEL = "mechanical_crafter_preview_devtest:giant_wheel";
    /** A recipe for every size of blueprint, that doesn't fit on the next smaller one. */
    private static final String[] SIZE_RECIPES = {PISTON, GENERATOR,
            "mechanical_crafter_preview_devtest:large_generator", GIANT_WHEEL};
    private static final String GENERATOR_WALL = ".BEB./BBBBB/PFMFM/BBPBB/.CLC.";
    private static final String GENERATOR_COVERS = "#...#/...../...../...../#...#";
    private static final String EMPTY_WALL = "...../...../...../...../.....";
    /** The mod counts clicks less than 7 ticks apart as one. */
    private static final int TICKS_BETWEEN_CLICKS = 8;

    private final Minecraft mc = Minecraft.getInstance();
    private RecipeViewer viewer;
    private boolean started;
    private int failures;
    private volatile int clientTicks;
    private volatile int serverTicks;
    /** Whether the server changed something that the client may not know about yet. */
    private boolean unsettled;
    private long lastClick;
    private int wallCells = 5;
    private Direction wallFacing = Direction.SOUTH;

    public AutoTest() {
        skipGameTests();
        // Create stops at 9x9. One more than the largest blueprint, to test what doesn't fit on it
        net.minecraft.world.item.crafting.ShapedRecipePattern.setCraftingSize(10, 10);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> clientTicks++);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> serverTicks++);
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> {
            // Shown the first time a game folder is used
            if (event.getScreen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.tell(() -> mc.setScreen(new TitleScreen()));
            }
            if (event.getScreen() instanceof TitleScreen && !started) {
                started = true;
                Thread thread = new Thread(this::runAndQuit, "autotest");
                thread.setDaemon(true);
                thread.start();
            }
        });
    }

    /** The developer game loads every mod's game tests, and some in the modpack need mods it does not have. */
    private static void skipGameTests() {
        try {
            var done = net.neoforged.neoforge.gametest.GameTestHooks.class.getDeclaredField("registeredGametests");
            done.setAccessible(true);
            done.setBoolean(null, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void runAndQuit() {
        try {
            run();
        } catch (Throwable t) {
            failures++;
            LOG.error("AUTOTEST crashed", t);
        }
        LOG.info("AUTOTEST finished with {} failure(s)", failures);
        sleep(500); // The last screenshot is still being written
        client(() -> mc.stop());
    }

    private void run() {
        viewer = RecipeViewer.installed();
        // Opening a world while resources are still loading would hang the game
        sleep(500);
        waitFor("the title screen", () -> fromClient(() -> mc.getOverlay() == null));
        client(() -> {
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.createWorldOpenFlows().createFreshLevel(WORLD,
                    new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(),
                            WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                    new TitleScreen());
        });
        waitForWorld();
        for (String rule : List.of("doDaylightCycle false", "doMobSpawning false", "doTileDrops false",
                "doImmediateRespawn true", "keepInventory true")) {
            command("gamerule " + rule);
        }
        // The new world is made over the previous run's folder. Entities from that run can still be in it, and the player can
        // still be burning from the Nether.
        server(net.minecraft.world.entity.Entity::clearFire);
        command("kill @e[type=!player]");
        command("kill @e[type=item]");
        // Five columns that are not connected to each other
        command("fill -2 -60 0 2 -56 0 create:mechanical_crafter[facing=south]");

        String only = System.getProperty("devtest.part", "all");
        switch (only) {
            case "all" -> List.of("recipes", "pin", "board", "walls", "hang", "persistence").forEach(this::play);
            default -> play(only);
        }
    }

    private void play(String part) {
        long start = System.currentTimeMillis();
        command("gamemode survival");
        command("time set noon");
        switch (part) {
            case "recipes" -> recipes();
            case "pin" -> pin();
            case "board" -> board();
            case "walls" -> walls();
            case "hang" -> hang();
            case "persistence" -> persistence();
            case "viewers" -> viewers();
            case "pack" -> pack();
            case "photos" -> photos();
            default -> throw new IllegalArgumentException("No such part: " + part);
        }
        LOG.info("AUTOTEST part {} took {} s", part, (System.currentTimeMillis() - start) / 1000);
    }

    // --- parts

    private void recipes() {
        check("recipes: 3x3 is made from a crafting blueprint and a sign", fromServer(player -> isMade(player,
                CraftingInput.of(2, 1, List.of(stack("create:crafting_blueprint", 1), new ItemStack(Items.BIRCH_SIGN))),
                BlueprintSize.THREE, true)));
        String[] metals = {"minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:diamond"};
        for (int i = 0; i < metals.length; i++) {
            BlueprintSize before = BlueprintSize.values()[i];
            BlueprintSize after = BlueprintSize.values()[i + 1];
            ItemStack corner = stack(metals[i], 1);
            ItemStack none = ItemStack.EMPTY;
            check("recipes: " + after.label() + " is made from " + before.label() + " and 4 " + metals[i]
                    + ", but not in crafters", fromServer(player -> isMade(player, CraftingInput.of(3, 3,
                            List.of(corner, none, corner, none, blueprint(before), none, corner, none, corner)), after, false)));
        }
    }

    private static boolean isMade(ServerPlayer player, CraftingInput input, BlueprintSize size, boolean allowedInCrafters) {
        return player.server.getRecipeManager()
                .getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, player.level())
                .filter(r -> r.value().assemble(input, player.registryAccess()).is(MechanicalCrafterPreview.blueprint(size)))
                .filter(r -> allowedInCrafters
                        || !com.simibubi.create.content.kinetics.crafter.RecipeGridHandler.isRecipeAllowed(r, input))
                .isPresent();
    }

    /** Pinning by really clicking the button in the recipe viewer. */
    private void pin() {
        setPinned(null);
        pin("create:mechanical_crafting", GENERATOR, "02_pin");
        check("pin: clicking the button pins the recipe", GENERATOR.equals(pinned()));
        pin("create:automatic_shaped", PISTON, "03_pin_automatic_shaped");
        check("pin: shaped crafting can be pinned, and replaces the first", PISTON.equals(pinned()));
        pin("create:mechanical_crafting", GIANT_WHEEL, "04_pin_9x9");
        check("pin: a 9x9 recipe can be pinned", GIANT_WHEEL.equals(pinned()));
        pin("create:mechanical_crafting", "mechanical_crafter_preview_devtest:ten", "05_pin_too_large");
        check("pin: a recipe over 9x9 can't be pinned", GIANT_WHEEL.equals(pinned()));
        pin("create:mechanical_crafting", GIANT_WHEEL, "05_pin_already_pinned");
        check("pin: clicking the button again unpins", pinned() == null);
        closeScreens();
        stand(0.5, 3.0);
        carry(blueprint(), ItemStack.EMPTY);
        click();
        check("pin: with nothing pinned, a crafter says to pin one in " + viewer.name() + " (" + message() + ")",
                message().contains("recipe in " + viewer.name() + " first"));
        String tooltip = fromClient(() -> blueprint().getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level),
                mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).get(1).getString());
        check("pin: the item says to pin in " + viewer.name() + " (" + tooltip + ")", tooltip.endsWith("in " + viewer.name()));
    }

    /** What the blueprint says with the recipe viewers of this game, which may not be able to pin anything. */
    private void viewers() {
        String installed = System.getProperty("devtest.viewers");
        PinSupport expected = switch (installed) {
            case "none" -> PinSupport.NO_VIEWER;
            case "emi" -> PinSupport.EMI_ALONE;
            case "oldjei" -> PinSupport.OLD_JEI;
            default -> PinSupport.READY;
        };
        setPinned(null);
        check("viewers: " + installed + " is " + expected, fromClient(() -> PinSupport.current() == expected));
        for (boolean shift : new boolean[] {false, true}) {
            var lines = fromClient(() -> PinSupport.tooltip(shift));
            boolean red = lines.get(0).getStyle().getColor() != null
                    && lines.get(0).getStyle().getColor().getValue() == net.minecraft.ChatFormatting.RED.getColor();
            String text = String.join(" | ", lines.stream().map(line -> line.getString()).toList());
            check("viewers: tooltip, shift " + shift + " (" + text + ")", red == (expected != PinSupport.READY)
                    && text.contains("TMRV") == (expected == PinSupport.NO_VIEWER || expected == PinSupport.EMI_ALONE
                            || shift && red) && !text.contains("mechanical_crafter_preview"));
            client(() -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.empty()) {
                @Override
                public boolean isPauseScreen() {
                    return false;
                }

                @Override
                public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float delta) {
                    graphics.renderComponentTooltip(font, lines, 60, 60);
                }
            }));
            ticks(3);
            shot("50_" + installed + (shift ? "_tooltip_shift" : "_tooltip"));
            closeScreens();
        }
        stand(0.5, 3.0);
        carry(blueprint(), blueprint(BlueprintSize.THREE));
        click();
        check("viewers: clicking a crafter (" + message() + ")", message().equals(fromClient(() -> PinSupport.message().getString()))
                && message().contains(expected == PinSupport.READY ? "recipe in " + viewer.name() : "to pin recipes"));
        stand(0.5, 5.5);
        raise(true);
        shot("51_" + installed + "_board");
        raise(false);
        if (expected == PinSupport.READY) {
            pin();
        }
    }

    /** What the board looks like, and clicks that must be left to Create. */
    private void board() {
        setPinned(null);
        stand(0.5, 5.5);
        carry(ItemStack.EMPTY, blueprint());
        ticks(12);
        shot("01_blank");

        // Walking speed, at rest and raised
        setPinned(GENERATOR);
        stand(-20.5, 20.5);
        settle();
        client(() -> mc.options.keyUp.setDown(true));
        ticks(15);
        double normal = fromClient(() -> mc.player.getDeltaMovement().horizontalDistance());
        raise(true);
        double raised = fromClient(() -> mc.player.getDeltaMovement().horizontalDistance());
        client(() -> mc.options.keyUp.setDown(false));
        check("board: holding right-click raises it, without blocking",
                fromClient(() -> mc.player.isUsingItem() && !mc.player.isBlocking()));
        check("board: raised does not slow you down (" + normal + " vs " + raised + ")",
                normal > 0.05 && raised > normal * 0.95);
        raise(false);
        check("board: releasing right-click lowers it", fromClient(() -> !mc.player.isUsingItem()));

        // Right-clicking a crafter with nothing pinned leaves everything to Create
        setPinned(null);
        stand(0.5, 3.0);
        raise(true);
        check("board: blueprint in the offhand does nothing to a crafter", crafterItem().isEmpty()
                && fromClient(() -> isBlueprint(mc.player.getOffhandItem()) && !mc.player.isUsingItem()));
        raise(false);
        carry(new ItemStack(Items.IRON_INGOT, 5), blueprint());
        click();
        check("board: item in main hand still goes into the crafter", crafterItem().is(Items.IRON_INGOT));
        carry(ItemStack.EMPTY, blueprint());
        click();
        check("board: empty hand still takes the item out, blueprint does not go in", crafterItem().isEmpty());
        carry(blueprint(), ItemStack.EMPTY);
        click();
        check("board: blueprint in the main hand stays there and says to pin a recipe (" + message() + ")",
                crafterItem().isEmpty() && message().contains("Pin a Mechanical Crafter recipe")
                        && fromClient(() -> isBlueprint(mc.player.getMainHandItem())));
        setPinned(GENERATOR);
        click();
        check("board: too few connected crafters is explained (" + message() + ")", message().contains("does not fit"));

        // Every size raised, with a recipe that needs it. Seen from outside with the largest one.
        stand(0.5, 5.5);
        BlueprintSize[] sizes = BlueprintSize.values();
        for (int i = 0; i < sizes.length; i++) {
            setPinned(SIZE_RECIPES[i]);
            carry(ItemStack.EMPTY, blueprint(sizes[i]));
            raise(true);
            shot("06_raised_" + sizes[i].label());
            raise(false);
        }
        client(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        raise(true);
        shot("07_third_person_front_raised");
        raise(false);
        client(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        ticks(12);
        shot("08_third_person_back");
        client(() -> mc.options.setCameraType(CameraType.FIRST_PERSON));

        // Long name and tags
        setPinned(PLANKS_EVEN);
        carry(ItemStack.EMPTY, blueprint());
        raise(true);
        shot("09_tags_long_name");
        ticks(22);
        shot("10_tags_next_option");
        server(player -> player.getInventory().add(new ItemStack(Items.CHERRY_PLANKS)));
        settle();
        shot("11_tags_carrying_cherry_planks");
        raise(false);

        // Both hands, night
        setPinned(GENERATOR);
        carry(blueprint(), blueprint());
        ticks(12);
        shot("12_both_hands");
        command("time set midnight");
        raise(true);
        shot("13_night_main_hand_raised");
        raise(false);
        command("time set noon");

        // As an item
        carry(blueprint(sizes[0]), blueprint(sizes[1]));
        server(player -> {
            player.getInventory().setItem(1, blueprint(sizes[2]));
            player.getInventory().setItem(2, blueprint(sizes[3]));
        });
        settle();
        client(() -> mc.setScreen(new InventoryScreen(mc.player)));
        ticks(5);
        shot("14_inventory");
        closeScreens();
        command("summon item ~ ~ ~-2 {Item:{id:\"mechanical_crafter_preview:mechanical_crafter_blueprint\"},PickupDelay:32767,NoGravity:1b}");
        command("setblock 1 -60 3 minecraft:stone");
        command("summon item_frame 1 -60 4 {Facing:3b,Item:{id:\"mechanical_crafter_preview:mechanical_crafter_blueprint\"}}");
        client(() -> mc.player.setXRot(35));
        ticks(10);
        shot("15_dropped_and_item_frame");
        command("setblock 1 -60 3 minecraft:air");
        command("kill @e[type=item_frame]");
    }

    /** Filling and covering crafters. */
    private void walls() {
        // Every size on a wall of its own size, each facing another way. With power it starts by itself once it is covered.
        BlueprintSize[] sizes = BlueprintSize.values();
        Direction[] facings = {Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST};
        for (int i = 0; i < sizes.length; i++) {
            BlueprintSize size = sizes[i];
            String recipe = SIZE_RECIPES[i];
            String name = "walls: " + size.label() + " facing " + facings[i];
            command("gamemode creative");
            setPinned(recipe);
            buildWall(size.cells, facings[i]);
            if (i > 0) {
                carry(blueprint(sizes[i - 1]), ItemStack.EMPTY);
                click();
                check(name + ", " + sizes[i - 1].label() + " is too small (" + message() + ")",
                        message().contains("needs a " + size.label() + " blueprint") && items() == 0);
            }
            // With one in each hand, the larger one counts. Creative mode needs one cover and no items.
            carry(blueprint(sizes[Math.max(i - 1, 0)]), blueprint(size));
            give(SLOT_COVER, 1);
            power();
            waitForNextClick();
            command("tick freeze"); // Or it would be crafting before anyone can look
            click();
            String covers = covers();
            check(name + " is filled and covered (" + wall() + " " + covers + ")", isShown(recipe, size, true));
            check(name + ", creative doesn't use up the cover", count(SLOT_COVER) == 1);
            shot("20_filled_" + size.label());
            String result = fromServer(player -> BuiltInRegistries.ITEM.getKey(recipe(player, recipe)
                    .getResultItem(player.registryAccess()).getItem()).toString());
            check(name + " makes " + result + " without redstone, and stays covered",
                    crafted(result) && covers().equals(covers));
        }

        // Without covers it takes redstone. Four columns can't be centred on five, so they go left.
        setPinned(PLANKS_EVEN);
        buildWall(5, Direction.SOUTH);
        carry(blueprint(), ItemStack.EMPTY);
        give("minecraft:oak_planks", 4, "minecraft:white_wool", 2);
        click();
        check("walls: even recipe is at the bottom, left, without covers (" + wall() + ")",
                wall().equals("...../...../...../OWWO./SOOC.") && covers().equals(EMPTY_WALL));
        power();
        waitForNextClick();
        redstone();
        waitTicks(0, 3);
        command("tick freeze");
        click();
        check("walls: running crafters are left alone (" + message() + ")", message().contains("still working"));
        check("walls: redstone starts it", crafted("minecraft:polished_blackstone_brick_stairs"));

        // Larger than the blueprint: no new covers, and a place without covers is better
        setPinned(PISTON);
        buildWall(5, Direction.SOUTH);
        cover(1, 4);
        carry(blueprint(BlueprintSize.THREE), ItemStack.EMPTY);
        give(SLOT_COVER, 1);
        click();
        check("walls: 3x3 on a 5x5 wall goes beside the cover and adds none (" + wall() + " " + covers() + ")",
                wall().equals("...../...../..OOO/..CIC/..CRC") && covers().equals("...../...../...../...../.#..."));

        // Survival: an item and some covers missing, then the rest
        command("gamemode survival");
        buildWall(5, Direction.SOUTH);
        carry(blueprint(), ItemStack.EMPTY);
        give(SLOT_COVER, 10, "minecraft:cherry_planks", 3, "minecraft:cobblestone", 4, "minecraft:redstone", 1);
        click();
        check("walls: a missing item's crafter is not covered (" + wall() + " " + covers() + ")",
                message().contains("1x Iron Ingot") && wall().equals("...../...../.CCC./.C.C./.CRC.")
                        && covers().chars().filter(c -> c == '#').count() == 10 && covers().charAt(20) == '.'
                        && count(SLOT_COVER) == 0);
        give(SLOT_COVER, 10, "minecraft:iron_ingot", 1);
        click();
        check("walls: the next click adds the rest, at the bottom, centred (" + wall() + " " + covers() + ")",
                wall().equals("...../...../.CCC./.CIC./.CRC.") && covers().equals("#####/#####/#...#/#...#/#...#")
                        && count(SLOT_COVER) == 4);
        click();
        check("walls: already filled is explained (" + message() + ")", message().contains("already in the crafters"));
        setPinned(GENERATOR);
        click();
        check("walls: other items in the way are explained (" + message() + ")",
                message().contains("in the way") && wall().equals("...../...../.CCC./.CIC./.CRC."));

        // Six covers in the way of a recipe that leaves four crafters empty. One brass ingot and the precision mechanism
        // are missing, and there is an unrelated tool in the hand.
        buildWall(5, Direction.SOUTH);
        for (int[] inTheWay : new int[][] {{1, 0}, {2, 0}, {3, 0}, {1, 1}, {2, 1}, {2, 3}}) {
            cover(inTheWay[0], inTheWay[1]);
        }
        carry(new ItemStack(Items.IRON_PICKAXE), blueprint());
        give("create:brass_ingot", 5, "create:electron_tube", 1, "create:brass_casing", 5, "minecraft:packed_ice", 1,
                "create:fluid_pipe", 2, "create:mechanical_drill", 1, "minecraft:magma_block", 1, "create:cogwheel", 2,
                "create:large_cogwheel", 1);
        click();
        String missing = message();
        check("walls: names what is missing and puts in the rest (" + missing + ")", missing.contains("1x Brass Ingot")
                && missing.contains("1x Precision Mechanism") && items() == 19);
        check("walls: covers in the way move to unused crafters, the others to the inventory (" + covers() + ")",
                covers().equals(GENERATOR_COVERS) && count(SLOT_COVER) == 2);
        check("walls: leaves the tool in the hand", fromClient(() -> mc.player.getMainHandItem().is(Items.IRON_PICKAXE)));
        shot("21_fill_missing");

        // Holding the button must not take anything back out
        carry(ItemStack.EMPTY, blueprint());
        give("create:brass_ingot", 1, "create:precision_mechanism", 3);
        clickAndHold();
        check("walls: holding the button counts as one click (" + wall() + ")", wall().equals(GENERATOR_WALL));
        check("walls: takes only what is needed",
                count("create:brass_ingot") == 0 && count("create:precision_mechanism") == 2);
    }

    /** Hanging the blueprint on a wall and taking it back: another size on every side of a block of stone. */
    private void hang() {
        setPinned(GENERATOR);
        command("fill 18 -60 -2 22 -56 2 minecraft:stone");
        ItemStack named = blueprint();
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("Marked"));
        carry(named, ItemStack.EMPTY);
        faceStone(Direction.SOUTH);
        raise(true);
        check("hang: plain right-click at a wall still raises the board",
                hung() == 0 && fromClient(() -> mc.player.isUsingItem()));
        raise(false);
        client(() -> mc.options.keyShift.setDown(true));
        ticks(3);
        clickAndHold();
        client(() -> mc.options.keyShift.setDown(false));
        ticks(3);
        check("hang: sneak and right-click hangs it, holding the button doesn't take it down", hung() == 1 && !carriesBlueprint());
        shot("30_hung_5x5");
        click();
        check("hang: right-click takes it back into the hand, name included", hung() == 0
                && fromServer(player -> player.getMainHandItem().getHoverName().getString().equals("Marked")));

        carry(blueprint(BlueprintSize.SEVEN), ItemStack.EMPTY);
        faceStone(Direction.EAST);
        sneakClick();
        carry(new ItemStack(Items.IRON_PICKAXE), ItemStack.EMPTY);
        boolean hungEast = hung() == 1;
        shot("31_hung_7x7");
        click();
        check("hang: goes to the inventory when the hand is full, as the same size",
                hungEast && hung() == 0 && count("mechanical_crafter_preview:mechanical_crafter_blueprint_7x7") == 1);

        carry(ItemStack.EMPTY, blueprint(BlueprintSize.THREE));
        faceStone(Direction.NORTH);
        sneakClick();
        check("hang: works from the offhand", hung() == 1 && !carriesBlueprint());
        server(player -> {
            for (int i = 0; i < 36; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.IRON_PICKAXE));
            }
        });
        click();
        check("hang: dropped when there is no space", hung() == 0 && !carriesBlueprint() && blueprintLyingAround());
        command("kill @e[type=item]");

        carry(blueprint(BlueprintSize.NINE), ItemStack.EMPTY);
        faceStone(Direction.WEST);
        sneakClick();
        boolean hungWest = hung() == 1;
        shot("32_hung_9x9");
        command("setblock 18 -59 0 minecraft:air");
        fastForward(10_000, () -> hung() == 0);
        check("hang: falls off when the wall is gone",
                hungWest && hung() == 0 && (blueprintLyingAround() || carriesBlueprint()));
        command("setblock 18 -59 0 minecraft:stone");
        command("kill @e[type=item]");

        carry(blueprint(), ItemStack.EMPTY);
        stand(0.5, 3.0);
        sneakClick();
        check("hang: not on a crafter", hung() == 0 && carriesBlueprint() && crafterItem().isEmpty());
    }

    /** What must survive death, changing dimension and relogging. */
    private void persistence() {
        command("fill 18 -60 -2 22 -56 2 minecraft:stone");
        command("time set midnight");
        setPinned(null);
        carry(blueprint(), ItemStack.EMPTY);
        faceStone(Direction.SOUTH);
        sneakClick();
        ticks(5);
        shot("40_hung_night_nothing_pinned");
        setPinned(GENERATOR);
        ticks(5);
        shot("41_hung_night");

        var before = fromClient(() -> mc.player);
        command("kill @s");
        waitFor("respawning", () -> fromClient(() -> mc.player != null && mc.player != before && mc.player.isAlive()
                && mc.screen == null));
        ticks(10);
        check("persistence: pin survives death", GENERATOR.equals(pinned()));
        command("execute in minecraft:the_nether run tp @s 0 100 0");
        waitForDimension(Level.NETHER);
        check("persistence: pin survives changing dimension", GENERATOR.equals(pinned()));
        command("execute in minecraft:overworld run tp @s 20.5 -60 5.5 180 0");
        waitForDimension(Level.OVERWORLD);

        client(() -> {
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
        });
        waitFor("leaving the world", () -> fromClient(() -> mc.getSingleplayerServer() == null));
        client(() -> mc.createWorldOpenFlows().openWorld(WORLD, () -> {}));
        waitForWorld();
        check("persistence: pin survives relogging", GENERATOR.equals(pinned()));
        check("persistence: still on the wall after relogging", hung() == 1);
    }

    /** Pictures for the mod's page, with real recipes from Create Cobblestone and Create: More Propulsion. */
    private void photos() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) -> event.setCanceled(true));
        client(() -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.getToasts().clear();
        });
        command("gamemode creative");
        command("time set 3000");
        setPinned("mechanical_crafter_preview_devtest:generator_photo");
        fillForPhoto(GENERATOR_WALL);
        raisedPhoto("photo_raised");

        // The largest blueprint, from far enough away to see the whole wall
        setPinned("morepropulsion:mechanical_crafting/monstrous_turbine");
        buildWall(9, Direction.SOUTH);
        command("fill 35 -60 -1 49 -50 -1 minecraft:spruce_planks");
        carry(blueprint(BlueprintSize.NINE), ItemStack.EMPTY);
        click();
        check("photos: 9x9 wall is filled (" + items() + " items)", items() == 57);
        command("tp @s 44.0 -60 12.0 180 0");
        sleep(1000);
        raise(true);
        sleep(1000);
        shot("photo_raised_9x9");
        raise(false);

        // For the logo: a made-up recipe with only vanilla items, in front of crafters and of vanilla blocks
        setPinned("mechanical_crafter_preview_devtest:vanilla_photo");
        fillForPhoto(".DND./DEGED/LGRGL/DEGED/.OOO.");
        raisedPhoto("photo_vanilla_recipe");
        command("fill 38 -60 0 46 -56 0 minecraft:air");
        command("fill 40 -60 0 44 -56 0 minecraft:crafting_table");
        command("kill @e[type=item]"); // Fell out of the crafters
        raisedPhoto("photo_vanilla_only");
        setPinned("mechanical_crafter_preview_devtest:generator_photo");

        // On a stone wall, seen from 30 degrees to the side
        command("fill 14 -60 0 26 -55 0 minecraft:stone");
        stand(20.5, 3.0);
        sleep(500);
        sneakClick();
        check("photos: blueprint hangs on the wall", hung() == 1);
        double distance = 1.6;
        double angle = Math.toRadians(30);
        command("tp @s " + (20.5 + distance * Math.sin(angle)) + " -60 " + (1 + distance * Math.cos(angle)) + " 150 4");
        client(() -> mc.options.hideGui = true);
        sleep(1500);
        shot("photo_hung_30_degrees");
        client(() -> mc.options.hideGui = false);
    }

    /** Crafters holding the pinned recipe, with a wooden wall behind them. */
    private void fillForPhoto(String expected) {
        buildWall(5, Direction.SOUTH);
        command("fill 36 -60 -1 48 -55 -1 minecraft:spruce_planks");
        carry(blueprint(), ItemStack.EMPTY);
        click();
        check("photos: crafters are filled (" + wall() + ")", wall().equals(expected));
    }

    private void raisedPhoto(String name) {
        // Out of reach, or the click would go to the crafter
        command("tp @s 42.5 -60 7.0 180 0");
        sleep(1000);
        raise(true);
        check("photos: blueprint is raised", fromClient(() -> mc.player.isUsingItem()));
        sleep(1000);
        shot(name);
        raise(false);
    }

    /** Run inside a copy of the modpack: its own recipes, one from each tab in JEI. */
    private void pack() {
        command("gamemode creative");
        pinAndFill("create:automatic_shaped", "kubejs:sophisticatedbackpacks/diamond_backpack", "p1_diamond_backpack");
        pinAndFill("create:mechanical_crafting", "kubejs:mechanical_crafting/custom/createsifter/sifter", "p2_sifter");

        // The backpack being upgraded must be the one the player carries
        setPinned("kubejs:sophisticatedbackpacks/gold_backpack");
        buildWall(5, Direction.SOUTH);
        power();
        carry(ItemStack.EMPTY, blueprint());
        server(player -> {
            ItemStack backpack = stack("sophisticatedbackpacks:iron_backpack", 1);
            backpack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Marked"));
            player.getInventory().setItem(9, backpack);
        });
        click();
        redstone();
        check("pack: gold backpack is crafted", crafted("sophisticatedbackpacks:gold_backpack"));
        check("pack: from the backpack the player carried", fromServer(player -> dropped(player)
                .anyMatch(item -> item.getHoverName().getString().equals("Marked"))));
        command("time set midnight");
        ticks(20);
        shot("p3_night");
        backpacks();
    }

    private void pinAndFill(String category, String recipe, String name) {
        buildWall(5, Direction.SOUTH);
        carry(ItemStack.EMPTY, blueprint());
        setPinned(null);
        pin(category, recipe, name + "_jei");
        check("pack: button pins " + recipe, recipe.equals(pinned()));
        closeScreens();
        command("tp @s 42.5 -60 7.5 180 0");
        raise(true);
        shot(name + "_raised");
        raise(false);
        command("tp @s 42.5 -60 3.0 180 0");
        click();
        check("pack: fills " + recipe + " (" + wall() + ")", isShown(recipe, BlueprintSize.FIVE, false) && items() > 0);
    }

    /** Items and slot covers from the backpack that Sophisticated Backpacks' own key would open. */
    private void backpacks() {
        String full = "...../...../.CCC./.CIC./.CRC.";
        String covered = "#####/#####/#...#/#...#/#...#";
        command("gamemode survival");
        buildWall(5, Direction.SOUTH);
        setPinned("minecraft:piston");
        carry(blueprint(), ItemStack.EMPTY);
        give("minecraft:cherry_planks", 2);
        server(player -> {
            player.getInventory().setItem(9, backpack("minecraft:cherry_planks", 5, "minecraft:cobblestone", 9,
                    "minecraft:iron_ingot", 2, "minecraft:redstone", 1, SLOT_COVER, 20));
            player.getInventory().setItem(10, backpack("minecraft:cherry_planks", 5));
        });
        click();
        check("backpack: fills in items and covers (" + wall() + " " + covers() + ")",
                wall().equals(full) && covers().equals(covered));
        check("backpack: inventory first, then only what is needed", packed(9, "minecraft:cherry_planks") == 4
                && count("minecraft:cherry_planks") == 0 && packed(9, "minecraft:cobblestone") == 5
                && packed(9, "minecraft:iron_ingot") == 1 && packed(9, "minecraft:redstone") == 0
                && packed(9, SLOT_COVER) == 4 && packed(10, "minecraft:cherry_planks") == 5);

        // The second backpack has everything, but the first one is the active one
        buildWall(5, Direction.SOUTH);
        server(player -> {
            player.getInventory().setItem(9, backpack("minecraft:cobblestone", 4, "minecraft:iron_ingot", 1));
            player.getInventory().setItem(10, backpack("minecraft:cherry_planks", 5, "minecraft:redstone", 1));
        });
        click();
        String missing = message();
        check("backpack: only the active one is used (" + missing + ")", missing.contains("1x Redstone Dust")
                && missing.contains("3x ") && wall().equals("...../...../...../.CIC./.C.C.")
                && packed(10, "minecraft:cherry_planks") == 5 && packed(10, "minecraft:redstone") == 1);

        // Worn on the back, it comes before those in the inventory
        buildWall(5, Direction.SOUTH);
        carry(blueprint(), ItemStack.EMPTY);
        command("curios replace back 0 @s with sophisticatedbackpacks:backpack");
        settle();
        server(player -> {
            ItemStack worn = active(player);
            check("backpack: the worn one was equipped", !worn.isEmpty());
            fillBackpack(worn, "minecraft:cherry_planks", 3, "minecraft:cobblestone", 4, "minecraft:iron_ingot", 1,
                    "minecraft:redstone", 1);
            player.getInventory().setItem(9, backpack("minecraft:cherry_planks", 5, "minecraft:cobblestone", 9));
        });
        click();
        check("backpack: worn comes first (" + wall() + ")", wall().equals(full)
                && packed(9, "minecraft:cherry_planks") == 5 && packed(9, "minecraft:cobblestone") == 9);
        command("curios clear @s back");

        // Creative mode uses nothing up
        buildWall(5, Direction.SOUTH);
        command("gamemode creative");
        carry(blueprint(), ItemStack.EMPTY);
        server(player -> player.getInventory().setItem(9, backpack("minecraft:cherry_planks", 1, SLOT_COVER, 1)));
        click();
        check("backpack: creative uses nothing up (" + wall() + " " + covers() + ")", wall().equals(full)
                && covers().equals(covered) && packed(9, "minecraft:cherry_planks") == 1 && packed(9, SLOT_COVER) == 1);
        command("gamemode survival");

        // Upgrading a backpack with what is inside it
        String recipe = "kubejs:sophisticatedbackpacks/gold_backpack";
        buildWall(5, Direction.SOUTH);
        setPinned(recipe);
        carry(blueprint(), ItemStack.EMPTY);
        server(player -> {
            ItemStack iron = stack("sophisticatedbackpacks:iron_backpack", 1);
            var grid = CrafterGrid.of(recipe(player, recipe), BlueprintSize.FIVE, player.registryAccess()).orElseThrow();
            fillBackpack(iron, grid.slots().stream().filter(slot -> !slot.isEmpty() && !slot.test(iron))
                    .flatMap(slot -> java.util.stream.Stream.of(BuiltInRegistries.ITEM
                            .getKey(slot.getItems()[0].getItem()).toString(), 1)).toArray());
            player.getInventory().setItem(9, iron);
        });
        click();
        check("backpack: goes in after the items inside it (" + wall() + ", " + message() + ")", fromServer(player -> {
            var grid = CrafterGrid.of(recipe(player, recipe), BlueprintSize.FIVE, player.registryAccess()).orElseThrow();
            for (int i = 0; i < 25; i++) {
                ItemStack item = crafterAt(player, i);
                if (!grid.slots().get(i).test(item)) {
                    return false;
                }
                if (item.is(stack("sophisticatedbackpacks:iron_backpack", 1).getItem())) {
                    IItemHandler left = item.getCapability(Capabilities.ItemHandler.ITEM);
                    for (int slot = 0; slot < left.getSlots(); slot++) {
                        if (!left.getStackInSlot(slot).isEmpty()) {
                            return false;
                        }
                    }
                }
            }
            return player.getInventory().getItem(9).isEmpty();
        }));
    }

    private static ItemStack active(ServerPlayer player) {
        return net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider.get()
                .findBackpack(player, (backpack, handler, identifier, slot) -> true).orElse(ItemStack.EMPTY);
    }

    private static ItemStack backpack(Object... idsAndCounts) {
        ItemStack backpack = stack("sophisticatedbackpacks:backpack", 1);
        fillBackpack(backpack, idsAndCounts);
        return backpack;
    }

    @SuppressWarnings("unchecked")
    private static void fillBackpack(ItemStack backpack, Object... idsAndCounts) {
        // A backpack gets its id when it is first opened, and can't hold anything before that
        var id = (net.minecraft.core.component.DataComponentType<java.util.UUID>) BuiltInRegistries
                .DATA_COMPONENT_TYPE.get(ResourceLocation.parse("sophisticatedcore:storage_uuid"));
        backpack.set(id, java.util.UUID.randomUUID());
        IItemHandler contents = backpack.getCapability(Capabilities.ItemHandler.ITEM);
        for (int i = 0; i < idsAndCounts.length; i += 2) {
            ItemStack rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(contents,
                    stack((String) idsAndCounts[i], (int) idsAndCounts[i + 1]), false);
            if (!rest.isEmpty()) {
                throw new IllegalStateException("Does not fit in the backpack: " + rest);
            }
        }
    }

    /** How many of an item are in the backpack in that inventory slot. */
    private int packed(int inventorySlot, String id) {
        return fromServer(player -> {
            IItemHandler contents = player.getInventory().getItem(inventorySlot).getCapability(Capabilities.ItemHandler.ITEM);
            int count = 0;
            for (int slot = 0; slot < contents.getSlots(); slot++) {
                ItemStack item = contents.getStackInSlot(slot);
                count += item.is(stack(id, 1).getItem()) ? item.getCount() : 0;
            }
            return count;
        });
    }

    // --- crafter walls

    /**
     * A square wall at x 42 that is connected like in a real base: down every column, then along the bottom row. Clears
     * what was there, and puts the player in front of it.
     */
    private void buildWall(int cells, Direction facing) {
        wallCells = cells;
        wallFacing = facing;
        command("fill 36 -60 -6 48 -50 6 minecraft:air");
        command("kill @e[type=item]");
        String crafter = " create:mechanical_crafter[facing=" + facing.getName() + ",pointing=";
        command("fill " + at(wallPos(0, 0)) + " " + at(wallPos(cells - 1, cells - 2)) + crafter + "down]");
        command("fill " + at(wallPos(0, cells - 1)) + " " + at(wallPos(cells - 1, cells - 1)) + crafter + "right]");
        command("tp @s " + (42.5 + 2.5 * facing.getStepX()) + " -60 " + (0.5 + 2.5 * facing.getStepZ()) + " "
                + facing.getOpposite().toYRot() + " 0");
    }

    /** Column and row as seen from the front, from the top left. */
    private BlockPos wallPos(int column, int row) {
        return new BlockPos(42, -61 + wallCells - row, 0).relative(wallFacing.getCounterClockWise(), column - wallCells / 2);
    }

    private static String at(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /** A motor behind a cogwheel, to the right of the wall. */
    private void power() {
        BlockPos cogwheel = wallPos(wallCells, wallCells - 3);
        command("setblock " + at(cogwheel.relative(wallFacing.getOpposite())) + " create:creative_motor[facing="
                + wallFacing.getName() + "]{ScrollValue:256}");
        command("setblock " + at(cogwheel) + " create:cogwheel[axis=" + wallFacing.getAxis().getName() + "]");
        waitFor("the crafters to turn", () -> fromServer(player -> cells().allMatch(i -> player.serverLevel()
                .getBlockEntity(wallPos(i)) instanceof KineticBlockEntity crafter && crafter.getSpeed() != 0)));
    }

    private void redstone() {
        command("setblock " + at(wallPos(wallCells / 2, wallCells - 3).relative(wallFacing.getOpposite()))
                + " minecraft:redstone_block");
    }

    private void cover(int column, int row) {
        command("data merge block " + at(wallPos(column, row)) + " {Cover:1b}");
    }

    private IntStream cells() {
        return IntStream.range(0, wallCells * wallCells);
    }

    private BlockPos wallPos(int cell) {
        return wallPos(cell % wallCells, cell / wallCells);
    }

    private ItemStack crafterAt(ServerPlayer player, int cell) {
        return player.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, wallPos(cell), null).getStackInSlot(0);
    }

    private boolean isCovered(ServerPlayer player, int cell) {
        return player.serverLevel().getBlockEntity(wallPos(cell)).saveWithoutMetadata(player.registryAccess()).getBoolean("Cover");
    }

    /** First letter of the item in each crafter (its id without namespace), row by row, a dot for empty ones. */
    private String wall() {
        return draw((player, cell) -> {
            ItemStack item = crafterAt(player, cell);
            return item.isEmpty() ? '.'
                    : Character.toUpperCase(BuiltInRegistries.ITEM.getKey(item.getItem()).getPath().charAt(0));
        });
    }

    /** The wall seen from the front, with # for crafters that have a slot cover. */
    private String covers() {
        return draw((player, cell) -> isCovered(player, cell) ? '#' : '.');
    }

    private String draw(java.util.function.BiFunction<ServerPlayer, Integer, Character> crafter) {
        return fromServer(player -> {
            StringBuilder rows = new StringBuilder();
            cells().forEach(i -> rows.append(i > 0 && i % wallCells == 0 ? "/" : "").append(crafter.apply(player, i)));
            return rows.toString();
        });
    }

    /** How many crafters have an item. */
    private int items() {
        return fromServer(player -> (int) cells().filter(i -> !crafterAt(player, i).isEmpty()).count());
    }

    private static Recipe<?> recipe(ServerPlayer player, String id) {
        return player.level().getRecipeManager().byKey(ResourceLocation.parse(id)).orElseThrow().value();
    }

    /** Whether every crafter has the item that the blueprint shows there, and maybe a cover where it shows none. */
    private boolean isShown(String recipe, BlueprintSize size, boolean covered) {
        return fromServer(player -> {
            var slots = CrafterGrid.of(recipe(player, recipe), size, player.registryAccess()).orElseThrow().slots();
            return cells().allMatch(i -> slots.get(i).test(crafterAt(player, i))
                    && isCovered(player, i) == (covered && slots.get(i).isEmpty()));
        });
    }

    /** Waits until the item lies around. The game may be frozen before. */
    private boolean crafted(String id) {
        return fastForward(10_000, () -> fromServer(player -> dropped(player).anyMatch(item -> item.is(stack(id, 1).getItem()))));
    }

    /** Items lying around, and those the player already picked up. */
    private static java.util.stream.Stream<ItemStack> dropped(ServerPlayer player) {
        return java.util.stream.Stream.concat(player.getInventory().items.stream(),
                player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        player.getBoundingBox().inflate(16)).stream().map(entity -> entity.getItem()));
    }

    /** Lets the server run at ten times its speed until something has happened. Returns whether it has. */
    private boolean fastForward(long timeout, BooleanSupplier until) {
        command("tick unfreeze");
        command("tick rate 200");
        boolean done = poll(timeout, until);
        command("tick rate 20");
        return done;
    }

    // --- hanging blueprints

    private void faceStone(Direction side) {
        command("tp @s " + (20.5 + 4.5 * side.getStepX()) + " -60 " + (0.5 + 4.5 * side.getStepZ()) + " "
                + side.getOpposite().toYRot() + " 0");
    }

    private int hung() {
        return fromServer(player -> player.serverLevel().getEntities(
                MechanicalCrafterPreview.HANGING_BLUEPRINT.get(), entity -> true).size());
    }

    private boolean carriesBlueprint() {
        return fromServer(player -> player.getInventory().contains(AutoTest::isBlueprint));
    }

    private boolean blueprintLyingAround() {
        return fromServer(player -> player.serverLevel().getEntities(net.minecraft.world.entity.EntityType.ITEM,
                entity -> isBlueprint(entity.getItem())).size() == 1);
    }

    // --- inventory and pin

    private void carry(ItemStack mainHand, ItemStack offhand) {
        server(player -> {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
            player.setItemInHand(InteractionHand.OFF_HAND, offhand);
        });
    }

    private void give(Object... idsAndCounts) {
        server(player -> {
            for (int i = 0; i < idsAndCounts.length; i += 2) {
                player.getInventory().add(stack((String) idsAndCounts[i], (int) idsAndCounts[i + 1]));
            }
        });
    }

    private int count(String id) {
        return fromServer(player -> player.getInventory().countItem(stack(id, 1).getItem()));
    }

    private static ItemStack stack(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
    }

    private static ItemStack blueprint() {
        return blueprint(BlueprintSize.FIVE);
    }

    private static ItemStack blueprint(BlueprintSize size) {
        return new ItemStack(MechanicalCrafterPreview.blueprint(size));
    }

    private static boolean isBlueprint(ItemStack stack) {
        return stack.getItem() instanceof BlueprintItem;
    }

    private void setPinned(String recipe) {
        server(player -> {
            if (recipe == null) {
                player.removeData(MechanicalCrafterPreview.PINNED_RECIPE);
            } else {
                player.setData(MechanicalCrafterPreview.PINNED_RECIPE, ResourceLocation.parse(recipe));
            }
        });
    }

    private String pinned() {
        return fromClient(() -> MechanicalCrafterPreview.pinnedRecipe(mc.player).map(ResourceLocation::toString).orElse(null));
    }

    // --- actions

    /** The text above the hotbar. */
    private String message() {
        return fromClient(() -> {
            try {
                var field = net.minecraft.client.gui.Gui.class.getDeclaredField("overlayMessageString");
                field.setAccessible(true);
                var text = (net.minecraft.network.chat.Component) field.get(mc.gui);
                return text == null ? "" : text.getString();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** Shows one recipe in the recipe viewer and clicks our button. */
    private void pin(String category, String recipe, String screenshot) {
        client(() -> viewer.show(ResourceLocation.parse(category), ResourceLocation.parse(recipe)));
        ticks(6);
        int[] mouse = fromClient(viewer::pinButton);
        // Hover it, so that the screenshot shows the tooltip
        client(() -> {
            double scale = mc.getWindow().getGuiScale();
            org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), mouse[0] * scale, mouse[1] * scale);
        });
        ticks(4);
        if (screenshot != null) {
            shot(screenshot);
        }
        client(() -> {
            mouseButton(mouse, 1);
            mouseButton(mouse, 0);
        });
        roundTrip();
    }

    /** Recipe viewers only see clicks that come in through Minecraft's mouse handler, like those of a real mouse. */
    private void mouseButton(int[] at, int action) {
        try {
            double scale = mc.getWindow().getGuiScale();
            for (int axis = 0; axis < 2; axis++) {
                var position = net.minecraft.client.MouseHandler.class.getDeclaredField(axis == 0 ? "xpos" : "ypos");
                position.setAccessible(true);
                position.setDouble(mc.mouseHandler, at[axis] * scale);
            }
            var press = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onPress", long.class, int.class, int.class, int.class);
            press.setAccessible(true);
            press.invoke(mc.mouseHandler, mc.getWindow().getWindow(), 0, action, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One right-click, once everything before it has reached the client. */
    private void click() {
        waitForNextClick();
        settle();
        client(() -> {
            mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
            KeyMapping.click(mc.options.keyUse.getKey());
        });
        roundTrip();
        lastClick = gameTime();
    }

    private void clickAndHold() {
        waitForNextClick();
        settle();
        client(() -> {
            KeyMapping.click(mc.options.keyUse.getKey());
            mc.options.keyUse.setDown(true);
        });
        ticks(16);
        client(() -> mc.options.keyUse.setDown(false));
        roundTrip();
        lastClick = gameTime();
    }

    private void sneakClick() {
        settle();
        client(() -> mc.options.keyShift.setDown(true));
        ticks(3);
        click();
        client(() -> mc.options.keyShift.setDown(false));
        ticks(3);
    }

    /** Not while the game is frozen: its time stands still then. */
    private void waitForNextClick() {
        waitFor("the next click", () -> Math.abs(gameTime() - lastClick) >= TICKS_BETWEEN_CLICKS);
    }

    private long gameTime() {
        return fromServer(player -> player.server.overworld().getGameTime());
    }

    /** Holds or releases right-click, and waits until the board has stopped moving. */
    private void raise(boolean down) {
        settle();
        client(() -> mc.options.keyUse.setDown(down));
        ticks(down ? 14 : 4);
    }

    private void stand(double x, double z) {
        command("tp @s " + x + " -60 " + z + " 180 0");
    }

    private void closeScreens() {
        client(() -> mc.setScreen(null));
        ticks(2);
    }

    /** What is in the single crafter that the player looks at from (0.5, 3). */
    private ItemStack crafterItem() {
        return fromServer(player -> player.serverLevel()
                .getCapability(Capabilities.ItemHandler.BLOCK, new BlockPos(0, -59, 0), null).getStackInSlot(0).copy());
    }

    // --- plumbing

    private void waitForWorld() {
        waitFor("the world to load", () -> fromClient(
                () -> mc.player != null && mc.level != null && mc.screen == null && viewer.isReady()));
        ticks(20);
        lastClick = 0;
    }

    private void waitForDimension(net.minecraft.resources.ResourceKey<Level> dimension) {
        waitFor(dimension.location().toString(), () -> fromClient(
                () -> mc.level != null && mc.level.dimension() == dimension && mc.player != null && mc.screen == null));
        ticks(10);
    }

    private static void waitFor(String what, BooleanSupplier condition) {
        if (!poll(400_000, condition)) {
            throw new IllegalStateException("Waited too long for " + what);
        }
    }

    private static boolean poll(long timeout, BooleanSupplier condition) {
        long limit = System.currentTimeMillis() + timeout;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > limit) {
                return false;
            }
            sleep(20);
        }
        return true;
    }

    /** Lets that many ticks pass on the client. */
    private void ticks(int count) {
        waitTicks(count, 0);
    }

    private void waitTicks(int client, int server) {
        int clientStart = clientTicks;
        int serverStart = serverTicks;
        waitFor("ticks", () -> clientTicks - clientStart >= client && serverTicks - serverStart >= server);
    }

    /** Lets the client find out about what the server did, before it acts on it or gets asked about it. */
    private void settle() {
        if (unsettled) {
            unsettled = false;
            waitTicks(0, 2);
            ticks(2);
        }
    }

    /** Lets the server react to what the client did, and the client hear about it. */
    private void roundTrip() {
        ticks(2);
        waitTicks(0, 2);
        ticks(2);
    }

    private void check(String what, boolean ok) {
        if (!ok) {
            failures++;
        }
        LOG.info("AUTOTEST {} {}", ok ? "PASS" : "FAIL", what);
    }

    private void shot(String name) {
        settle();
        ticks(2); // Or it would show the frame before
        client(() -> Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> {}));
    }

    private void command(String command) {
        server(player -> player.server.getCommands()
                .performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), command));
    }

    private void server(Consumer<ServerPlayer> action) {
        fromServer(player -> {
            action.accept(player);
            return null;
        });
        unsettled = true;
    }

    private <T> T fromServer(java.util.function.Function<ServerPlayer, T> action) {
        var server = mc.getSingleplayerServer();
        return server.submit(() -> action.apply(server.getPlayerList().getPlayers().getFirst())).join();
    }

    private void client(Runnable action) {
        mc.submit(action).join();
    }

    private <T> T fromClient(Supplier<T> action) {
        return mc.submit(action).join();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
