# RNR Concrete Flow

RNR Concrete Flow is a server-side compatibility addon for
[Roads and Roofs TFC](https://www.curseforge.com/minecraft/mc-mods/roads-and-roofs-tfc)
on Minecraft 1.20.1 Forge and Minecraft 1.21.1 NeoForge.

It keeps the immersive concrete-road workflow while making large road projects
less wasteful and easier to build on slopes.

## Features

- Fills up to 25 nearest connected road foundations from one concrete bucket.
- Lets additional concrete extend an existing connected wet-concrete area.
- Empties one RNR metal bucket when a first pour or refill can fill 1–25 new
  foundations. A click with no new foundations leaves the bucket full.
- Refills wet roads at 40 mB per newly reserved block from TFC barrels and other containers
  that support partial draining, preserving their unused concrete.
- Limits every normal refill click to 1,000 mB. Large containers can be clicked
  repeatedly while retaining their unused concrete.
- Uses breadth-first spreading, so blocked branches do not waste concrete.
- Follows cardinally connected foundations and descends stepped slopes.
- Never climbs upward, crosses gaps, or force-loads chunks.
- Uses RNR's original 10-tick spread interval by default.
- Lets RNR road blocks resist landslides with one horizontal support when they
  also have support below.
- Lets concrete powder process in a TFC barrel containing excess water.

The powder-to-concrete ratio comes from the loaded RNR recipe.

| Minecraft | Stock recipe per powder | Powder for 6,400 mB in a barrel with 10,000 mB water |
| --- | ---: | ---: |
| 1.20.1 | 100 mB | 64 |
| 1.21.1 | 200 mB | 32 |

On 1.21.1, 64 powder in 10,000 mB water yields 10,000 mB concrete and leaves 14 powder.
The unused water is discarded because a TFC barrel cannot contain two fluids.

## Requirements

| Minecraft | Loader | Java | RNR | TFC |
| --- | --- | ---: | --- | --- |
| 1.20.1 | Forge 47.4.15 or newer for 1.20.1 | 17 | 0.2.1–0.2.x | 3.2.15–3.2.x |
| 1.21.1 | NeoForge 21.1.234 | 21 | 1.0.4 | 4.2.11–4.2.16 |

Install the JAR for your loader and the upstream mods' required dependencies.
The 1.21.1 first pour on a dry foundation follows the loaded RNR block modification recipe.
With the stock recipe a barrel spends 1,000 mB even on a short first pour.

The addon is required on the logical server. Clients may connect without it.
Install it on the client as well when playing singleplayer.

## Configuration

The loader creates `rnr_concrete_flow-server.toml` in the world's `serverconfig`
directory.

| Option | Default | Description |
| --- | ---: | --- |
| `enableConnectedConcreteFlow` | `true` | Enables connected 25-block concrete spreading. |
| `concreteSpreadIntervalTicks` | `10` | Delay between waves, from 1 to 1200 ticks. |
| `enableSingleSideRnrRoadSupport` | `true` | Allows one horizontal support to stabilize RNR landslide blocks. |
| `enablePartialConcreteMixing` | `true` | Allows concrete mixing with excess barrel water. |

Changing `enableConnectedConcreteFlow` to `false` cancels active custom flow
tasks and restores RNR's original behavior for future scheduled ticks.

## Extending wet concrete

Right-click a connected wet-concrete road block with a fluid container holding
RNR concrete. Existing wet blocks form a free starting area; only newly filled
foundations consume concrete.

- The RNR metal bucket empties for 1 to 25 new foundations.
- Containers supporting partial drains spend 40 mB per new foundation.
- A normal right-click uses at most 1,000 mB (25 blocks).
- On Forge, an ordinary second click with an RNR concrete bucket on a wet road
  or a reserved foundation keeps the bucket full when the road is already paid
  for. The server also prevents a concrete source beside the clicked face.
- Sneak-right-click skips the addon's road refill. On Forge, using a filled RNR
  metal bucket on top of a wet road while sneaking places a concrete source and
  empties the bucket. On dry base course, Forge follows the installed RNR
  version's Shift interaction, including on reserved foundations.
  On NeoForge, the addon blocks ordinary source placement
  against wet roads and reserved foundations. A sneak-click there keeps the
  concrete bucket full.
- A TFC barrel keeps its unused concrete, including amounts below 40 mB.
- Both kinds of container retain their contents when there is nothing new to fill.

For example, 100 mB fills two blocks and leaves 20 mB. Each normal click with a
10,000 mB TFC barrel can fill at most 25 blocks, so a full barrel takes up to
ten clicks.

## Building

```text
./gradlew build
```

Windows:

```powershell
.\gradlew.bat build
```

Release and sources JARs are written to `build/libs`.

For the NeoForge project, use Java 21 and Gradle 8.14.4:

```text
gradle -p neoforge clean build runGameTestServer
```

The NeoForge release and sources JARs are written to `neoforge/build/libs`.

## Compatibility and updates

The mod uses narrowly scoped mixins against RNR and TFC. Each supported RNR
update must be tested before widening the dependency range. See
[`docs/TESTING.md`](docs/TESTING.md) for the automated Forge GameTests and manual
acceptance scenarios. The [compatibility roadmap](docs/COMPATIBILITY-ROADMAP.md)
lists the proposed Forge and NeoForge targets and the criteria for adding them.

Security issues should be reported privately as described in
[`SECURITY.md`](SECURITY.md).

An in-progress pour is intentionally not persisted across a server crash. All
already placed wet concrete remains in the world, but unused capacity from that
bucket is lost.

## Credits

- Roads and Roofs TFC by Therighton and contributors.
- TerraFirmaCraft by Dries007 and contributors.

This addon is independent and is not an official Roads and Roofs TFC project.
No RNR or TFC assets are redistributed.

## License

[MIT](LICENSE)
