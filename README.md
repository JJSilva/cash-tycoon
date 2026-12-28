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
- `/tycoon ride`: ride a bike at the [velodrome](#velodrome)

Bases earn only while their owner is online. Progress is saved.

### Levels

Fill the ground floor and you can buy Level 2, then Level 3, and so on. Each level adds four droppers that cost more and earn more. Levels stack to the top of the world, which is 63 levels in a default flat world. After that you can buy Overdrives forever, each adding 10% to your income.

| Ground floor | Inside a level |
|---|---|
| ![Ground floor](docs/ground.jpg) | ![Inside Level 2](docs/level.jpg) |

![Four levels with two sides removed](docs/cutaway.jpg)

*These pictures are 3D renders of the exact blocks the plugin placed on a test server, not in-game screenshots. The last one has two sides removed to show the inside.*

## Velodrome

![The velodrome with its roof and front wall cut away](docs/velo-cutaway.jpg)

An indoor cycling track you can ride, modeled on the [VELO Sports Center](https://www.dignityhealthsportspark.com/about/venues/velodrome) in Carson, California. It is built at one block per meter: a 250 m wooden track, 7 m wide, banked 45 degrees in the turns.

Stand where the middle should go and run `/tycoon create <name> velodrome`. It needs a clear, flat 113x89 area, 19 blocks high. Anyone can ride; it isn't part of a base and doesn't earn cash.

**To ride,** walk in through the front doors and right-click a parked bike, or run `/tycoon ride` from anywhere.

| Key | What it does |
|---|---|
| W / S | Pedal / brake |
| A / D | Steer down / up the banking. Diving gains speed, climbing costs it |
| Sprint | Go faster, up to about 45 mph |
| Sneak | Get off |

Laps are timed from the finish line, and your best is kept until you get off. Your view turns with the track; set `velodrome-turn-camera: false` in `config.yml` if you'd rather steer it yourself.

| Inside | Bikes |
|---|---|
| ![Inside the velodrome](docs/velo-inside.jpg) | ![Parked bikes](docs/velo-parked.jpg) |

The track's size and turn banking are the real figures. The banking on the straights (13 degrees), the length of the straights and the outside of the building are estimates.

## Set up

1. Put the plugin jar in your server's `plugins` folder and restart.
2. Stand in an open area and run `/tycoon create base1`. A 21x21 base is built around you.
3. Make more bases with centers at least 21 blocks apart. Keep the sky above them clear, because levels build upward.

**Updating from an older version:** stop the server, replace the old jar and start it again. Progress is kept, and the new settings are added to the end of your `config.yml`.

## Admin commands

These need the `tycoon.admin` permission, which operators have by default. It also allows building inside any base.

| Command | What it does |
|---|---|
| `/tycoon create <name>` | Build a base where you stand. Add `force` to erase blocks in the way |
| `/tycoon create <name> velodrome` | Build a velodrome around you. `force` works here too |
| `/tycoon list` | List bases, owners and velodromes |
| `/tycoon give <player> <amount>` | Give cash to a base owner |
| `/tycoon redraw <name>` | Rebuild a base's or velodrome's blocks, keeping progress |
| `/tycoon reset <base>` | Wipe the owner and progress. No confirmation |
| `/tycoon delete <name>` | Forget a base and its progress, or a velodrome. Blocks stay. No confirmation |
| `/tycoon reload` | Reload `config.yml` |

## Customize

Prices, income, blocks, pad positions and upgrades are all in `plugins/CashTycoon/config.yml`. Copy an upgrade section and change its name, price, blocks and position to add another. The `levels` section sets how fast prices and income grow, and which blocks the levels use. Then run `/tycoon reload`. If there is a mistake, the plugin reports it and keeps the old settings.

## Build

With JDK 25 and a [Paper 26.3](https://papermc.io/downloads/paper) jar:

```bash
./build.sh path/to/paper-26.3.jar
```

The first build downloads Minecraft's server files through Paper. The plugin lands in `build/`.

## License

[MIT](LICENSE)
