package com.vizpasjuste.mechanicalcrafterpreview.devtest;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintItem;
import com.vizpasjuste.mechanicalcrafterpreview.BlueprintSize;
import com.vizpasjuste.mechanicalcrafterpreview.MechanicalCrafterPreview;

import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Plays through the mod on its own, logs PASS/FAIL lines and saves screenshots. Started by the clientAutotest runs in
 * build.gradle, which each play one part: main, fill (filling crafters), hang (on walls),
 * sizes (every size of blueprint), pack (inside a copy of the modpack)
 * or photos (only takes pictures for the mod's page).
 */
@Mod(value = "mechanical_crafter_preview_devtest", dist = Dist.CLIENT)
public class AutoTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "autotest";
    private static final String CRUSHING_WHEEL = "create:mechanical_crafting/crushing_wheel";
    private static final String SLOT_COVER = "create:crafter_slot_cover";
    private static final String GENERATOR_WALL = ".BEB./BBBBB/PFMFM/BBPBB/.CLC.";
    private static final String EMPTY_WALL = "...../...../...../...../.....";
    /** Crafter wall: x -2..2, y -60..-56, facing the player, who stands south of it. */
    private static final BlockPos WALL_CENTER = new BlockPos(0, -58, 0);

    private final Minecraft mc = Minecraft.getInstance();
    private boolean started;
    private int failures;
    private Direction wallFacing = Direction.SOUTH;

    public AutoTest() {
        skipGameTests();
        // Create stops at 9x9. One more than the largest blueprint, to test what doesn't fit on it
        net.minecraft.world.item.crafting.ShapedRecipePattern.setCraftingSize(10, 10);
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
        client(() -> mc.stop());
    }

    private void run() throws Exception {
        // Opening a world while resources are still loading would hang the game
        do {
            sleep(3000);
        } while (fromClient(() -> mc.getOverlay() != null));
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
        // The new world is made over the previous run's folder, and entities from that run can still be in it
        String leftOver = fromServer(player -> {
            List<String> found = new java.util.ArrayList<>();
            player.serverLevel().getAllEntities().forEach(entity -> found.add(entity.toString()));
            return found.toString();
        });
        LOG.info("AUTOTEST left over from the previous run: {}", leftOver);
        command("kill @e[type=!player]");
        command("kill @e[type=item]");
        String part = System.getProperty("devtest.part", "main");
        if (!part.equals("main")) {
            command("gamerule doDaylightCycle false");
            command("time set noon");
            command("fill -2 -60 0 2 -56 0 create:mechanical_crafter[facing=south]");
            if (part.equals("pack")) {
                packRecipes();
            } else if (part.equals("photos")) {
                photos();
            } else if (part.equals("hang")) {
                hangOnWall();
            } else if (part.equals("sizes")) {
                sizes();
            } else {
                fillCrafters();
            }
            return;
        }
        command("gamerule doDaylightCycle false");
        command("gamerule doImmediateRespawn true");
        command("gamerule keepInventory true");
        command("time set noon");
        command("fill -2 -60 0 2 -56 0 create:mechanical_crafter[facing=south]");
        stand(0.5, 5.5);
        server(player -> player.setItemInHand(InteractionHand.OFF_HAND, blueprint()));
        sleep(1500);
        shot("01_blank_rest");

        // Pin by really clicking JEI's button
        pin("create:mechanical_crafting", "mechanical_crafter_preview_devtest:generator", "02_jei");
        check("clicking the button pins the recipe",
                "mechanical_crafter_preview_devtest:generator".equals(pinned()));
        shot("03_jei_pinned");
        closeScreens();
        shot("04_rest");
        raise(true);
        check("holding right-click raises the board", fromClient(() -> mc.player.isUsingItem()));
        check("raised board does not block", fromClient(() -> !mc.player.isBlocking()));
        shot("05_raised");
        raise(false);
        check("releasing right-click lowers the board", fromClient(() -> !mc.player.isUsingItem()));

        // Walking speed
        double normal = walkDistance();
        raise(true);
        double raised = walkDistance();
        raise(false);
        check("raised board does not slow you down (" + normal + " vs " + raised + ")",
                raised > normal * 0.95 && normal > 1);

        // Right-clicking a crafter with nothing pinned leaves everything to Create
        setPinned(null);
        stand(0.5, 3.0);
        sleep(500);
        raise(true);
        check("blueprint in offhand: crafter stays empty", crafterItem().isEmpty());
        check("blueprint in offhand: still in the offhand", fromClient(() -> isBlueprint(mc.player.getOffhandItem())));
        check("blueprint in offhand: board not raised by a crafter", fromClient(() -> !mc.player.isUsingItem()));
        raise(false);
        server(player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 5)));
        sleep(300);
        click();
        check("item in main hand still goes into the crafter", crafterItem().is(Items.IRON_INGOT));
        server(player -> player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        sleep(300);
        click();
        check("empty hand still takes the item out, blueprint does not go in", crafterItem().isEmpty());
        server(player -> {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, blueprint());
        });
        sleep(300);
        click();
        check("blueprint in main hand: crafter stays empty", crafterItem().isEmpty());
        check("blueprint in main hand: still in hand", fromClient(() -> isBlueprint(mc.player.getMainHandItem())));

        // Main hand, both hands, night
        setPinned("mechanical_crafter_preview_devtest:generator");
        stand(0.5, 5.5);
        sleep(800);
        shot("06_mainhand_rest");
        raise(true);
        shot("07_mainhand_raised");
        raise(false);
        server(player -> player.setItemInHand(InteractionHand.OFF_HAND, blueprint()));
        sleep(800);
        shot("08_both_hands");
        server(player -> player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        command("time set midnight");
        sleep(1500);
        shot("09_night_rest");
        raise(true);
        shot("10_night_raised");
        raise(false);
        command("time set noon");

        // Other shapes
        pin("create:mechanical_crafting", "mechanical_crafter_preview_devtest:planks_even", null);
        closeScreens();
        raise(true);
        shot("11_tags_4x2_long_name");
        sleep(1100);
        shot("12_tags_next_option");
        raise(false);
        server(player -> player.getInventory().add(new ItemStack(Items.CHERRY_PLANKS)));
        sleep(500);
        raise(true);
        shot("13_tags_carrying_cherry_planks");
        raise(false);
        pin("create:mechanical_crafting", CRUSHING_WHEEL, null);
        check("pinning another recipe replaces the first", CRUSHING_WHEEL.equals(pinned()));
        pin("create:mechanical_crafting", "mechanical_crafter_preview_devtest:ten", "14_jei_too_large");
        check("a recipe over 9x9 can't be pinned", CRUSHING_WHEEL.equals(pinned()));
        pin("create:automatic_shaped", "minecraft:piston", "15_jei_automatic_shaped");
        check("shaped crafting in crafters can be pinned", "minecraft:piston".equals(pinned()));
        closeScreens();
        raise(true);
        shot("16_piston_3x3_bottom");
        raise(false);
        pin("create:mechanical_crafting", CRUSHING_WHEEL, null);
        closeScreens();
        raise(true);
        shot("17_crushing_wheel");
        raise(false);

        // Seen from outside
        client(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        sleep(500);
        shot("18_third_person_front");
        raise(true);
        shot("19_third_person_front_raised");
        raise(false);
        client(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        sleep(500);
        shot("20_third_person_back");
        client(() -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        server(player -> player.getInventory().add(blueprint()));
        sleep(500);
        client(() -> mc.setScreen(new InventoryScreen(mc.player)));
        sleep(800);
        shot("21_inventory");
        closeScreens();
        command("summon item ~ ~ ~-2 {Item:{id:\"mechanical_crafter_preview:mechanical_crafter_blueprint\"},PickupDelay:32767,NoGravity:1b}");
        command("setblock 1 -60 3 minecraft:stone");
        command("summon item_frame 1 -60 4 {Facing:3b,Item:{id:\"mechanical_crafter_preview:mechanical_crafter_blueprint\"}}");
        client(() -> mc.player.setXRot(35));
        sleep(1000);
        shot("22_dropped_and_item_frame");

        // Pins must survive death, dimension changes and relogging
        command("kill @s");
        sleep(3000);
        check("pin survives death", CRUSHING_WHEEL.equals(pinned()));
        command("execute in minecraft:the_nether run tp @s 0 100 0");
        sleep(4000);
        check("pin survives changing dimension", CRUSHING_WHEEL.equals(pinned()));
        command("execute in minecraft:overworld run tp @s 0.5 -60 5.5 180 0");
        sleep(3000);
        relog();
        check("pin survives relogging", CRUSHING_WHEEL.equals(pinned()));

        pin("create:mechanical_crafting", CRUSHING_WHEEL, null);
        check("clicking the button again unpins", pinned() == null);

        // Crafting recipe
        check("craftable from a crafting blueprint and a sign", fromServer(player -> {
            var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(
                    new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM
                            .get(ResourceLocation.parse("create:crafting_blueprint"))),
                    new ItemStack(Items.BIRCH_SIGN)));
            return player.server.getRecipeManager()
                    .getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, player.level())
                    .map(r -> r.value().assemble(input, player.registryAccess()).is(MechanicalCrafterPreview.blueprint(BlueprintSize.THREE)))
                    .orElse(false);
        }));
    }

    // --- actions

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
        sizedWall(9);
        command("fill 57 -60 -1 71 -50 -1 minecraft:spruce_planks");
        carry(blueprint(BlueprintSize.NINE), ItemStack.EMPTY);
        click();
        check("photos: 9x9 wall is filled (" + sizedItems(9) + " items)", sizedItems(9) == 57);
        command("tp @s 66.0 -60 12.0 180 0");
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
        connectedWall();
        command("fill 36 -60 -1 48 -55 -1 minecraft:spruce_planks");
        faceWall();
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

    /** Hanging the blueprint on a wall and taking it back. */
    private void hangOnWall() {
        setPinned("mechanical_crafter_preview_devtest:generator");
        command("fill 18 -60 0 22 -56 0 minecraft:stone");
        ItemStack named = blueprint();
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("Marked"));
        carry(named, ItemStack.EMPTY);
        stand(20.5, 3.0);
        sleep(500);
        raise(true);
        check("hang: plain right-click at a wall still raises the board",
                hung() == 0 && fromClient(() -> mc.player.isUsingItem()));
        raise(false);

        // Holding the button must not take it down again
        client(() -> mc.options.keyShift.setDown(true));
        sleep(300);
        client(() -> net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()));
        raise(true);
        sleep(800);
        check("hang: sneak and right-click hangs it", hung() == 1 && !carriesBlueprint());
        raise(false);
        client(() -> mc.options.keyShift.setDown(false));
        sleep(500);
        shot("25_hung");
        click();
        check("hang: right-click takes it back into the hand, name included", hung() == 0
                && fromServer(player -> player.getMainHandItem().getHoverName().getString().equals("Marked")));

        // Hand full, then no space at all
        sneakClick();
        carry(new ItemStack(Items.IRON_PICKAXE), ItemStack.EMPTY);
        click();
        check("hang: goes to the inventory when the hand is full", hung() == 0 && carriesBlueprint());
        carry(ItemStack.EMPTY, blueprint());
        sneakClick();
        check("hang: works from the offhand", hung() == 1 && !carriesBlueprint());
        server(player -> {
            for (int i = 0; i < 36; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.IRON_PICKAXE));
            }
        });
        sleep(300);
        click();
        check("hang: dropped when there is no space (" + hung() + " hung, " + (carriesBlueprint() ? "" : "not ")
                + "carried, dropped: " + fromServer(player -> player.serverLevel().getEntities(
                        net.minecraft.world.entity.EntityType.ITEM, entity -> true).toString()) + ")",
                hung() == 0 && !carriesBlueprint() && blueprintLyingAround());
        command("kill @e[type=item]");

        carry(blueprint(), ItemStack.EMPTY);
        sneakClick();
        check("hang: on the wall before it is removed", hung() == 1);
        command("setblock 20 -59 0 minecraft:air");
        sleep(6000);
        check("hang: falls off when the wall is gone", hung() == 0 && (blueprintLyingAround() || carriesBlueprint()));
        command("setblock 20 -59 0 minecraft:stone");
        command("kill @e[type=item]");

        carry(blueprint(), ItemStack.EMPTY);
        stand(0.5, 3.0);
        sleep(500);
        sneakClick();
        check("hang: not on a crafter", hung() == 0 && carriesBlueprint() && crafterItem().isEmpty());

        command("fill 28 -60 -2 32 -56 2 minecraft:stone");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            carry(blueprint(), ItemStack.EMPTY);
            command("tp @s " + (30.5 + 4.5 * facing.getStepX()) + " -60 " + (0.5 + 4.5 * facing.getStepZ()) + " "
                    + facing.getOpposite().toYRot() + " 0");
            sleep(500);
            sneakClick();
            check("hang: on a wall facing " + facing, hung() == 1);
            shot("26_hung_" + facing);
            click();
        }

        carry(blueprint(), ItemStack.EMPTY);
        command("time set midnight");
        stand(20.5, 3.0);
        sleep(500);
        sneakClick();
        sleep(1000);
        shot("27_hung_night");
        setPinned(null);
        shot("28_hung_nothing_pinned");
        relog();
        check("hang: still on the wall after relogging", hung() == 1);
    }

    /** Every blueprint: making it, what it shows, and filling a wall of its size. */
    private void sizes() {
        String[] recipes = {"minecraft:piston", "mechanical_crafter_preview_devtest:generator",
                "mechanical_crafter_preview_devtest:large_generator", "mechanical_crafter_preview_devtest:giant_wheel"};
        BlueprintSize[] sizes = BlueprintSize.values();
        String[] metals = {"minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:diamond"};
        for (int i = 0; i < metals.length; i++) {
            ItemStack corner = stack(metals[i], 1);
            ItemStack none = ItemStack.EMPTY;
            ItemStack before = blueprint(sizes[i]);
            BlueprintSize after = sizes[i + 1];
            check("sizes: " + after.label() + " is made from " + sizes[i].label() + " and 4 " + metals[i]
                    + ", but not in crafters", fromServer(player -> {
                var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3,
                        List.of(corner, none, corner, none, before, none, corner, none, corner));
                return player.server.getRecipeManager()
                        .getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, player.level())
                        .filter(r -> r.value().assemble(input, player.registryAccess()).is(MechanicalCrafterPreview.blueprint(after)))
                        .filter(r -> !com.simibubi.create.content.kinetics.crafter.RecipeGridHandler.isRecipeAllowed(r, input))
                        .isPresent();
            }));
        }

        carry(blueprint(sizes[0]), blueprint(sizes[1]));
        server(player -> {
            player.getInventory().setItem(1, blueprint(sizes[2]));
            player.getInventory().setItem(2, blueprint(sizes[3]));
        });
        client(() -> mc.setScreen(new InventoryScreen(mc.player)));
        sleep(800);
        shot("30_inventory");
        closeScreens();

        for (int i = 0; i < sizes.length; i++) {
            BlueprintSize size = sizes[i];
            stand(0.5, 5.5);
            if (i > 1) {
                setPinned(null);
                pin("create:mechanical_crafting", recipes[i], "31_jei_" + size.label());
                check("sizes: the button pins a " + size.label() + " recipe", recipes[i].equals(pinned()));
                closeScreens();
            } else {
                setPinned(recipes[i]);
            }
            carry(ItemStack.EMPTY, blueprint(size));
            sleep(800);
            shot("32_rest_" + size.label());
            raise(true);
            shot("33_raised_" + size.label());
            raise(false);

            // The next smaller blueprint says so, and leaves the crafters alone
            sizedWall(size.cells);
            if (i > 0) {
                carry(blueprint(sizes[i - 1]), ItemStack.EMPTY);
                click();
                check("sizes: " + sizes[i - 1].label() + " is too small (" + message() + ")",
                        message().contains("needs a " + size.label() + " blueprint") && sizedItems(size.cells) == 0);
                command("tp @s ~ ~ 7.5");
                raise(true);
                shot("34_too_small_" + sizes[i - 1].label());
                raise(false);
                command("tp @s ~ ~ 3.0");
            }

            // With one in each hand, the larger one counts. Creative mode needs one cover.
            command("gamemode creative");
            carry(blueprint(sizes[Math.max(i - 1, 0)]), blueprint(size));
            give(SLOT_COVER, 1);
            click();
            sleep(500);
            check("sizes: " + size.label() + " wall is filled and covered (" + message() + ")", isShown(recipes[i], size));
            shot("35_filled_" + size.label());
            String result = fromServer(player -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(player.level()
                    .getRecipeManager().byKey(ResourceLocation.parse(recipes[pinIndex(recipes, player)])).orElseThrow().value()
                    .getResultItem(player.registryAccess()).getItem()).toString());
            command("setblock " + (60 + size.cells) + " -58 -1 create:creative_motor[facing=south]{ScrollValue:256}");
            command("setblock " + (60 + size.cells) + " -58 0 create:cogwheel[axis=z]");
            sleep(1500);
            command("setblock 60 -58 -1 minecraft:redstone_block");
            check("sizes: " + size.label() + " wall makes " + result, crafted(result));
            command("gamemode survival");
        }

        // A wall larger than the blueprint gets the items, but no covers
        sizedWall(5);
        setPinned(recipes[0]);
        carry(blueprint(BlueprintSize.THREE), ItemStack.EMPTY);
        give(SLOT_COVER, 20, "minecraft:oak_planks", 3, "minecraft:cobblestone", 4, "minecraft:iron_ingot", 1, "minecraft:redstone", 1);
        click();
        check("sizes: 3x3 on a 5x5 wall fills in without covers", sizedItems(5) == 9 && count(SLOT_COVER) == 20);

        // On a wall, and seen by others
        command("fill 18 -60 0 22 -56 0 minecraft:stone");
        setPinned(recipes[3]);
        stand(20.5, 3.0);
        for (BlueprintSize size : List.of(BlueprintSize.SEVEN, BlueprintSize.NINE)) {
            carry(blueprint(size), ItemStack.EMPTY);
            sneakClick();
            sleep(500);
            shot("36_hung_" + size.label());
            click();
            check("sizes: " + size.label() + " comes back off the wall as itself", hung() == 0
                    && fromServer(player -> player.getMainHandItem().is(MechanicalCrafterPreview.blueprint(size))));
        }
        client(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        sleep(500);
        shot("37_third_person_9x9");
        client(() -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private static int pinIndex(String[] recipes, ServerPlayer player) {
        return List.of(recipes).indexOf(MechanicalCrafterPreview.pinnedRecipe(player).orElseThrow().toString());
    }

    /** A connected square wall facing south, its bottom left crafter at x 60, with the player in front of it. */
    private void sizedWall(int cells) {
        command("fill 58 -60 -2 74 -48 4 minecraft:air");
        command("kill @e[type=item]");
        command("fill 60 -59 0 " + (59 + cells) + " " + (-61 + cells) + " 0 create:mechanical_crafter[facing=south,pointing=down]");
        command("fill 60 -60 0 " + (59 + cells) + " -60 0 create:mechanical_crafter[facing=south,pointing=right]");
        command("tp @s " + (60 + cells / 2 + 0.5) + " -60 3.0 180 0");
        sleep(1000);
    }

    private static BlockPos sizedPos(int cells, int i) {
        return new BlockPos(60 + i % cells, -61 + cells - i / cells, 0);
    }

    private int sizedItems(int cells) {
        return fromServer(player -> (int) java.util.stream.IntStream.range(0, cells * cells).filter(i -> !player.serverLevel()
                .getCapability(Capabilities.ItemHandler.BLOCK, sizedPos(cells, i), null).getStackInSlot(0).isEmpty()).count());
    }

    /** Whether every crafter has the item that the blueprint shows there, and a cover where it shows none. */
    private boolean isShown(String recipe, BlueprintSize size) {
        return fromServer(player -> {
            var grid = com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid.of(
                    player.level().getRecipeManager().byKey(ResourceLocation.parse(recipe)).orElseThrow().value(), size,
                    player.registryAccess()).orElseThrow();
            return java.util.stream.IntStream.range(0, size.cells * size.cells).allMatch(i -> {
                BlockPos pos = sizedPos(size.cells, i);
                ItemStack item = player.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, null).getStackInSlot(0);
                boolean covered = player.serverLevel().getBlockEntity(pos).saveWithoutMetadata(player.registryAccess())
                        .getBoolean("Cover");
                return grid.slots().get(i).test(item) && covered == grid.slots().get(i).isEmpty();
            });
        });
    }

    private void relog() {

        client(() -> {
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
        });
        sleep(3000);
        client(() -> mc.createWorldOpenFlows().openWorld(WORLD, () -> {}));
        waitForWorld();
    }

    private void sneakClick() {
        client(() -> mc.options.keyShift.setDown(true));
        sleep(300);
        click();
        client(() -> mc.options.keyShift.setDown(false));
        sleep(300);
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

    /** A 5x5 wall that is connected like in a real base: down every column, then along the bottom row. */
    private void fillCrafters() {
        String generator = "mechanical_crafter_preview_devtest:generator";
        command("gamerule doTileDrops false");
        connectedWall();
        faceWall();
        sleep(1500);

        carry(blueprint(), ItemStack.EMPTY);
        setPinned(null);
        click();
        check("fill: nothing pinned is explained", message().contains("Pin a Mechanical Crafter recipe"));

        // Everything except the precision mechanism and one brass ingot, with an unrelated tool in hand
        setPinned(generator);
        carry(new ItemStack(Items.IRON_PICKAXE), blueprint());
        give("create:brass_ingot", 5, "create:electron_tube", 1, "create:brass_casing", 5, "minecraft:packed_ice", 1,
                "create:fluid_pipe", 2, "create:mechanical_drill", 1, "minecraft:magma_block", 1, "create:cogwheel", 2,
                "create:large_cogwheel", 1);
        click();
        String missing = message();
        check("fill: names what is missing (" + missing + ")", missing.contains("1x Brass Ingot")
                && missing.contains("1x Precision Mechanism"));
        check("fill: puts in the rest", wall().chars().filter(c -> c != '.' && c != '/').count() == 19);
        check("fill: leaves the tool in the hand", fromClient(() -> mc.player.getMainHandItem().is(Items.IRON_PICKAXE)));
        shot("23_fill_missing");

        // Clicking again adds the rest. Holding the button must not take anything back out.
        carry(ItemStack.EMPTY, blueprint());
        server(player -> player.getInventory().setItem(9, stack("create:brass_ingot", 1)));
        server(player -> player.getInventory().setItem(10, stack("create:precision_mechanism", 3)));
        sleep(300);
        client(() -> net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()));
        raise(true);
        sleep(800);
        raise(false);
        String filled = wall();
        check("fill: every item is in its place (" + filled + ")", filled.equals(GENERATOR_WALL));
        check("fill: takes only what is needed", fromServer(player -> player.getInventory().getItem(9).isEmpty()
                && player.getInventory().getItem(10).getCount() == 2));
        shot("24_filled");

        // Real power, then a redstone signal, because the recipe leaves crafters empty
        command("setblock 45 -58 -1 create:creative_motor[facing=south]{ScrollValue:256}");
        command("setblock 45 -58 0 create:cogwheel[axis=z]");
        sleep(1500);
        command("setblock 42 -58 -1 minecraft:redstone_block");
        sleep(700);
        carry(new ItemStack(Items.IRON_PICKAXE), blueprint());
        click();
        check("fill: running crafters are left alone (" + message() + ")", message().contains("still working"));
        check("fill: the crafters make the recipe", crafted("create:mechanical_pump"));
        command("kill @e[type=item]");

        // A smaller recipe goes at the bottom, centred, like on the board
        connectedWall();
        setPinned("minecraft:piston");
        carry(blueprint(), ItemStack.EMPTY);
        give("minecraft:cherry_planks", 3, "minecraft:cobblestone", 4, "minecraft:iron_ingot", 1, "minecraft:redstone", 1);
        click();
        check("fill: small recipe is at the bottom, centred (" + wall() + ")",
                wall().equals("...../...../.CCC./.CIC./.CRC."));
        click();
        check("fill: already filled is explained", message().contains("already in the crafters"));

        // One that can't be centred exactly goes left
        connectedWall();
        setPinned("mechanical_crafter_preview_devtest:planks_even");
        carry(blueprint(), ItemStack.EMPTY);
        give("minecraft:oak_planks", 4, "minecraft:white_wool", 2, "minecraft:shield", 1, "minecraft:chest", 1);
        click();
        check("fill: even recipe is at the bottom, left (" + wall() + ")",
                wall().equals("...../...../...../OWWO./SOOC."));

        // Something else in the wall
        connectedWall();
        setPinned(generator);
        server(player -> player.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, new BlockPos(40, -56, 0), null)
                .insertItem(0, new ItemStack(Items.DIRT), false));
        carry(blueprint(), ItemStack.EMPTY);
        give("create:brass_ingot", 6);
        click();
        check("fill: other items in the way are explained", message().contains("in the way")
                && wall().equals("D..../...../...../...../....."));

        // Slot covers: one where an item goes, then on every crafter the recipe leaves empty, which starts the craft by itself
        connectedWall();
        carry(blueprint(), ItemStack.EMPTY);
        cover(2, 3);
        click();
        check("cover: one in the way moves to an unused crafter, even with items missing (" + covers() + ")",
                message().contains("Missing") && wall().equals(EMPTY_WALL) && count(SLOT_COVER) == 0
                        && covers().replace("#", "").length() == covers().length() - 1 && covers().charAt(20) == '.');
        connectedWall();
        for (int[] corner : new int[][] {{0, 0}, {4, 0}, {0, 4}, {4, 4}}) {
            cover(corner[0], corner[1]);
        }
        command("setblock 45 -58 -1 create:creative_motor[facing=south]{ScrollValue:256}");
        command("setblock 45 -58 0 create:cogwheel[axis=z]");
        sleep(1500);
        command("gamemode creative");
        sleep(300);
        click();
        check("fill: covered crafters craft without redstone", crafted("create:mechanical_pump"));

        slotCovers(generator);

        // Creative mode without any items, on walls facing every way
        for (Direction facing : List.of(Direction.NORTH, Direction.EAST, Direction.WEST, Direction.SOUTH)) {
            wallFacing = facing;
            connectedWall();
            faceWall();
            carry(blueprint(), ItemStack.EMPTY);
            sleep(700);
            click();
            check("fill: creative, wall facing " + facing + " (" + wall() + ")", wall().equals(GENERATOR_WALL));
        }
        command("gamemode survival");

        // The first wall is five separate columns
        stand(0.5, 3.0);
        sleep(500);
        click();
        check("fill: too few connected crafters is explained", message().contains("does not fit"));
        command("tp @s 0.5 -60 5.5 180 0");
        carry(ItemStack.EMPTY, blueprint());
    }

    /** Slot covers from the inventory go on the crafters the recipe leaves empty. */
    private void slotCovers(String generator) {
        command("gamemode survival");
        connectedWall();
        setPinned("minecraft:piston");
        carry(blueprint(), ItemStack.EMPTY);
        give(SLOT_COVER, 10, "minecraft:cherry_planks", 3, "minecraft:cobblestone", 4, "minecraft:redstone", 1);
        click();
        check("cover: missing items are not covered, as many covers as carried (" + covers() + ")",
                message().contains("1x Iron Ingot") && wall().equals("...../...../.CCC./.C.C./.CRC.")
                        && covers().chars().filter(c -> c == '#').count() == 10 && covers().charAt(20) == '.'
                        && count(SLOT_COVER) == 0);
        give(SLOT_COVER, 10, "minecraft:iron_ingot", 1);
        click();
        check("cover: the next click adds the rest (" + covers() + ")",
                wall().equals("...../...../.CCC./.CIC./.CRC.") && covers().equals("#####/#####/#...#/#...#/#...#")
                        && count(SLOT_COVER) == 4);
        shot("29_covered");

        // Items first, covers later
        connectedWall();
        carry(blueprint(), ItemStack.EMPTY);
        give("minecraft:cherry_planks", 3, "minecraft:cobblestone", 4, "minecraft:iron_ingot", 1, "minecraft:redstone", 1);
        click();
        check("cover: none without covers in the inventory", covers().equals(EMPTY_WALL));
        give(SLOT_COVER, 16);
        click();
        check("cover: added to a wall that already has its items",
                covers().equals("#####/#####/#...#/#...#/#...#") && count(SLOT_COVER) == 0);

        // Another recipe that needs most of the covered crafters
        connectedWall();
        for (int i = 0; i < 25; i++) {
            if (i / 5 < 2 || i % 5 == 0 || i % 5 == 4) {
                cover(i % 5, i / 5);
            }
        }
        setPinned(generator);
        carry(blueprint(), ItemStack.EMPTY);
        give("create:brass_ingot", 6, "create:electron_tube", 1, "create:brass_casing", 5, "minecraft:packed_ice", 1,
                "create:fluid_pipe", 2, "create:mechanical_drill", 1, "minecraft:magma_block", 1, "create:cogwheel", 2,
                "create:large_cogwheel", 1, "create:precision_mechanism", 1);
        click();
        check("cover: those in the way of another recipe go back to the inventory (" + wall() + " " + covers() + ")",
                wall().equals(GENERATOR_WALL) && covers().equals("#...#/...../...../...../#...#") && count(SLOT_COVER) == 12);

        // With power, the covered wall starts by itself. The covers stay on for the next round.
        connectedWall();
        setPinned(generator);
        command("setblock 45 -58 -1 create:creative_motor[facing=south]{ScrollValue:256}");
        command("setblock 45 -58 0 create:cogwheel[axis=z]");
        sleep(1500);
        command("gamemode creative");
        carry(blueprint(), stack(SLOT_COVER, 1));
        click();
        check("cover: creative needs just one, and the crafters start without redstone",
                crafted("create:mechanical_pump") && count(SLOT_COVER) == 1);
        check("cover: covers stay on after crafting (" + covers() + ")", covers().equals("#...#/...../...../...../#...#"));

        // One column more than the blueprint shows
        sixWideWall();
        setPinned("minecraft:piston");
        click();
        check("cover: walls bigger than 5x5 get items but no covers (" + wall() + ")",
                !wall().equals(EMPTY_WALL) && covers().equals(EMPTY_WALL));
        sixWideWall();
        cover(0, 4);
        click();
        check("cover: bigger walls use a place without covers if there is one (" + wall() + " " + covers() + ")",
                wall().equals("...../...../.OOO./.CIC./.CRC.") && covers().equals("...../...../...../...../#...."));
        setPinned(generator);
    }

    private void sixWideWall() {
        connectedWall();
        command("fill 39 -59 0 39 -56 0 create:mechanical_crafter[facing=south,pointing=down]");
        command("setblock 39 -60 0 create:mechanical_crafter[facing=south,pointing=right]");
        sleep(700);
    }

    /** Run inside a copy of the modpack: its own recipes, pinned with the button in JEI. */
    private void packRecipes() {
        connectedWall();
        faceWall();
        command("gamemode creative");
        pinAndFill("create:automatic_shaped", "kubejs:sophisticatedbackpacks/diamond_backpack", "p1_diamond_backpack");
        pinAndFill("create:mechanical_crafting", "kubejs:mechanical_crafting/custom/createsifter/sifter", "p2_sifter");
        pinAndFill("create:mechanical_crafting", CRUSHING_WHEEL, "p3_crushing_wheel");
        pinAndFill("create:automatic_shaped", "kubejs:sophisticatedbackpacks/gold_backpack", "p4_gold_backpack");

        // The backpack being upgraded must be the one the player carries
        connectedWall();
        command("setblock 45 -58 -1 create:creative_motor[facing=south]{ScrollValue:256}");
        command("setblock 45 -58 0 create:cogwheel[axis=z]");
        carry(ItemStack.EMPTY, blueprint());
        server(player -> {
            ItemStack backpack = stack("sophisticatedbackpacks:iron_backpack", 1);
            backpack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Marked"));
            player.getInventory().setItem(9, backpack);
        });
        sleep(1000);
        click();
        command("setblock 42 -58 -1 minecraft:redstone_block");
        check("pack: gold backpack is crafted", crafted("sophisticatedbackpacks:gold_backpack"));
        check("pack: from the backpack the player carried", fromServer(player -> dropped(player)
                .anyMatch(item -> item.getHoverName().getString().equals("Marked"))));
        command("time set midnight");
        sleep(1500);
        shot("p5_night");
        backpacks();
    }

    /** Items and slot covers from the backpack that Sophisticated Backpacks' own key would open. */
    private void backpacks() {
        String full = "...../...../.CCC./.CIC./.CRC.";
        String covered = "#####/#####/#...#/#...#/#...#";
        command("gamemode survival");
        connectedWall();
        setPinned("minecraft:piston");
        carry(blueprint(), ItemStack.EMPTY);
        give("minecraft:cherry_planks", 2);
        server(player -> {
            player.getInventory().setItem(9, backpack("minecraft:cherry_planks", 5, "minecraft:cobblestone", 9,
                    "minecraft:iron_ingot", 2, "minecraft:redstone", 1, SLOT_COVER, 20));
            player.getInventory().setItem(10, backpack("minecraft:cherry_planks", 5));
        });
        sleep(300);
        click();
        check("backpack: fills in items and covers (" + wall() + " " + covers() + ")",
                wall().equals(full) && covers().equals(covered));
        check("backpack: inventory first, then only what is needed", packed(9, "minecraft:cherry_planks") == 4
                && count("minecraft:cherry_planks") == 0 && packed(9, "minecraft:cobblestone") == 5
                && packed(9, "minecraft:iron_ingot") == 1 && packed(9, "minecraft:redstone") == 0
                && packed(9, SLOT_COVER) == 4 && packed(10, "minecraft:cherry_planks") == 5);

        // The second backpack has everything, but the first one is the active one
        connectedWall();
        server(player -> {
            player.getInventory().setItem(9, backpack("minecraft:cobblestone", 4, "minecraft:iron_ingot", 1));
            player.getInventory().setItem(10, backpack("minecraft:cherry_planks", 5, "minecraft:redstone", 1));
        });
        sleep(300);
        click();
        String missing = message();
        check("backpack: only the active one is used (" + missing + ")", missing.contains("1x Redstone Dust")
                && missing.contains("3x ") && wall().equals("...../...../...../.CIC./.C.C.")
                && packed(10, "minecraft:cherry_planks") == 5 && packed(10, "minecraft:redstone") == 1);

        // Worn on the back, it comes before those in the inventory
        connectedWall();
        carry(blueprint(), ItemStack.EMPTY);
        command("curios replace back 0 @s with sophisticatedbackpacks:backpack");
        sleep(500);
        server(player -> {
            ItemStack worn = active(player);
            check("backpack: the worn one was equipped", !worn.isEmpty());
            fillBackpack(worn, "minecraft:cherry_planks", 3, "minecraft:cobblestone", 4, "minecraft:iron_ingot", 1,
                    "minecraft:redstone", 1);
            player.getInventory().setItem(9, backpack("minecraft:cherry_planks", 5, "minecraft:cobblestone", 9));
        });
        sleep(300);
        click();
        check("backpack: worn comes first (" + wall() + ")", wall().equals(full)
                && packed(9, "minecraft:cherry_planks") == 5 && packed(9, "minecraft:cobblestone") == 9);
        command("curios clear @s back");

        // Creative mode uses nothing up
        connectedWall();
        command("gamemode creative");
        carry(blueprint(), ItemStack.EMPTY);
        server(player -> player.getInventory().setItem(9, backpack("minecraft:cherry_planks", 1, SLOT_COVER, 1)));
        sleep(300);
        click();
        check("backpack: creative uses nothing up (" + wall() + " " + covers() + ")", wall().equals(full)
                && covers().equals(covered) && packed(9, "minecraft:cherry_planks") == 1 && packed(9, SLOT_COVER) == 1);
        command("gamemode survival");

        // Upgrading a backpack with what is inside it
        String recipe = "kubejs:sophisticatedbackpacks/gold_backpack";
        connectedWall();
        setPinned(recipe);
        carry(blueprint(), ItemStack.EMPTY);
        server(player -> {
            ItemStack iron = stack("sophisticatedbackpacks:iron_backpack", 1);
            var grid = com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid.of(
                    player.level().getRecipeManager().byKey(ResourceLocation.parse(recipe)).orElseThrow().value(), BlueprintSize.FIVE,
                    player.registryAccess()).orElseThrow();
            fillBackpack(iron, grid.slots().stream().filter(slot -> !slot.isEmpty() && !slot.test(iron))
                    .flatMap(slot -> java.util.stream.Stream.of(net.minecraft.core.registries.BuiltInRegistries.ITEM
                            .getKey(slot.getItems()[0].getItem()).toString(), 1)).toArray());
            player.getInventory().setItem(9, iron);
        });
        sleep(300);
        click();
        check("backpack: goes in after the items inside it (" + wall() + ", " + message() + ")", fromServer(player -> {
            var grid = com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid.of(
                    player.level().getRecipeManager().byKey(ResourceLocation.parse(recipe)).orElseThrow().value(), BlueprintSize.FIVE,
                    player.registryAccess()).orElseThrow();
            for (int i = 0; i < 25; i++) {
                ItemStack item = crafterAt(player, i % 5, i / 5);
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
        var id = (net.minecraft.core.component.DataComponentType<java.util.UUID>) net.minecraft.core.registries.BuiltInRegistries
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

    private void pinAndFill(String category, String recipe, String name) {
        connectedWall();
        carry(ItemStack.EMPTY, blueprint());
        setPinned(null);
        pin(category, recipe, name + "_jei");
        check("pack: button pins " + recipe, recipe.equals(pinned()));
        closeScreens();
        shot(name + "_rest");
        command("tp @s 42.5 -60 7.5 180 0");
        sleep(300);
        raise(true);
        sleep(500);
        shot(name + "_raised");
        raise(false);
        faceWall();
        sleep(500);
        click();
        boolean right = fromServer(player -> {
            var grid = com.vizpasjuste.mechanicalcrafterpreview.CrafterGrid.of(
                    player.level().getRecipeManager().byKey(ResourceLocation.parse(recipe)).orElseThrow().value(), BlueprintSize.FIVE,
                    player.registryAccess()).orElseThrow();
            for (int i = 0; i < 25; i++) {
                if (!grid.slots().get(i).test(crafterAt(player, i % 5, i / 5))) {
                    return false;
                }
            }
            return true;
        });
        check("pack: fills " + recipe + " (" + wall() + ")", right && !wall().equals(EMPTY_WALL));
    }

    private boolean crafted(String id) {
        long limit = System.currentTimeMillis() + 40_000;
        while (System.currentTimeMillis() < limit) {
            sleep(500);
            if (fromServer(player -> dropped(player).anyMatch(item -> item.is(stack(id, 1).getItem())))) {
                return true;
            }
        }
        return false;
    }

    /** Items lying around, and those the player already picked up. */
    private static java.util.stream.Stream<ItemStack> dropped(ServerPlayer player) {
        return java.util.stream.Stream.concat(player.getInventory().items.stream(),
                player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        player.getBoundingBox().inflate(16)).stream().map(entity -> entity.getItem()));
    }

    private void connectedWall() {
        command("fill 38 -60 -4 46 -56 4 minecraft:air");
        command("kill @e[type=item]");
        for (int column = 0; column < 5; column++) {
            BlockPos top = wallPos(column, 0);
            String at = top.getX() + " %d " + top.getZ();
            String crafter = " create:mechanical_crafter[facing=" + wallFacing.getName() + ",pointing=";
            command("fill " + at.formatted(-59) + " " + at.formatted(-56) + crafter + "down]");
            command("setblock " + at.formatted(-60) + crafter + "right]");
        }
        sleep(700);
    }

    /** Column and row as seen from the front, from the top left. */
    private BlockPos wallPos(int column, int row) {
        return new BlockPos(42, -56 - row, 0).relative(wallFacing.getCounterClockWise(), column - 2);
    }

    private void faceWall() {
        command("tp @s " + (42.5 + 2.5 * wallFacing.getStepX()) + " -60 " + (0.5 + 2.5 * wallFacing.getStepZ()) + " "
                + wallFacing.getOpposite().toYRot() + " 0");
        sleep(500);
    }

    private void cover(int column, int row) {
        BlockPos pos = wallPos(column, row);
        command("data merge block " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " {Cover:1b}");
    }

    private ItemStack crafterAt(ServerPlayer player, int column, int row) {
        return player.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, wallPos(column, row), null).getStackInSlot(0);
    }

    /** The wall seen from the front, with # for crafters that have a slot cover. */
    private String covers() {
        return fromServer(player -> {
            StringBuilder rows = new StringBuilder();
            for (int i = 0; i < 25; i++) {
                var crafter = player.serverLevel().getBlockEntity(wallPos(i % 5, i / 5));
                rows.append(i > 0 && i % 5 == 0 ? "/" : "");
                rows.append(crafter.saveWithoutMetadata(player.registryAccess()).getBoolean("Cover") ? '#' : '.');
            }
            return rows.toString();
        });
    }

    private int count(String id) {
        return fromServer(player -> player.getInventory().countItem(stack(id, 1).getItem()));
    }

    /** First letter of the item in each crafter (its id without namespace), row by row, a dot for empty ones. */
    private String wall() {
        return fromServer(player -> {
            StringBuilder rows = new StringBuilder();
            for (int i = 0; i < 25; i++) {
                ItemStack item = crafterAt(player, i % 5, i / 5);
                rows.append(i > 0 && i % 5 == 0 ? "/" : "");
                rows.append(item.isEmpty() ? '.' : Character.toUpperCase(net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .getKey(item.getItem()).getPath().charAt(0)));
            }
            return rows.toString();
        });
    }

    private void carry(ItemStack mainHand, ItemStack offhand) {
        server(player -> {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
            player.setItemInHand(InteractionHand.OFF_HAND, offhand);
        });
        sleep(300);
    }

    private void give(Object... idsAndCounts) {
        server(player -> {
            for (int i = 0; i < idsAndCounts.length; i += 2) {
                player.getInventory().add(stack((String) idsAndCounts[i], (int) idsAndCounts[i + 1]));
            }
        });
        sleep(300);
    }

    private static ItemStack stack(String id, int count) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
    }

    private void setPinned(String recipe) {
        server(player -> {
            if (recipe == null) {
                player.removeData(MechanicalCrafterPreview.PINNED_RECIPE);
            } else {
                player.setData(MechanicalCrafterPreview.PINNED_RECIPE, ResourceLocation.parse(recipe));
            }
        });
        sleep(300);
    }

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


    /** Shows one recipe in JEI and clicks our button, the one right above the bookmark button. */
    private void pin(String category, String recipe, String screenshot) {
        client(() -> showRecipe(category, recipe));
        sleep(700);
        int[] mouse = fromClient(() -> {
            IRecipeLayoutDrawable<?> layout = DevJeiPlugin.runtime.getRecipesGui().getVisibleRecipeLayouts().getFirst();
            Rect2i area = layout.getSideButtonArea(Integer.getInteger("devtest.buttonIndex", 1));
            Rect2i panel = layout.getRect();
            return new int[] {
                    panel.getX() + area.getX() + area.getWidth() / 2,
                    panel.getY() + area.getY() + area.getHeight() / 2};
        });
        // Hover it, so that the screenshot shows the tooltip
        client(() -> {
            double scale = mc.getWindow().getGuiScale();
            org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), mouse[0] * scale, mouse[1] * scale);
        });
        sleep(500);
        if (screenshot != null) {
            shot(screenshot);
        }
        client(() -> {
            mouseButton(mouse, 1);
            mouseButton(mouse, 0);
        });
        sleep(600);
    }

    /** JEI only sees clicks that come in through Minecraft's mouse handler, like those of a real mouse. */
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

    private <T> void showRecipe(String category, String recipe) {
        var recipes = DevJeiPlugin.runtime.getRecipeManager();
        @SuppressWarnings("unchecked")
        RecipeType<T> type = (RecipeType<T>) recipes.getRecipeType(ResourceLocation.parse(category)).orElseThrow();
        IRecipeCategory<T> jeiCategory = recipes.getRecipeCategory(type);
        List<T> found = recipes.createRecipeLookup(type).get()
                .filter(r -> r instanceof RecipeHolder<?> h && h.id().equals(ResourceLocation.parse(recipe))).toList();
        if (found.isEmpty()) {
            throw new IllegalStateException("JEI does not list " + recipe + " in " + category);
        }
        DevJeiPlugin.runtime.getRecipesGui().showRecipes(jeiCategory, found, List.of());
    }

    private void click() {
        client(() -> net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()));
        sleep(500);
    }

    private void raise(boolean down) {
        client(() -> mc.options.keyUse.setDown(down));
        sleep(700);
    }

    private double walkDistance() {
        stand(-20.5, 20.5);
        sleep(500);
        Vec3 from = fromClient(() -> mc.player.position());
        client(() -> mc.options.keyUp.setDown(true));
        sleep(1500);
        client(() -> mc.options.keyUp.setDown(false));
        return fromClient(() -> mc.player.position()).distanceTo(from);
    }

    private void stand(double x, double z) {
        command("tp @s " + x + " -60 " + z + " 180 0");
        sleep(300);
    }

    private void closeScreens() {
        client(() -> mc.setScreen(null));
        sleep(400);
    }

    private ItemStack crafterItem() {
        return fromServer(player -> {
            IItemHandler handler = player.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, lookedAt(player), null);
            return handler.getStackInSlot(0).copy();
        });
    }

    private static BlockPos lookedAt(ServerPlayer player) {
        // Eyes are 1.62 above the ground at y -60, looking straight ahead
        return new BlockPos(WALL_CENTER.getX(), player.blockPosition().getY() + 1, WALL_CENTER.getZ());
    }

    private static ItemStack blueprint() {
        return new ItemStack(MechanicalCrafterPreview.blueprint(BlueprintSize.FIVE));
    }

    private static ItemStack blueprint(BlueprintSize size) {
        return new ItemStack(MechanicalCrafterPreview.blueprint(size));
    }

    private static boolean isBlueprint(ItemStack stack) {
        return stack.getItem() instanceof BlueprintItem;
    }

    private String pinned() {
        return fromClient(() -> MechanicalCrafterPreview.pinnedRecipe(mc.player).map(ResourceLocation::toString).orElse(null));
    }

    // --- plumbing

    private void waitForWorld() {
        long limit = System.currentTimeMillis() + 400_000;
        while (!fromClient(() -> mc.player != null && mc.level != null && mc.screen == null && DevJeiPlugin.runtime != null)) {
            if (System.currentTimeMillis() > limit) {
                throw new IllegalStateException("The world did not load, screen: " + fromClient(() -> mc.screen));
            }
            sleep(500);
        }
        sleep(3000);
    }

    private void check(String what, boolean ok) {
        if (!ok) {
            failures++;
        }
        LOG.info("AUTOTEST {} {}", ok ? "PASS" : "FAIL", what);
    }

    private void shot(String name) {
        client(() -> Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> {}));
        sleep(200);
    }

    private void command(String command) {
        server(player -> player.server.getCommands()
                .performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), command));
        sleep(150);
    }

    private void server(Consumer<ServerPlayer> action) {
        fromServer(player -> {
            action.accept(player);
            return null;
        });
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
