# Uploading to CurseForge

What to fill in on CurseForge, checked against its documentation on 2026-12-24.

## Project

- **Name:** Mechanical Crafter Preview
- **Summary:** Pin a Mechanical Crafter recipe to a blueprint, then right-click your crafters to fill it in.
- **Description:** [description.md](description.md)
- **Logo:** [logo.png](logo.png) (must be a 400x400 PNG)
- **Gallery (optional):** the `screenshot_*.png` files in this folder
- **License:** MIT
- **Source:** https://github.com/YassineHane/Minecraft-Mechanical-Crafter-preview-Mod

## Files for 0.7.0

Upload both jars as separate files in the same project.

| | NeoForge | Forge |
|---|---|---|
| File | `mechanical_crafter_preview-neoforge-1.21.1-0.7.0.jar` | `mechanical_crafter_preview-forge-1.20.1-0.7.0.jar` |
| Minecraft | 1.21.1 | 1.20.1 |
| Loader | NeoForge | Forge |
| Java | 21 | 17 |
| Release type | Release | Beta, until the jar has been tried in a normal game |

For both:

- **Environment:** Client and Server
- **Changelog:** the 0.7.0 section of [changelog.md](changelog.md), with the type set to Markdown
- **Required dependency:** Create
- **Optional dependencies:** Just Enough Items (JEI), EMI, TooManyRecipeViewers (TMRV), Sophisticated Backpacks.
  Don't mark JEI as required: the app would install it for everyone.

## For every new version

- The changelog must describe everything since the last version that was uploaded to CurseForge, not since the last commit or tag.
- If a file is rejected, change it as asked. Don't delete it and upload it again.
- Don't put download links to other sites in the description. Donation links and personal websites go at the bottom.

CurseForge's rules: [moderation policies](https://support.curseforge.com/en/support/solutions/articles/9000197279),
[file types](https://support.curseforge.com/en/support/solutions/articles/9000197242),
[submission tips](https://support.curseforge.com/en/support/solutions/articles/9000199552)
