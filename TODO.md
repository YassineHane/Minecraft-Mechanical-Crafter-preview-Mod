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

## Next: look at the screenshots
**Start here.** The last run saved 22 screenshots in `run-devtest/screenshots` (not in git) that nobody has reviewed yet.
- [ ] The recipe name and items are drawn correctly on the board (position, size, lighting, night)
- [ ] "Any planks" slots show what you carry, otherwise cycle
- [ ] Smaller recipes are centred
- [ ] The button for recipes over 5x5 is greyed out with a tooltip
- [ ] Look of the item in third person, dropped, in an item frame and in the inventory
- [ ] Final check of the board position at rest and raised, and in the main hand

## Not covered by the automatic test
- [ ] Dedicated server, and two players (the friend must not see your recipe)
- [ ] The real "Create - Beginner to Master" pack, with Sodium, Iris shaders and JEI++ (back up the save first)
- [ ] Gold and diamond backpack recipes from the pack
- [ ] Other screen sizes and GUI scales, left-handed mode

## Version 2 ideas
- [ ] React to what is in the crafters: hide placed items, highlight wrong ones
- [ ] Blueprints larger than 5x5 (waystones are 5x6, More Propulsion goes up to 9x9)
