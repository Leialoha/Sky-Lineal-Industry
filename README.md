<p align="center">
  <img src="docs/icon/icon-512.png" alt="Sky-Lineal Industry, over a white cloud in a golden sky" width="192">
</p>

# Sky-Lineal Industry

Build, live and travel in the sky. Sky-Lineal Industry is a NeoForge mod about clouds you can stand on, build on and take with you, and the machines that keep them running.

The mod is in alpha. Expect bugs and changes, and back up worlds you care about.

## Requirements

- Minecraft 26.3 or 26.4
- NeoForge for that version, on both the client and the server

[Curios](https://modrinth.com/mod/curios) is optional: with it, the Harness goes in a belt slot instead of the chestplate slot. The clouds also support [Iris](https://modrinth.com/mod/iris) shader packs.

## Getting your first cloud

1. Craft a **Bottle Rocket** from a glass bottle, a string and 2 firework rockets with flight duration 3.
2. Fire it from high up, at y 112 or above. It climbs 80 blocks, catches a cloud and drops a **Cloud in a Bottle**. From lower down you only get the glass bottle back.
3. Use the Cloud in a Bottle under open sky. It launches you up, and a cloud of your own forms under you.

After that, a Cloud in a Bottle launches you back up to your cloud. Use glass bottles on any cloud to get more of them.

## Features

### Your cloud

- It's solid from above, and you can jump up through it from below. Landing on it takes 80% off fall damage.
- When it's packed away, everything built on it is saved and comes back with it, block for block.
- **Cloud Boots** launch you without a bottle: hold jump until the bar is full. They also save you when you fall off a cloud.
- The **Cloud Condenser** grows your cloud. Expansion Upgrades make it grow further, and Density Upgrades let it carry more weight.

### Building in the sky

Blocks on and around clouds have weight. Heavy ones sink through, and overhangs hold only as far as their material is strong enough. Overloaded blocks crack before they break, and unsupported platforms fall as one piece.

While you hold a block near a cloud, the outline is yellow if the spot is risky and red if something would break. Hold a spyglass to see the stress on a build.

### Sky Hooks, ziplines and balloons

- Put **Rope** on a **Harness** and wear it, then right-click a **Sky Hook** to hang from it. Jump climbs, sneak lowers you, and the movement keys swing you.
- To unclip, stand on the ground or a cloud and sneak and right-click the hook.
- Use a **Tethering Cable** on two hooks to make a zipline. Copper hooks can't hold one.

| Sky Hook | Cables | Longest cable |
|---|---|---|
| Copper | 0 | |
| Iron | 1 | 20 blocks |
| Diamond | 2 | 32 blocks |

- Tie on up to 5 **balloons** to lower your gravity. With all 5 you can fly while you're clipped to a hook or cable, as far as your rope reaches. Unclipped, more than 2 pop one by one.

### Wind power

Use an **Empty Breeze Transformer** on a Breeze to catch it. It then makes wind, which passes between touching machines and along Tethering Cables.

| | Wind |
|---|---|
| Breeze Transformer | Makes 8 |
| Cloud Condenser | Uses 2, and 1 more for each upgrade |
| Channeled Winds | Uses 1 |

Spare wind charges Cloud Boots in the Transformer, or while you wear them clipped to a powered hook or cable. If a grown cloud runs short of wind, it packs itself away after a countdown.

### Visiting and traveling

- Only you can stand on your cloud, until you add players in **Channeled Winds**. Each one can either visit, or visit and build.
- Use a **Wind in a Bottle** on a player to invite them. They have 30 seconds to click the message, and return to where they came from when they jump off.
- While you stand on your cloud, small copies of the clouds you can visit float around you. Aim at one and use a Cloud in a Bottle or a full Cloud Boots jump to travel there. Both clouds need a running Channeled Winds, and yours needs 4 spare wind.
- Channeled Winds can also move your cloud to **the clouds**, a dimension without ground where the sun never sets, and back. That needs 8 spare wind.

## Settings

Change them in the mod list's config screen, or in the `config` folder:

- `sli-synced.toml` has the server's settings, such as the height where the sky starts (`skyHeight`, 192 by default) and how strong each material is.
- `sli-client.toml` has your own, such as whether wind moves the clouds.

Data packs can set the weight of blocks with the `sli:cloud_weight` data map.

Operators can use `/sli platform create`, `dissolve` and `list` to manage clouds.

## Building the mod

You need Java 25, and access to the `lapi` submodule, which holds the publishing plugin.

```bash
git submodule update --init lapi
./gradlew build
```

The jars end up in `versions/<minecraft version>/build/libs`. The game tests also need the `testkit` submodule:

```bash
git submodule update --init testkit
./gradlew :26.3:runGameTestClient
./gradlew :26.4:runGameTestServer
```

## Publishing a release

1. Set `mod_version` and `mod_release_type` in `gradle.properties`, and describe the changes in `changelog.md`. Each list item becomes one update note.
2. Run the game tests. The release workflow doesn't.
3. Publish a GitHub release with the tag `v` and that version, such as `v0.1.0`.

`.github/workflows/publish.yml` then builds every version, adds the jars to the release and tells the update server. The repository needs two secrets:

- `LAPI_DEPLOY_KEY`: a deploy key that can read `theLeialoha/lapi`
- `MOD_UPDATE_KEY`: a key of the update server that may update `sli`

## License

[GPL-3.0-only](LICENSE)
