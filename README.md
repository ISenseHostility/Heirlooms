<div align="center">

<img src="branding/banner.gif" alt="Heirlooms. Tools break. Memories don't. Pass them on to the next one!" width="100%">

[![Minecraft LTS: 1.20.1, 1.21.1, 26.1, 26.2, 26.3, 26.4](https://img.shields.io/badge/Minecraft%20LTS-1.20.1%20%7C%201.21.1%20%7C%2026.1%20%7C%2026.2%20%7C%2026.3%20%7C%2026.4-3b7c5e?style=for-the-badge&labelColor=163428)](#supported-versions)
[![Build](https://img.shields.io/github/actions/workflow/status/ISenseHostility/Heirlooms/build.yml?branch=main&style=for-the-badge&label=Build&labelColor=163428)](https://github.com/ISenseHostility/Heirlooms/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-d9a336?style=for-the-badge&labelColor=163428)](LICENSE)

<a href="https://www.curseforge.com/minecraft/mc-mods/tool-heirlooms"><img src="branding/badges/curseforge.png" alt="Download on CurseForge" height="40"></a>
<a href="https://fabricmc.net/use/"><img src="branding/badges/fabric.png" alt="Runs on Fabric" height="40"></a>
<a href="https://files.minecraftforge.net/"><img src="branding/badges/forge.png" alt="Runs on Forge" height="40"></a>
<a href="https://neoforged.net/"><img src="branding/badges/neoforge.png" alt="Runs on NeoForge" height="40"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/fabric-api"><img src="branding/badges/requires-fabric-api.png" alt="On Fabric, requires Fabric API" height="40"></a>
<br>
<a href="#supported-versions"><img src="branding/badges/lts-1.20.1.png" alt="Minecraft 1.20.1, long-term support" height="40"></a>
<a href="#supported-versions"><img src="branding/badges/lts-1.21.1.png" alt="Minecraft 1.21.1, long-term support" height="40"></a>
<a href="#supported-versions"><img src="branding/badges/lts-26.x.png" alt="Minecraft 26.1 to 26.4, long-term support" height="40"></a>

[How it works](#how-it-works) · [Bonuses](#bonuses) · [Generations](#generations) · [Installation](#installation) · [Supported versions](#supported-versions) · [FAQ](#faq) · [Building](#building) · [Support](#support)

</div>

<a name="about"></a>
<img src="branding/headers/about.gif" alt="About" width="100%">

You've dug half a mountain with that pickaxe, and then it's just gone. With **Heirlooms**, a tool that breaks leaves a **Keepsake** behind. It remembers what you used the tool on the most, and when you craft it with a new tool, that one gets a little better at exactly that.

One item, no menus and nothing to set up.

<a name="how-it-works"></a>
<img src="branding/headers/how-it-works.gif" alt="How it works" width="100%">

<img src="branding/how-it-works.gif" alt="Use a tool until it breaks, pick up the Keepsake, and craft it with a new tool" width="100%">

1. **Use it.** Pickaxes, axes, shovels, hoes, swords and spears count what you use them on. The tooltip shows what's in the lead.
2. **It breaks**, and drops a **Keepsake** that remembers that one block or mob.
3. **Pass it on.** Craft the Keepsake with a new tool of the same kind, of any material. That tool is now an heirloom.

A tool with Mending may never break. Once it has done enough, you can [retire it](#retire) instead.

<div align="center">
<img src="branding/in-game/tooltips.png" alt="In the game: the tooltips of a Keepsake and of a third generation pickaxe" width="820">
</div>

<a name="bonuses"></a>
<img src="branding/headers/bonuses.gif" alt="Bonuses" width="100%">

| The old tool was mostly used to | The new tool gets |
| --- | --- |
| ⛏️ Mine a block | **+5%** mining speed on that block |
| ⚔️ Kill a mob | **+0.5** damage to that mob |
| 🌾 Harvest a ripe crop, with a hoe | **+10%** chance of one extra crop from that plant |

The bonuses are small on purpose. An heirloom is a nice thing to have, not something you need.

<a name="generations"></a>
<img src="branding/headers/generations.gif" alt="Generations" width="100%">

<img src="branding/generations.gif" alt="A pickaxe that always mines the same block: the 2nd generation is 5% faster, the 3rd 10%, the 4th 15% and the 5th 20%" width="100%">

When an heirloom breaks, the next tool inherits all its memories and adds a new one. Memories of the same thing add up, or you can collect different ones.

A family goes up to the **5th generation**, with four memories. After that, every new memory replaces the oldest one.

Did a tool get a name in an anvil? Then the family remembers that too: *Old Faithful remembers 2,031 × Deepslate*.

There are four advancements along the way: a first Keepsake, a first heirloom, one of the 5th generation, and one with four memories of the same thing.

<a name="installation"></a>
<img src="branding/headers/installation.gif" alt="Installation" width="100%">

1. Install [Fabric](https://fabricmc.net/use/), [Forge](https://files.minecraftforge.net/) or [NeoForge](https://neoforged.net/).
2. Download the file for your Minecraft version and loader from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/tool-heirlooms), and put it in your `mods` folder.
3. On Fabric, also add [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api).

In multiplayer, both the server and the players need the mod.

<a name="supported-versions"></a>
<img src="branding/headers/supported-versions.gif" alt="Supported versions" width="100%">

Every version below is a long-term support (**LTS**) version: they all have the same features, and all get new ones and bug fixes.

| Minecraft | Fabric | Forge | NeoForge | Support |
| --- | :---: | :---: | :---: | --- |
| 26.4, 26.4.1 | ✅ | ✅ | ✅ | Latest, **LTS** |
| 26.3 | ✅ | ✅ | ✅ | **LTS** |
| 26.2 | ✅ | ✅ | ✅ | **LTS** |
| 26.1, 26.1.1, 26.1.2 | ✅ | ✅ | ✅ | **LTS** |
| 1.21.1 | ✅ | ✅ | ✅ | **LTS** |
| 1.20.1 | ✅ | ✅ | ✅ | **LTS** |

On 1.20.1, Forge and NeoForge use the same file. Spears only work in 26.x, because older versions don't have them.

<a name="faq"></a>
<img src="branding/headers/faq.gif" alt="FAQ" width="100%">

**What happens to the new tool's enchantments?**<br>
It keeps them, just like its name and its damage. And an heirloom keeps its memories when you upgrade it to netherite.

**Can I add a second Keepsake to an heirloom?**<br>
No, a tool only inherits once. Use it until it breaks to add a memory to the family.

**Why did my tool leave nothing behind?**<br>
It had nothing to remember. That happens to a hoe that only tilled soil, for example. Swords and spears only remember the mobs you kill with them, and nothing counts in creative mode.

**Can I lose a Keepsake?**<br>
It doesn't burn, not even in lava, and one that falls out of a broken tool waits there until someone picks it up. Explosions and the void still destroy it.

**Can I update my world to a newer version of Minecraft?**<br>
Yes, your tools and Keepsakes keep their memories, also when you come from 1.20.1.

**Can I repair an heirloom?**<br>
Yes, with an anvil or Mending. Two tools in a crafting grid make a new tool, without memories.

<a name="retire"></a>**My tool never breaks. Can I still pass it on?**<br>
Yes, you can retire it. Put it in a crafting grid on its own, and you get its Keepsake. The tool is gone, just like when it breaks. This works once you've used it as many times as it has durability, such as 1,561 blocks for a diamond pickaxe, and the tooltip tells you when it's ready. It also helps with hoes, because harvesting doesn't wear them out.

**Does it work with tools from other mods?**<br>
Yes, if they're in Minecraft's own item tags, such as `minecraft:pickaxes`. Machines can wear out a tool too: when a Deployer from Create breaks one, its Keepsake drops in front of it.

**Which languages does it have?**<br>
English, Brazilian Portuguese, Dutch, French, German, Russian, Simplified Chinese and Spanish.

**Why is the mod's id `toolheirlooms`?**<br>
Another mod already uses `heirlooms`. This way, you can have both.

<a name="building"></a>
<img src="branding/headers/building.gif" alt="Building from source" width="100%">

You need Java 25 to run Gradle, and Java 17 and 21 for the older versions of Minecraft. Gradle downloads those itself if they're missing. On Windows, use `gradlew.bat` instead of `./gradlew`.

| Command | What it does |
| --- | --- |
| `./gradlew build -Pmc=1.20.1` | Makes the jars for one Minecraft version, in `<loader>/build/libs` |
| `./gradlew :fabric:runClient -Pmc=1.20.1` | Starts the game with the mod |
| `python3 test/servertest.py --accept-eula` | Wears out tools on a real server, for every version and loader |
| `python3 test/jartest.py --accept-eula` | Tests the finished jars on servers for every Minecraft version, with worlds from the last release and from 1.20.1 |
| `python3 test/clienttest.py --accept-eula` | Plays the real game, alone and with two players on a server. Needs Linux with Xvfb |

The versions are the files in [`versions/`](versions). Without `-Pmc`, you get the newest one.

| Folder | What is in it |
| --- | --- |
| `common` | The mod itself |
| `fabric`, `forge`, `neoforge` | How each loader starts it |
| `<project>/src/main` | What is the same in every version of Minecraft |
| `<project>/src/from_1.21`, `before_26.1`, … | What is only for some of them |

**Publishing:** the [Publish to CurseForge](.github/workflows/publish-curseforge.yml) workflow builds every version and uploads it to CurseForge. You start it by hand, from the Actions tab. It needs a repository secret named `CURSEFORGE_TOKEN` (a [CurseForge API token](https://legacy.curseforge.com/account/api-tokens)) and a repository variable named `CURSEFORGE_PROJECT_ID` (the number on the mod's CurseForge page). Before a release, raise `mod_revision` in [`gradle.properties`](gradle.properties) and write what's new in the [changelog](CHANGELOG.md). [`releases.json`](releases.json) keeps track of what was uploaded.

**Branding:** the images are drawn in code too. See [`branding/`](branding).

<a name="support"></a>
<img src="branding/headers/support.gif" alt="Support" width="100%">

Found a bug, or have an idea? Open an [issue](https://github.com/ISenseHostility/Heirlooms/issues). For a bug, please include your Minecraft and loader versions, and your `latest.log`.

<img src="branding/footer.gif" alt="Happy mining. Psst: be nice to your tools. They remember." width="100%">

<div align="center">

© 2026 ISenseHostility, under the [MIT License](LICENSE)

</div>
