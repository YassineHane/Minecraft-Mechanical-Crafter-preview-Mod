# Mechanical Crafter Preview

A NeoForge 1.21.1 mod for [Create](https://modrinth.com/mod/create). Pin a Mechanical Crafter recipe in JEI and
read it off a blueprint in your hand or on a wall, then right-click the crafters to fill it in from your inventory.

- Click the pin next to a Mechanical Crafting recipe (up to 5x5) in JEI.
- Hold the Mechanical Crafter Blueprint in either hand to see the recipe. Hold right-click to raise it.
- Right-click the front of a Mechanical Crafter to put the recipe's items from your inventory into the connected
  crafters. Recipes smaller than the wall go at the bottom, centred, or just left of the centre.
  If something is missing, it puts in what you have and tells you the rest.
  To place items by hand instead, unpin the recipe or put the blueprint away. An empty hand still takes items out.
- With Sophisticated Backpacks installed, items and slot covers that are not in your inventory come from your active
  backpack: the one its own key opens, so the one you wear, else the first you carry. Other backpacks are not touched.
- Sneak and right-click a wall to hang the blueprint there. Everyone sees their own pinned recipe on it.
  Right-click it to take it back.
- Carry Create's slot covers and they go on the crafters the recipe leaves empty, so the craft starts by itself.
  This works on connected crafters up to 5x5. Without covers, or on bigger walls, use a redstone signal as usual.
  Covers stay on after crafting. Those in the way of your next recipe go back to your inventory when you fill it in.
- Craft it from a Create Crafting Blueprint and any sign.

Needs Create and JEI 19.27 or newer. On a server, both the server and the players need the mod.

## Building
With a Java 21 JDK: `gradlew build`. The mod file appears in `build/libs`.

The automatic tests play through the mod in a real game window: `gradlew --parallel runClientAutotest runClientAutotestFill runClientAutotestHang`
(about 3 GB of free memory for each of the three; without `--parallel` they run one after the other).
See [TODO.md](TODO.md) for what is still untested.
