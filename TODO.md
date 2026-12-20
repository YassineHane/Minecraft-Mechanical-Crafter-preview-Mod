# TODO

Version 1.0.0 builds and loads in a test game with Create 6.0.10 and JEI 19.76.1.

## Confirmed in the test game
- The pin button appears next to Mechanical Crafting recipes in JEI
- Holding right-click raises the board, releasing lowers it, with no slowdown and no damage blocking
- The blueprint can't end up in a Mechanical Crafter (offhand or main hand); Create's own clicks still work
- Crafting recipe: Create Crafting Blueprint + any sign

## Not confirmed yet
Run `gradlew runClientAutotest` (PASS/FAIL lines in the log, screenshots in `run-devtest/screenshots`).
**Start here:** the test still reports that clicking the pin button does not pin the recipe, even after its click position was
fixed. Not known yet whether the mod or the simulated click is at fault. Try it by hand first with `gradlew runClient`.
- [ ] Clicking the button pins the recipe, clicking again unpins, pinning another replaces it
- [ ] The recipe name and items are drawn correctly on the board (position, size, lighting, night)
- [ ] Recipes over 5x5 are greyed out with a tooltip
- [ ] "Any planks" slots show what you carry, otherwise cycle
- [ ] Smaller recipes are centred
- [ ] The pin survives death, changing dimension and relogging
- [ ] Look of the item in third person, dropped, in an item frame and in the inventory
- [ ] Final check of the board position at rest and raised

Not covered by the automatic test:
- [ ] Dedicated server, and two players (the friend must not see your recipe)
- [ ] The real "Create - Beginner to Master" pack, with Sodium, Iris shaders and JEI++
- [ ] Gold and diamond backpack recipes from the pack (JEI tab "Automated Shaped Crafting")
- [ ] Other screen sizes and GUI scales, left-handed mode

## Version 2 ideas
- [ ] React to what is in the crafters: hide placed items, highlight wrong ones
- [ ] Blueprints larger than 5x5 (waystones are 5x6, More Propulsion goes up to 9x9)
