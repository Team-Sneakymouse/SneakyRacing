# SneakyRacing

Paper plugin for placeable **racing rings** — glowing circular checkpoints that racers pass through while wearing racing goggles.

## Features

- Configurable ring types (tint, scale, respawn timer, commands)
- Place by right-clicking with a ring item (consumes the item)
- Rings are persistent `ItemDisplay` entities (move / rotate / scale / delete with existing display tools)
- Visible only while wearing racing goggles (helmet with plugin PDC tag)
- Per-player hide on cross + configurable respawn timer
- Crossing runs console commands with `{player}`, `{world}`, `{player_x|y|z}`, `{ring_x|y|z}` placeholders

## Commands

| Command | Permission | Description |
|---------|------------|-------------|
| `/sneakyracing reload` | `sneakyracing.command.reload` | Reload config and refresh ring tint from type ids (scale unchanged) |
| `/sneakyracing give ring <type> [player] [amount]` | `sneakyracing.command.give` | Give placeable ring items |
| `/sneakyracing give goggles <high\|middle\|low> [player] [amount]` | `sneakyracing.command.give` | Give racing goggles (eye height) |
| `/sneakyracing settype <type>` | `sneakyracing.command.settype` | Set type of rings within 5 blocks (resets scale to type default) |

Ring types control permanence with `permanent: true` (the default when omitted). Set `permanent: false` for temporary rings, which are removed on `/sneakyracing reload` and on server stop. No placement permission is required for permanent rings.

Permanence is saved when a ring is placed; changing configuration or using `settype` does not retroactively change existing rings. Existing rings retain their saved permanence. Replace a ring to apply a new permanence setting.

## Duel Disk card bonuses

SneakyCardGames (optional) says who has which card combo on. Rings have no race to sign up for, so `service/Heats` works one
out: goggles wearers who go through the same ring within 15 seconds race each other, and whoever is back at that ring after at
least 3 others, or goes through a ring of type `finish`, is in. Nothing is timed or saved beyond that.

- **Photo Finish**: a win by less than a second, for the winner with the combo, hangs a picture with both faces over that
  ring until midnight, the server stops or staff switch the combo off.
- **The Blue Shell**: once a race, 15 seconds in or later, the last one's shell flies to the first in 3 seconds and turns them
  round once.

## Config

See `src/main/resources/config.yml` for `corrections` (diameter / yaw) and `rings` type definitions.

## Build / test

```bash
./gradlew check          # tests + publish preflight
./gradlew runServer      # local Paper 26.2 (+ pinned SneakyUtils into run/plugins)
```

Requires a git checkout with at least one commit (version is derived from `HEAD`).

Local `run/` should be a symlink to a native filesystem path (e.g. `~/.cache/sneakyracing-run`). Paper 26.2 world COW/file locks break on NTFS/FUSE mounts such as `/mnt/files`.

Gradle writes under `~/.cache/SneakyRacing-gradle-build` for the same reason. A leftover repo `build/` on FUSE is unused; delete it if it appears. If `./gradlew check` fails deleting `test-results`, run `./gradlew --stop` and retry.

`./gradlew runServer` downloads the SneakyUtils version pinned in `build.gradle.kts` from `maven.sneakyrp.com` and stages it under `run/plugins` (stale hand-copied jars are removed first).

## Runtime dependency

Requires **SneakyUtils** on the server (`paper-plugin.yml` load `BEFORE`).

## Item model

Rings use CraftEngine / resourcepack id `lom:racing_ring` with CMD tint color index 0.
