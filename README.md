# Cash Tycoon

A small tycoon game for Minecraft Paper servers. Claim a base, earn cash, and step on pads to buy droppers, walls and a money vault that appear around you.

Built for **Paper 26.3** and **Java 25**. This is an early version (0.1.0), tested with automated checks and a simulated player.

## Play

- **Light blue pad:** claim the base (one per player)
- **Green pads:** buy an upgrade
- **Emerald pad:** collect your cash
- `/tycoon home`: go back to your base

Bases earn only while their owner is online. Progress is saved.

## Set up

1. Put the plugin jar in your server's `plugins` folder and restart.
2. Stand in an open area and run `/tycoon create base1`. A 21x21 base is built around you.
3. Make more bases with centers at least 21 blocks apart.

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

Prices, income, blocks, pad positions and upgrades are all in `plugins/CashTycoon/config.yml`. Copy an upgrade section and change its name, price, blocks and position to add another. Then run `/tycoon reload`. If there is a mistake, the plugin reports it and keeps the old settings.

## Build

With JDK 25 and a [Paper 26.3](https://papermc.io/downloads/paper) jar:

```bash
./build.sh path/to/paper-26.3.jar
```

The first build downloads Minecraft's server files through Paper. The plugin lands in `build/`.

## License

[MIT](LICENSE)
