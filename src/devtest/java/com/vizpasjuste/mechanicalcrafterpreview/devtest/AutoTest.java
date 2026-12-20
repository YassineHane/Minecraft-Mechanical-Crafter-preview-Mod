package com.vizpasjuste.mechanicalcrafterpreview.devtest;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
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

/** Plays through the mod on its own: gradlew runClientAutotest. Logs PASS/FAIL lines and saves screenshots. */
@Mod(value = "mechanical_crafter_preview_devtest", dist = Dist.CLIENT)
public class AutoTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "autotest";
    private static final String CRUSHING_WHEEL = "create:mechanical_crafting/crushing_wheel";
    /** Crafter wall: x -2..2, y -60..-56, facing the player, who stands south of it. */
    private static final BlockPos WALL_CENTER = new BlockPos(0, -58, 0);

    private final Minecraft mc = Minecraft.getInstance();
    private boolean started;
    private int failures;

    public AutoTest() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> {
            if (event.getScreen() instanceof TitleScreen && !started) {
                started = true;
                Thread thread = new Thread(this::runAndQuit, "autotest");
                thread.setDaemon(true);
                thread.start();
            }
        });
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
        sleep(3000);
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

        // Right-clicking a crafter: in reach, aimed at the centre one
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
        pin("create:mechanical_crafting", "mechanical_crafter_preview_devtest:seven", "14_jei_too_large");
        check("a 7x7 recipe can't be pinned", CRUSHING_WHEEL.equals(pinned()));
        pin("create:automatic_shaped", "minecraft:piston", "15_jei_automatic_shaped");
        check("shaped crafting in crafters can be pinned", "minecraft:piston".equals(pinned()));
        closeScreens();
        raise(true);
        shot("16_piston_3x3_centred");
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
        client(() -> {
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
        });
        sleep(3000);
        client(() -> mc.createWorldOpenFlows().openWorld(WORLD, () -> {}));
        waitForWorld();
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
                    .map(r -> isBlueprint(r.value().assemble(input, player.registryAccess()))).orElse(false);
        }));
    }

    // --- actions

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
        return new ItemStack(MechanicalCrafterPreview.BLUEPRINT.get());
    }

    private static boolean isBlueprint(ItemStack stack) {
        return stack.is(MechanicalCrafterPreview.BLUEPRINT.get());
    }

    private String pinned() {
        return fromClient(() -> MechanicalCrafterPreview.pinnedRecipe(mc.player).map(ResourceLocation::toString).orElse(null));
    }

    // --- plumbing

    private void waitForWorld() {
        long limit = System.currentTimeMillis() + 120_000;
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
