# Mechanical Crafter Preview

A Forge 1.20.1 mod for [Create](https://modrinth.com/mod/create). Pin a Mechanical Crafter recipe in JEI or EMI and
read it off a blueprint in your hand or on a wall, then right-click the crafters to fill it in from your inventory.

This branch is for Minecraft 1.20.1. The one for Minecraft 1.21.1 (NeoForge) is `main`.

- Click the pin next to a Mechanical Crafting recipe (up to 9x9) in JEI or EMI.
- Hold a Mechanical Crafter Blueprint in either hand to see the recipe. Hold right-click to raise it.
- There are four blueprints: 3x3, 5x5, 7x7 and 9x9. One that is too small for the pinned recipe tells you which you need.
- Right-click the front of a Mechanical Crafter to put the recipe's items from your inventory into the connected
  crafters. Recipes smaller than the wall go at the bottom, centred, or just left of the centre.
  If something is missing, it puts in what you have and tells you the rest.
  To place items by hand instead, unpin the recipe or put the blueprint away. An empty hand still takes items out.
- With Sophisticated Backpacks installed, items and slot covers that are not in your inventory come from your active
  backpack: the one its own key opens, so the one you wear, else the first you carry. Other backpacks are not touched.
- Sneak and right-click a wall to hang the blueprint there. Everyone sees their own pinned recipe on it.
  Right-click it to take it back.
- Carry Create's slot covers and they go on the crafters the recipe leaves empty, so the craft starts by itself.
  This works on connected crafters up to the blueprint's size. Without covers, or on bigger walls, use a redstone signal as usual.
  Covers stay on after crafting. Those in the way of your next recipe go back to your inventory when you fill it in.
- Craft the 3x3 one from a Create Crafting Blueprint and any sign. Put a blueprint in the middle of a crafting table to
  make the next size: iron ingots in the four corners for 5x5, gold ingots for 7x7, diamonds for 9x9.
  Mechanical Crafters can't make these upgrades.

Needs Create, and a recipe viewer to pin recipes: JEI 15.40 or newer, or EMI with
[TooManyRecipeViewers](https://modrinth.com/mod/tmrv) (TMRV). EMI next to JEI works too. EMI by itself does not show Create's recipes.
Without a working viewer the mod still loads, and the blueprint says what to install.
On a server, both the server and the players need the mod.

## Building
With a Java 21 JDK: `gradlew build` (it downloads the Java 17 that this version of Minecraft needs). The mod file appears in `build/libs`.

The automatic test plays through the mod in a real game window, in about a minute and a half: `gradlew runClientAutotest`
(needs about 3 GB of free memory). To play only one part of it, add `-Ppart=recipes`, `pin`, `board`, `walls`, `hang` or `persistence`.
`gradlew runClientAutotestEmi` tests the pin button in EMI, in under a minute. `gradlew runClientEmi` is a normal test game with EMI.
`gradlew runClientAutotestViewers -Pviewers=none` tests what the blueprint says without a recipe viewer. The other choices are `emi`,
`emi+tmrv` and `oldjei`. Run one at a time.
`gradlew runClientAutotestBackpacks` tests filling from Sophisticated Backpacks, in about a minute.
The results are the `AUTOTEST` lines in `logs/latest.log` in `devtest`, `devtest-emi` or `devtest-backpacks`, inside `run-1.20.1`.
See [TODO.md](TODO.md) for what is still untested.

To support another recipe viewer, add a plugin for it like the ones in the `jei` and `emi` packages. They only draw the pin
button; what it does and says is in `RecipePin`.
