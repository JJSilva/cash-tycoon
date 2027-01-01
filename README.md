# Cash Tycoon

A small tycoon game for Minecraft Paper servers. Claim a base, earn cash, and step on pads to buy droppers, walls and a money vault that appear around you. Then spend it in the shop on food, weapons, houses, castles and things you can fly.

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
- `/tycoon ocean`: go back to your [ocean mine](#ocean-ore-mine)
- `/board`: play [Block Barons](#block-barons), a board game out at sea

Bases earn only while their owner is online. Progress is saved.

### Levels

Fill the ground floor and you can buy Level 2, then Level 3, and so on. Each level adds four droppers that cost more and earn more. Levels stack to the top of the world, which is 63 levels in a default flat world. After that you can buy Overdrives forever, each adding 10% to your income.

| Ground floor | Inside a level |
|---|---|
| ![Ground floor](docs/ground.jpg) | ![Inside Level 2](docs/level.jpg) |

![Four levels with two sides removed](docs/cutaway.jpg)

*The pictures in this section are 3D renders of the exact blocks the plugin placed on a test server, not in-game screenshots. The last one has two sides removed to show the inside.*

## Shop

Press **Escape** and click **Shop**, or type `/shop`. It spends the cash you've collected at your base.

![The Shop button in the pause menu](docs/shop.jpg)

| Section | What's in it |
|---|---|
| Food | Bread to enchanted golden apples |
| Weapons & Armor | Swords, axes, bows, tridents, armor and tools. No guns |
| Blocks | Building blocks in stacks |
| Houses | 20 houses, from a $500 tent to a $1M villa |
| Forts & Mansions | 17 big builds, from a $5,000 watchtower to a $100M [emerald pyramid](#emerald-pyramid-mansion), including a [velodrome](#velodrome) you can ride in |
| Vehicles | Motorcycle, car, sports car, monster truck, jet ski, submarine, helicopter and airplane |
| Mining | A trip to an [ocean ore mine](#ocean-ore-mine), where ores pay cash |

**Buildings:** hold the deed and an outline shows where it will go. Green means it fits. Right-click to build, with the front facing you. It won't build over a tycoon base, a velodrome or other blocks in the way. A finished building is ordinary blocks, so other players can break it unless you protect it, for example with WorldGuard.

**Moving or deleting a building:** open the Shop, click **My Buildings** (or type `/shop mine`) and pick one.

- **Move** is free. You get a paper that works like the deed: hold it to see the outline, then right-click. Everything inside comes along, including chest contents and anything you added or broke. Paintings, item frames and animals don't.
- **Delete** removes the building and puts the ground back. There is no refund. Empty the chests first, or it refuses. Blocks you added yourself stay behind.

Buildings put down with version 0.3.0 aren't on anyone's list. An admin can add one by looking at it and typing `/tycoon adopt <player>`, or with the spyglass button in My Buildings. The plugin works out which building it is. It can't know what the ground was like before, so if you move or delete it, the hole is filled to match the ground around it.

**Your own buildings:** put a building file in `plugins/CashTycoon/custom` and run `/tycoon reload`. It shows up in the shop with the others. The file stays on your server, and the file name (small letters, numbers, `-` and `_`) is the building's id:

```yaml
name: Garden Shed
icon: OAK_DOOR
price: 500
big: false        # true puts it under Forts & Mansions instead of Houses
width: 5          # west to east
depth: 4          # north to south, with the front on the south side
blocks:           # block|x,y,z,length  Each run goes east. y 0 is the ground
  - 'minecraft:oak_planks|0,0,0,5 0,0,1,5 0,0,2,5 0,0,3,5'
```

A file with a mistake is skipped, and the reason is shown when you reload. Before changing a file, delete the copies that are already standing, because the plugin compares them to the file. Don't remove a file while its building is still standing, or it can't be moved or deleted until the file is back.

**Vehicles:** right-click the ground or water to place one, right-click it to get in, and sneak to get out. Hit your own vehicle to pick it back up.

| Vehicle | How to drive it |
|---|---|
| Motorcycle | Forward and back, steer by looking. Quick, and turns the tightest |
| Car | Forward and back, steer by looking |
| Sports car | Drives like the car, but nearly twice as fast |
| Monster truck | Drives like the car, and climbs ledges 2 blocks high |
| Jet ski | Forward and back, steer by looking. Water only |
| Submarine | Goes where you look, jump to rise. Deep water only |
| Helicopter | Jump to rise, look where you want to go and hold forward |
| Airplane | Hold forward to speed up, then look up to take off |

Everything with wheels drives up 1-block steps, so hills are fine. They don't float.

No water on your map? The shop also sells a Jet Ski Lake and a Submarine Tank.

![Some of the buildings](docs/buildings.jpg)

![Flying the airplane](docs/airplane.jpg)

**Bedrock and PlayStation players** (through Geyser) should type `/shop`, because the pause menu button is for Java Edition. Geyser doesn't show the vehicle models, so they'll see a minecart with a colored block in it. This comes from reading Geyser's code and hasn't been tried on a console.

## Ocean Ore Mine

![The ocean ore mine, with a handwritten note that it pays $96 million in all](docs/ocean-mine.jpg)

Buy it in the Shop under **Mining** for $25M, and it takes you straight to a 20x20x20 block of ore in the middle of the ocean. Every ore you mine goes straight to your cash. **Bring a pickaxe.**

| Block | Pays | In each mine |
|---|---|---|
| Diamond ore | $1,000,000 | 40 |
| Iron ore | $100,000 | 400 |
| Coal ore | $10,000 | 1,600 |
| Stone | $0 | 5,960 |

A whole mine pays $96M. The blocks don't drop items, because they pay cash instead.

- It's your own block, and nobody else can mine it. Ladders on two sides go to the top, and falling doesn't hurt.
- **Going back and forth is free.** The pause menu's Shop screen and the front page of `/shop` both have **Go to My Base** and **Go to My Ocean Mine** buttons. `/tycoon home` and `/tycoon ocean` do the same.
- Buying another one replaces your old block with a fresh one, including anything you hadn't mined.
- The ocean is a separate world called `cashtycoon_ocean`, made the first time someone buys a trip. Your own map isn't touched. Nothing can be built there.

Change the payouts, the amounts or the kinds of ore under `ocean-mine` in `config.yml`, and the price in `shop.yml`.

## Block Barons

![The Block Barons board partway through a game](docs/block-barons.png)

A property-trading board game for 2 to 6 players, on a giant board in the middle of the ocean. Computer players can fill any seat, so you can play alone. It's free, and its money is separate from your tycoon cash.

Go there with `/board`, or **Play Block Barons** in the pause menu's Shop screen or on the front page of `/shop`. Right-click the board, or type `/board` again, for the game menu. **Go home** is in there too. The picture is drawn from a real game, with the signs enlarged.

- **Your turn:** roll the two big dice and your piece walks around the 36 spaces. Passing Home Port pays $250. Doubles go again, but three in a row sends you to the Brig.
- **Buying:** land on a place nobody owns to buy it, or send it to auction for everyone to bid on. After that, anyone who lands there pays the owner rent.
- **Building:** own all 3 places in a district and the rent doubles. Then you can add up to 4 cabins on each, and a tower after that.
- **Ferries and works:** the 3 ferries charge more the more of them you own. The 2 works charge by the dice.
- **Trading:** on your turn, offer any places and cash to another player. Computer players say yes to good offers.
- **Bottles** hold a surprise, good or bad. **Tolls** cost money. The **Storm** blows you to the Brig.
- **The Brig:** roll doubles, use a favor or pay $75 to get out. After the third try you have to pay.
- **Short of money?** Sell buildings or pawn places under **All spaces**. If that isn't enough you're out, and whoever you owe gets everything.
- **Winning:** be the last one left, or be worth the most when someone ends the game early.

One game runs at a time on a server, and it's saved when the server stops. If a player goes offline while others play, the computer takes their turns after 30 seconds.

## Emerald Pyramid Mansion

![The pyramid from the front corner](docs/pyramid.png)

A stepped pyramid made of exactly 1,000,000 blocks, about half of them emerald. Inside are 14 stories of furnished rooms, from bedrooms and libraries to treasure rooms, around a staircase that goes all the way up. Every story opens onto a terrace, and the roof has 29 lit beacons.

It's in the shop under Forts & Mansions, for $100M. It needs a clear, flat 193x207 area and 162 blocks of height. The plugin builds a little every tick so the server keeps running, and shows how far along it is. Moving and deleting work the same way.

*The picture is a 3D render of the design, not an in-game screenshot.*

## Velodrome

![The velodrome with its roof and front wall cut away](docs/velo-cutaway.jpg)

An indoor cycling track you can ride, modeled on the [VELO Sports Center](https://www.dignityhealthsportspark.com/about/venues/velodrome) in Carson, California. It is built at one block per meter: a 250 m wooden track, 7 m wide, banked 45 degrees in the turns.

It needs a clear, flat 113x89 area, 19 blocks high. There are two ways to get one:

- **Buy it:** it's in the shop under Forts & Mansions, for $25M. You place, move and delete it like any other building, and the bikes come along.
- **Create it (admins):** stand where the middle should go and run `/tycoon create <name> velodrome`. It's free, and only admins can break its blocks.

Anyone can ride in either kind. A velodrome doesn't earn cash.

**To ride,** walk in through the front doors and right-click a parked bike, or run `/tycoon ride` from anywhere in the same world.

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

*The pictures in this section are 3D renders too.* The track's size and turn banking are the real figures. The banking on the straights (13 degrees), the length of the straights and the outside of the building are estimates.

## Set up

1. Download `CashTycoon-<version>.jar` from the [latest release](https://github.com/JJSilva/cash-tycoon/releases/latest).
2. Put the jar in your server's `plugins` folder and restart.
3. Stand in an open area and run `/tycoon create base1`. A 21x21 base is built around you.
4. Make more bases with centers at least 21 blocks apart. Keep the sky above them clear, because levels build upward.

**Updating from an older version:** stop the server, replace the old jar and start it again. Progress is kept, and new settings are added to the end of your `config.yml`. The velodrome, the four road vehicles, the emerald pyramid and the ocean mine are added to your `shop.yml` once; change their prices or remove them there.

## Admin commands

These need the `tycoon.admin` permission, which operators have by default. It also allows building inside any base.

| Command | What it does |
|---|---|
| `/tycoon create <name>` | Build a base where you stand. Add `force` to erase blocks in the way |
| `/tycoon create <name> velodrome` | Build a velodrome around you. `force` works here too |
| `/tycoon list` | List bases, owners and velodromes |
| `/tycoon give <player> <amount>` | Give cash to a base owner |
| `/tycoon deed <building> [player]` | Give yourself or a player the deed to any building for free, such as `emeraldmansion`. The names are the ones in `shop.yml` |
| `/tycoon adopt [player]` | Put the older building you're looking at on a player's My Buildings list, or your own |
| `/tycoon redraw <name>` | Rebuild a base's or velodrome's blocks, keeping progress |
| `/tycoon reset <base>` | Wipe the owner and progress. No confirmation |
| `/tycoon delete <name>` | Forget a base and its progress, or a velodrome made with `create`. Blocks stay. No confirmation |
| `/tycoon reload` | Reload `config.yml` and `shop.yml` |

## Customize

Prices, income, blocks, pad positions and upgrades are all in `plugins/CashTycoon/config.yml`. Copy an upgrade section and change its name, price, blocks and position to add another. The `levels` section sets how fast prices and income grow, and which blocks the levels use. Shop items and prices are in `shop.yml` in the same folder. Then run `/tycoon reload`. If there is a mistake, the plugin reports it and keeps the old settings.

## Build

You only need this if you want to change the code. GitHub Actions builds every push, and publishes a release when the `version` in `resources/paper-plugin.yml` changes on `main`.

To build it yourself, with JDK 25 and a [Paper 26.3](https://papermc.io/downloads/paper) jar:

```bash
./build.sh path/to/paper-26.3.jar
```

The first build downloads Minecraft's server files through Paper. The plugin lands in `build/`.

## License

[MIT](LICENSE)
