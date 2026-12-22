# Mechanical Crafter Preview

A NeoForge 1.21.1 mod for [Create](https://modrinth.com/mod/create). Pin a Mechanical Crafter recipe in JEI and
read it off a blueprint in your hand while you fill the crafters.

- Click the pin next to a Mechanical Crafting recipe (up to 5x5) in JEI.
- Hold the Mechanical Crafter Blueprint in either hand to see the recipe. Hold right-click to raise it.
- Right-click the front of a Mechanical Crafter to put the recipe's items from your inventory into the connected
  crafters. If something is missing, it puts in what you have and tells you the rest.
- Craft it from a Create Crafting Blueprint and any sign.

Needs Create and JEI 19.27 or newer. On a server, both the server and the players need the mod.

## Building
With a Java 21 JDK: `gradlew build`. The mod file appears in `build/libs`.
See [TODO.md](TODO.md) for what is still untested.
