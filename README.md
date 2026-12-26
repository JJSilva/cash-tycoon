# Cash Tycoon

A small tycoon game for Minecraft Paper servers. Claim a base, earn cash, and step on pads to buy droppers, walls and a money vault that appear around you.

![A 12-level Cash Tycoon tower](docs/tower.jpg)

> **Only tested on Minecraft Java Edition 26.3**, using Paper 26.3 (build 278) and Java 25. Other versions may not work. Testing used automated checks and a simulated player on a real server.

## Dependencies

Cash Tycoon needs a Paper 26.3 server and Java 25 or newer. **It doesn't require any other plugins.**

These are the plugins it was tested alongside. All are optional:

| Plugin | Version tested | What it's for |
|---|---|---|
| [WorldEdit](https://modrinth.com/plugin/worldedit) | 7.4.6 | Building and editing the map |
| [WorldGuard](https://modrinth.com/plugin/worldguard) | 7.0.22 | Protecting the rest of the map (requires WorldEdit) |
| [LuckPerms](https://luckperms.net) | 5.5.95 | Giving players admin permissions |
| [Geyser](https://geysermc.org) | 2.12.2 (build 1352) | Letting Bedrock players connect |
| [Floodgate](https://geysermc.org) | 2.2.5 (build 143) | Letting Bedrock players join without a Java account |

They all loaded together, but playing from Bedrock Edition hasn't been tested.

## Play

- **Light blue pad:** claim the base (one per player)
- **Green pads:** buy an upgrade
- **Emerald pad:** collect your cash (there's one on every level)
- **Magenta pad:** buy the next level
- **Iron pad:** elevator. Jump to go up, sneak to go down. There are stairs too
- `/tycoon home`: go back to your base
- `/tycoon level <number>`: go to one of your levels

Bases earn only while their owner is online. Progress is saved.

### Levels

Fill the ground floor and you can buy Level 2, then Level 3, and so on. Each level adds four droppers that cost more and earn more. Levels stack to the top of the world, which is 63 levels in a default flat world. After that you can buy Overdrives forever, each adding 10% to your income.

| Ground floor | Inside a level |
|---|---|
| ![Ground floor](docs/ground.jpg) | ![Inside Level 2](docs/level.jpg) |

![Four levels with two sides removed](docs/cutaway.jpg)

*These pictures are 3D renders of the exact blocks the plugin placed on a test server, not in-game screenshots. The last one has two sides removed to show the inside.*

## Set up

1. Download `CashTycoon-<version>.jar` from the [latest release](https://github.com/JJSilva/cash-tycoon/releases/latest).
2. Put the jar in your server's `plugins` folder and restart.
3. Stand in an open area and run `/tycoon create base1`. A 21x21 base is built around you.
4. Make more bases with centers at least 21 blocks apart. Keep the sky above them clear, because levels build upward.

**Updating from an older version:** stop the server, replace the old jar and start it again. Progress is kept, and the new settings are added to the end of your `config.yml`.

## Admin commands

These need the `tycoon.admin` permission, which operators have by default. It also allows building inside any base.

| Command | What it does |
|---|---|
| `/tycoon create <name>` | Build a base where you stand. Add `force` to erase blocks in the way |
| `/tycoon list` | List bases and owners |
| `/tycoon give <player> <amount>` | Give cash to a base owner |
| `/tycoon redraw <base>` | Rebuild a base's blocks, keeping progress |
| `/tycoon reset <base>` | Wipe the owner and progress. No confirmation |
| `/tycoon delete <base>` | Forget a base and its progress. Blocks stay. No confirmation |
| `/tycoon reload` | Reload `config.yml` |

## Customize

Prices, income, blocks, pad positions and upgrades are all in `plugins/CashTycoon/config.yml`. Copy an upgrade section and change its name, price, blocks and position to add another. The `levels` section sets how fast prices and income grow, and which blocks the levels use. Then run `/tycoon reload`. If there is a mistake, the plugin reports it and keeps the old settings.

## Build

You only need this if you want to change the code. GitHub Actions builds every push, and publishes a release when the `version` in `resources/plugin.yml` changes on `main`.

To build it yourself, with JDK 25 and a [Paper 26.3](https://papermc.io/downloads/paper) jar:

```bash
./build.sh path/to/paper-26.3.jar
```

The first build downloads Minecraft's server files through Paper. The plugin lands in `build/`.

## License

[MIT](LICENSE)
