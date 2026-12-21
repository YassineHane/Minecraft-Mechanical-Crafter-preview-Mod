# TODO

Version 1.0.0 builds and loads in a test game with Create 6.0.10 and JEI 19.76.1.
All 20 checks of the automatic test pass (`gradlew runClientAutotest`).

## Confirmed in the test game
- The pin button in JEI pins a recipe, replaces the previous one, and unpins when clicked again
- Recipes over 5x5 can't be pinned; regular shaped recipes in the "Automated Shaped Crafting" tab can
- The pin survives death, changing dimension and relogging
- Holding right-click raises the board, releasing lowers it, with no slowdown and no damage blocking
- The blueprint can't end up in a Mechanical Crafter (offhand or main hand); Create's own clicks still work
- Crafting recipe: Create Crafting Blueprint + any sign
- The mod loads on a dedicated server and the server starts (nobody has joined one yet)

## Confirmed by looking at the test screenshots (1280x720, GUI scale 2)
- The recipe name and items are drawn correctly on the board, by day and at night, in either hand
- Long names are cut off but always keep the item count
- "Any planks" slots show what you carry, otherwise cycle
- Smaller recipes are centred
- The button for recipes over 5x5 is greyed out with a tooltip
- The item looks right in the inventory, dropped and in an item frame
- The resting position is fine as it is: the outer edge is off screen, and raising the board shows everything

## Maybe later
- [ ] Tilt the board up in third person. It is held flat like a tray, so from the front it is seen edge-on (fine for now)

## Not covered by the automatic test
- [ ] Playing on a dedicated server with two players (the friend must not see your recipe)
- [ ] The real "Create - Beginner to Master" pack, with Sodium, Iris shaders and JEI++ (back up the save first)
- [ ] Gold and diamond backpack recipes from the pack
- [ ] Other screen sizes and GUI scales, left-handed mode

## Version 2 ideas
- [ ] React to what is in the crafters: hide placed items, highlight wrong ones
- [ ] Blueprints larger than 5x5 (waystones are 5x6, More Propulsion goes up to 9x9)
