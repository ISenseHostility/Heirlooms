# Heirlooms

**When a tool breaks, it leaves behind a keepsake that remembers what you used it for.** Craft the keepsake with a new tool to pass on a small bonus.

1. Use a pickaxe, axe, shovel, hoe, sword or spear until it breaks. Its tooltip shows what you've used it on the most.
2. It drops a **Keepsake**, which remembers that one block or mob.
3. Craft the Keepsake with a new tool of the same kind, of any material. That tool is now an heirloom.

| The old tool was mostly used to | The new tool gets |
| --- | --- |
| Mine a block | +5% mining speed on that block |
| Kill a mob | +0.5 damage to that mob |
| Harvest a ripe crop (hoes) | +10% chance of one extra crop from that plant |

When the heirloom breaks, the next tool inherits its memories and adds one. Memories of the same thing add up. A family goes up to the **5th generation**, with four memories. After that, every new memory replaces the oldest one.

## Good to know

- A tool only inherits once, so you can't add a second Keepsake to an heirloom.
- The new tool keeps its own enchantments, damage and name. An heirloom keeps its memories when you upgrade it to netherite.
- Repairing two tools together in a crafting grid makes a new tool, without memories. Use an anvil instead.
- A tool that has nothing to remember, like a hoe that only tilled soil, leaves nothing behind.
- Swords and spears only remember mobs. Only kills with the tool itself count, and nothing counts in creative mode.
- Tools from other mods work if they're in Minecraft's own item tags, such as `minecraft:pickaxes`.

## Installation

| Minecraft | Fabric | Forge | NeoForge |
| --- | :-: | :-: | :-: |
| 26.4, 26.4.1 | ✅ | ✅ | ✅ |

Both the server and the players need the mod. On Fabric it also needs [Fabric API](https://modrinth.com/mod/fabric-api).

The mod id is `toolheirlooms`, because another mod already uses `heirlooms`.

## Building from source

Needs Java 25. The jars end up in `<loader>/build/libs/`.

```bash
./gradlew build
```

This tests the mod on a real server for every loader:

```bash
python3 test/servertest.py --accept-eula
```

## License

[MIT](LICENSE)
