# TODO (Minecraft 1.20.1)

Version 0.7.0 builds and loads in a test game with Forge 47.4.32, Create 6.0.8, JEI 15.75.0 and EMI 1.1.24.
All 59 checks of the automatic test pass (`gradlew runClientAutotest`, about a minute and a half), and so do the 7 with EMI
(`gradlew runClientAutotestEmi`) and the 7 with Sophisticated Backpacks (`gradlew runClientAutotestBackpacks`).
So do those of `gradlew runClientAutotestViewers` without a recipe viewer, with EMI alone, with EMI and TooManyRecipeViewers 0.9.0,
and with a JEI from before the pin button could work (15.20).
It also compiles with Create 6.0.0, JEI 15.40 and EMI 1.1.12, but has not been played with those.

## Confirmed in the test game
- The pin button in JEI and in EMI pins a recipe, replaces the previous one, and unpins when clicked again
- It works the same in EMI with TooManyRecipeViewers instead of JEI. Without a viewer that can pin recipes, the item, the board and
  clicking a crafter say what to install
- Recipes over 9x9 can't be pinned; regular shaped recipes in the "Automated Shaped Crafting" tab can
- The pin survives death, changing dimension and relogging
- Holding right-click raises the board, releasing lowers it, with no slowdown and no damage blocking
- The blueprint can't end up in a Mechanical Crafter. With nothing pinned, Create's own clicks work as usual
- Right-clicking the front of a crafter with a recipe pinned fills the connected crafters from the inventory, in the
  right places, and the crafters then make the recipe. Holding the button counts as one click
- With a recipe pinned, filling replaces placing the held item by hand.
- Slot covers from the inventory go on the crafters the recipe leaves empty, on walls up to the blueprint's size. Slots with a missing item
  stay open, clicking again adds more covers, and with power the covered crafters start without redstone.
  In creative mode one carried cover is enough and isn't used up
- Covers in the way of the recipe go back to the inventory, or to crafters it leaves empty
- Filling also works with slot covers, in creative mode and on walls facing any direction
- Problems are explained above the hotbar: missing items, no room, other items in the way, still working, nothing pinned
- With Sophisticated Backpacks: items and slot covers missing from the inventory come from the active backpack, worn in the
  back slot or carried. Other backpacks are left alone, creative mode uses nothing up, and a backpack being upgraded goes
  in after the items inside it
- Sneak + right-click hangs the blueprint on a wall facing any direction, from either hand, but not on a crafter.
  Right-click takes it back into the hand, else the inventory, else it drops. It falls off when the wall is gone,
  keeps its custom name and is still there after relogging
- Crafting recipe: Create Crafting Blueprint + any sign makes the 3x3 blueprint. Iron, gold and diamonds upgrade it to 5x5,
  7x7 and 9x9 in a crafting table, not in Mechanical Crafters
- Every size of blueprint fills and covers a wall of its own size, and the crafters then make the recipe. With one in each
  hand the larger one counts. One that is too small says which size is needed. They come back off a wall as the same size
- The released jar loads on a dedicated Forge server with the normal Create jar (nobody has joined one yet)

## Confirmed by looking at the test screenshots (1280x720, GUI scale 2)
- The result's icon, the recipe name and the items are drawn correctly on the board, by day and at night, in either hand
- Long names are cut off but always keep the item count
- "Any planks" slots show what you carry, otherwise cycle
- Smaller recipes are at the bottom, centred, or just left of the centre when they can't be centred exactly
- On a wall the board looks the same as in the hand, by day and at night, and is blank with nothing pinned
- All four boards are readable raised, with iron, gold and diamond corners, and their icons differ in the inventory
- The button for recipes over 9x9 is greyed out with a tooltip
- The item looks right in the inventory, dropped and in an item frame
- The resting position is fine as it is: the outer edge is off screen, and raising the board shows everything

## Maybe later
- [ ] Tilt the board up in third person. It is held flat like a tray, so from the front it is seen edge-on (fine for now)

## Not covered by the automatic test
- [ ] The released jar in a normal game (the test game uses the same code, but not the jar)
- [ ] Playing in a modpack for 1.20.1, with KubeJS recipes, shaders or Embeddium
- [ ] Playing on a dedicated server with two players (the friend must not see your recipe,
  and each must see their own on a blueprint on the wall)
- [ ] Using Create's wrench, slot cover or mechanical arm on a crafter while holding the blueprint with a recipe pinned
- [ ] Backpacks worn in the chest armor slot or held in the offhand, linked backpacks, and those with a filter upgrade
- [ ] Other screen sizes and GUI scales, left-handed mode

## Version 2 ideas
- [ ] React on the board to what is in the crafters: hide placed items, highlight wrong ones
