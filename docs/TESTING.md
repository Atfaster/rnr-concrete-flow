# Release testing

## Release candidate 1.1.0

The 9 December 2026 checks use Java 17 for Forge and Java 21 for NeoForge. The
Forge distribution was built with Forge 47.4.18, RNR 0.2.4 and TFC 3.2.23.
The NeoForge distribution was built with NeoForge 21.1.234, RNR 1.0.4 and
TFC 4.2.16. The sources JARs contain all loader-specific and shared production
Java sources, byte-for-byte equal to the working tree.

| Release JAR | SHA-256 |
| --- | --- |
| `rnr-concrete-flow-1.20.1-1.1.0.jar` | `e9362035bf6fa2bf81873a041448b7b5ca6285af32b2fd3ca98eb4d686b0bdd0` |
| `rnr-concrete-flow-neoforge-1.21.1-1.1.0.jar` | `da8e30e70b4d8a73338b7f2ad2fd8edd83d13286e2cb43d7f9b48af48564ffef` |

Every dependency row in the CI matrix passed a local clean build and JAR
inspection. The seven Forge rows (one per RNR release from 0.2.1 to 0.2.7)
each passed nine unit tests and 22 required GameTests. The two NeoForge rows
(TFC 4.2.11 and 4.2.16) each passed nine unit tests and 24 required GameTests.
Each count came from that run's JUnit XML and fresh GameTest server log.

Each numbered JAR reached `Done` on a dedicated server at both dependency
boundaries and filled 25 of 30 foundations. The Forge servers loaded all three
addon mixins. Both NeoForge servers loaded all five, verified the two barrel
quantities and picked up the overridden concrete ratio after a datapack reload.
All four servers saved and shut down. The earlier two-player bucket acceptance
used the previous version label. Comparing all ZIP entries confirmed identical
classes, mixins and game resources in the respective 1.1.0 artifacts.

### Client acceptance for the numbered JARs

| Minecraft / loader | RNR | TFC | Singleplayer with addon | Addon only on server | Addon on server and client |
| --- | --- | --- | --- | --- | --- |
| 1.20.1 / Forge 47.4.15 | 0.2.1 | 3.2.15 | Passed | Passed | Passed on retry |
| 1.20.1 / Forge 47.4.18 | 0.2.7 | 3.2.30 | Passed | Passed | Passed |
| 1.21.1 / NeoForge 21.1.234 | 1.0.4 | 4.2.11 | Passed | Passed | Passed |
| 1.21.1 / NeoForge 21.1.234 | 1.0.4 | 4.2.16 | Passed | Passed | Passed |

Each run opened a real client. Once the player joined, a test function checked
30 dry foundations and started a scheduled pour at one end. After 320 ticks
it checked all 25 wet blocks and the five remaining dry foundations. Both the
start and pass messages reached the client chat log in all 12 scenarios.
Dedicated runs also recorded the login, server-side road result and logout.
Where installed, the addon matched the distribution SHA-256 in the table above.

One initial Forge 47.4.15 login with the addon installed on both sides
disconnected during the handshake. A new local server with the same JAR and
a longer Forge read timeout completed that case. The cause of the first
disconnect was not established. All client windows and test servers closed.

### Running the Forge matrix

Run both tested dependency boundaries before every release:

```powershell
.\gradlew.bat clean build runGameTestServer --no-daemon `
  -Pforge_version=47.4.15 `
  -Ptfc_curse_file=6656048 `
  -Prnr_curse_file=5852507

.\gradlew.bat clean build runGameTestServer --no-daemon `
  -Ptfc_curse_file=9510317 `
  -Prnr_curse_file=9804192
```

The minimum row uses Forge 47.4.15, RNR 0.2.1 and TFC 3.2.15. The latest
RNR/TFC row uses Forge 47.4.18, RNR 0.2.7 and TFC 3.2.30. CI also runs
RNR 0.2.2/TFC 3.2.20, the release compile pair RNR 0.2.4/TFC 3.2.23,
and RNR 0.2.3, 0.2.5 and 0.2.6 with TFC 3.2.30, all on Forge 47.4.18.

On 9 December 2026, all seven combinations passed local clean builds, nine
unit tests and 14 required Forge GameTests each. The JAR built on the release
compile pair (SHA-256 `2fdd800e2c7c1b32794cc700ae4dbbcb8bcdea865c9ab82c6d70008d32310e95`)
ran on dedicated servers at both boundaries above. Each server applied all
three mixins, filled exactly 25 of 30 foundations and shut down cleanly.
Every file inside this JAR matched the corresponding file in the RNR 0.2.1
candidate used for [manual bucket acceptance](#qualifying-rnr-021-on-forge).

## Automated

- Unit tests pass.
- The release JAR contains `META-INF/mods.toml`, the mixin config, and refmap.
- No RNR, TFC, Minecraft, or Forge classes are bundled into the release JAR.
- `verifyReleaseJar` passes for both dependency combinations.

## Forge GameTest baseline

The two commands above start headless Forge with real RNR, TFC, Patchouli and the addon's mixins. CI runs each pair separately. Each server writes to `run/gametest/<rnr-file>-<tfc-file>/logs/latest.log`. Check the final count of required tests passed. The test classes and the stone road fixture live in `src/gameTest` and are separate from release sources and resources.

Run these checks before widening the dependency range or beginning manual acceptance. The first baseline covers a 30-block road through both the server interaction handler and the upstream scheduled block, interrupted flow, partial refills, overlapping reservations, a TFC barrel recipe and RNR-specific landslide support. Server-player interactions use a survival fake player and the production server interaction method. The fluid balance and the resulting blocks are both observable.

The suite also checks nearest-first branching, stepped descents, a gap, the ordinary TFC limewater recipe and disabling flow during a wave. The config test runs in its own batch. Add a level/chunk unload case when extending the baseline. For candidate dependencies, first run the existing suite and then launch the exact packaged release JAR on a dedicated server. Keep a client without the addon, simultaneous real-player interactions and singleplayer in the manual release matrix. The NeoForge matrix uses the 1.21.1 recipe amounts.

Both local runs on 8 December 2026 used Minecraft 1.20.1, Forge 47.4.18 and Java 17.

| RNR | TFC | JUnit | Required Forge GameTests | Release JAR inspection |
| --- | --- | --- | --- | --- |
| 0.2.2 | 3.2.20 | 9 passed | 11 passed | Passed |
| 0.2.4 | 3.2.23 | 9 passed | 11 passed | Passed |

These baseline game runs used ForgeGradle's dedicated GameTest server.

On both pairs, TFC's startup self-test also logged a missing `minecraft:replaceable` tag for `rnr:fluid/concrete`. The server continued and ran the gameplay suite. The tag diagnostic remains visible in the saved logs for comparison with later RNR versions.

## Packaged 1.0.0 server checks

Compile once on the release compile pair. Run the GameTests on each candidate dependency pair and install the Forge version for each dedicated-server check using the official server installer. Use the same release JAR for each production-mode check. The [test script](../scripts/test_packaged_server.py) requires Python 3.9+, Java 17, the installed Forge directory, an existing accepted server EULA file and the four production mod JARs. Run it from the repository root.

```powershell
python scripts/test_packaged_server.py --forge $forgeInstall --eula $acceptedEula `
  --output $newTestDirectory $releaseJar $rnrJar $tfcJar $patchouliJar
```

Each run creates a fresh world, binds to loopback on an ephemeral port and records the installed mod hashes and console log. The fixture keeps two chunks ticking while the server is empty. After scheduled RNR pouring starts at the end of a 30-block strip, the script checks every position after 320 ticks. It also checks that all three addon mixins applied and that the server stopped cleanly.

The following checks ran on 8 December 2026 on Java 17 with Forge 47.4.18 and Patchouli 1.20.1-85-FORGE. Each production server used the same packaged addon with SHA-256 `9b3d34737530ad9a7e6a2254667e4471b494bd13038ad77d4ea94889e6a7fda0`. Each row represents one tested dependency pair.

| RNR | TFC | JUnit | Required Forge GameTests | Packaged server and all 3 mixins | Road after 320 ticks |
| --- | --- | ---: | ---: | --- | --- |
| 0.2.2 | 3.2.20 | 9 passed | 11 passed | Passed | 25 wet, 5 foundations |
| 0.2.3 | 3.2.30 | 9 passed | 11 passed | Passed | 25 wet, 5 foundations |
| 0.2.4 | 3.2.23 | 9 passed | 11 passed | Passed | 25 wet, 5 foundations |
| 0.2.5 | 3.2.30 | 9 passed | 11 passed | Passed | 25 wet, 5 foundations |
| 0.2.6 | 3.2.30 | 9 passed | 11 passed | Passed | 25 wet, 5 foundations |
| 0.2.7 | 3.2.30 | 9 passed | 11 passed | Passed | 25 wet, 5 foundations |

The TFC development self-test reported the missing `minecraft:replaceable` tag for `rnr:fluid/concrete` on RNR 0.2.6 and 0.2.7.

**Interrupted flows.** A separate dedicated 0.2.7 / 3.2.30 world used an 80-tick wave interval and a ten-block road in a remote chunk. The server stopped after the second block became wet. After restart and 200 ticks, two blocks were wet and eight were still foundations. A second pour reached the same point before its only chunk ticket was removed. The chunk unloaded, remained unloaded for 850 ticks and still had two wet blocks and eight foundations 100 ticks after reloading. The test used an orderly shutdown.

### Qualifying RNR 0.2.1 on Forge

The published 1.0.0 metadata requires RNR 0.2.2 or later. The first experiments on 8 December 2026 used isolated copies of the addon sources before the metal-bucket fix, with the dependency minimums adjusted for each row. All three builds passed JAR inspection. Each packaged candidate started on its own server, applied all three mixins, filled exactly 25 of 30 foundations and shut down cleanly.

| Forge | TFC | RNR | JUnit | Forge GameTests |
| --- | --- | --- | ---: | ---: |
| 47.4.18 | 3.2.20 | 0.2.1 | 9 passed | 11 passed |
| 47.4.18 | 3.2.15 | 0.2.1 | 9 passed | 11 passed |
| 47.4.15 | 3.2.15 | 0.2.1 | 9 passed | 11 passed |

All three candidates also passed the 30-block road check in a singleplayer world and on a dedicated server joined by a Forge client without the addon. Each client received the road result in chat.

After the metal-bucket fix, all three pairs passed clean builds, nine unit tests and all 14 required Forge GameTests. These runs included the first pour on a 17-foundation strip, the refill through wet concrete, repeat clicks with zero new reservations and the exact cost for a TFC barrel. The experimental metadata allowed Forge 47.4.15, TFC 3.2.15 and RNR 0.2.1 as minimums.

One candidate compiled on the last row (SHA-256 `292e58484d7dc6a71848e51b39fd02d117204c7dbdcc92481db9e6fcc039a871`) also ran on all three dedicated servers. Each applied all three mixins, filled the first 25 of 30 foundations and shut down cleanly. On 9 December 2026, a player using a client without the addon on Forge 47.4.15, TFC 3.2.15 and RNR 0.2.1 completed the first pour. The server confirmed 17 wet blocks and one empty bucket, and the client received the pass message. The same player then refilled through one wet block connected to 17 dry foundations. The server verified all 17 additional blocks were wet, the position beyond the strip was air and the player held one empty bucket. The client received the refill pass message.

The last row uses the Minecraft, Forge, RNR and TFC versions from the Exodus TFC 1.2.1 manifest. The isolated test installation also contained Patchouli and the candidate addon. The rest of the pack and its customizations remain outside this result. [Exodus version manifest](https://api.modrinth.com/v2/project/exodus-tfc/version/1.2.1)

### NeoForge stock controls

Two upstream-only dedicated servers ran Minecraft 1.21.1, Java 21, NeoForge 21.1.234 and RNR 1.0.4 with TFC 4.2.11 and 4.2.16 respectively. They included Block Runner 21.1.2, Puzzles Lib 21.1.66 and Patchouli 93. Each server reached `Done` and stopped cleanly.

| Fixture | Observed on both TFC versions |
| --- | --- |
| Start a scheduled pour at the first of 30 supported foundations | Exactly the first four became wet, and 26 remained foundations. |
| 32 powder and 10,000 mB water | All 32 powder and all the water remained. |
| 64 powder and 10,000 mB water | 10,000 mB concrete and 14 powder remained. |

The barrel fixtures started with 9,000 mB and a water bucket in the fluid input slot. Processing the bucket reached 10,000 mB and triggered a real recipe update. These controls establish the upstream behavior used for comparison with the port.

### NeoForge port acceptance

Use Java 21 and Gradle 8.14.4. The commands below select the Modrinth files for TFC 4.2.11 and 4.2.16, respectively. The Forge project uses its own wrapper and Java 17.

```text
gradle -p neoforge clean build runGameTestServer -Ptfc_file=Cvw1rnGv
gradle -p neoforge clean build runGameTestServer -Ptfc_file=zM6ZmilV
```

On 9 December 2026, both combinations passed nine shared unit tests and 16 NeoForge GameTests each. They cover bucket use on 17 and 30 foundations, refills through wet concrete, competing players, barrel accounting, branch order, downhill steps, broken frontiers, the flow toggle, landslides, the mixing toggle and the ordinary TFC limewater recipe. CI checks the success line in the game log because the launcher can return zero after a dependency error.

The packaged Java 21 mod ran on two isolated dedicated servers with the same upstream dependencies as the stock controls. Both reached `Done`, applied four addon mixins, wetted exactly 25 of 30 blocks, produced 6,400 mB from 32 powder and produced 10,000 mB with 14 powder left from 64. The NeoForge production runtime uses named methods. Its release JAR contains the NeoForge descriptor and mixin config. The test classes, test world template and dependency classes are excluded.

Run `scripts/test_packaged_server.py --loader neoforge` with the installed server via `--forge`, an existing accepted EULA, the Java 21 executable, a new output directory and the release and dependency JARs. The check also overrides the concrete recipe on the running server using a test datapack and checks that eight powder at 250 mB per powder produce 2,000 mB.

The 4.2.16 client with the addon opened a singleplayer world and received the successful 25-of-30 road check in chat. A separate client with the five upstream mods and no addon joined the 4.2.16 dedicated server. In that client, a player added 32 powder to 10,000 mB of water and saw 6,400 mB of concrete in the barrel UI. The server confirmed 6,400 mB of `rnr:concrete` and an empty ingredient slot.

With a fresh 10,000 mB barrel and 64 powder, the player reported a full barrel and 14 powder left. The server confirmed 10,000 mB of `rnr:concrete` in the barrel and 14 powder in the player's inventory.

The survival player performed a first pour on 17 dry foundations with an RNR metal bucket. The server confirmed 17 wet blocks and an empty Minecraft bucket. The player then used a second full RNR bucket on a wet road connected to 17 dry foundations. The server confirmed that the origin and all 17 new blocks were wet and that the player held two empty Minecraft buckets.

**Competing metal buckets, pre-fix reproduction.** During the two-client session on TFC 4.2.16, the player saw a concrete source beside the road and picked it up. Three additional GameTests replay the block interaction followed by ordinary item use on the server. They verify the actual bucket ray hits the intended face. The first player has already paid for all 17 foundations. Before the second player's ordinary item use, the second bucket still contains 1,000 mB and the space above the target is air.

| Second player's target | Server result on TFC 4.2.11 and 4.2.16 | Expected |
| --- | --- | --- |
| Wet road feeding the active pour | Concrete source above the road, empty bucket | Air, full bucket |
| Dry foundation reserved by that pour | Concrete source above the foundation, empty bucket | Air, full bucket |
| Ordinary stone | Concrete source above the stone, empty bucket | Concrete source, empty bucket |

The original NeoForge artifact failed the two protected targets and passed the stone control. With the source-placement fix, both TFC endpoints passed clean builds, nine unit tests and all 19 GameTests. The second player's bucket stayed full on both protected targets and the neighboring space remained air. The stone control created a source and returned an empty bucket.

The same packaged JAR (SHA-256 `4a3c194b29021678f9e1a9bce1cfe6694b29d54c941478225ad2b6cfe825f140`) passed the dedicated-server checks at both endpoints, including application of all five mixins.

**Two-client repeat passed on TFC 4.2.16.** Both survival clients joined without the addon, each holding a full RNR bucket and aiming at the same wet block with 17 dry foundations ahead. After one click from each client, the server reported an empty bucket for RnrRoadQB and a full concrete bucket for RnrRoadQA. The original wet block and all 17 new blocks were wet. The space against the clicked face and above the strip was air. The second client briefly displayed a concrete source that disappeared on server correction.

On RNR 1.0.4 with TFC 4.2.16, five separate barrel fixtures tested the stock fluid filters. Both the red steel and blue steel TFC buckets stayed empty in barrels holding 1,000 mB of RNR concrete. Each steel bucket accepted 1,000 mB of water in the control barrels. A wooden TFC bucket accepted all 1,000 mB of concrete. RNR adds concrete to the wooden bucket fluid tag and leaves the two steel bucket tags unchanged.

#### Client checks for the fixed NeoForge JAR

The singleplayer fixture starts a scheduled pour after the integrated server sees the player. The dedicated-server fixture waits for the player to join before starting the same pour. In the five automated client runs, the 25 nearest positions became wet, the last five foundations stayed dry and the connected client received the success message in chat. The dedicated clients without the addon had RNR, TFC and their required dependencies installed.

| Client configuration | TFC 4.2.11 | TFC 4.2.16 |
| --- | --- | --- |
| Singleplayer with the fixed addon | 25 of 30 | 25 of 30 |
| Dedicated server, fixed addon also on client | Joined, 25 of 30 | Joined, 25 of 30 |
| Dedicated server, addon installed only on server | Joined, 25 of 30 | Both clients joined in the earlier manual run and filled 17 new blocks for one bucket |

#### Reproducing a NeoForge interrupted pour

Add `--interrupted-flow` to the existing `scripts/test_packaged_server.py --loader neoforge` invocation. Supply the release JAR, its upstream dependencies and a new output directory for each TFC version. The runner starts an isolated world twice with Java 21. It saves the mod hashes and the logs for both launches in the output directory.

The fixture uses a ten-block strip in a remote chunk and an 80-tick spread interval. The first run stops the server once two blocks are wet. The second run checks every position after 200 ticks, then starts a separate pour and removes the chunk ticket at the same point. A probe first detects the stone floor while the chunk is loaded. After the server reports that the position has unloaded, the probe samples the floor once per tick for 850 ticks. It must never see the floor during that interval. Finally the runner adds the ticket again, checks the road after 100 ticks and starts an uninterrupted ten-block control strip in the same chunk.

The packaged JAR identified above passed with NeoForge 21.1.234 and RNR 1.0.4 on both TFC endpoints.

| Fixture | TFC 4.2.11 | TFC 4.2.16 |
| --- | --- | --- |
| Orderly stop at two wet blocks, restart and wait 200 ticks | 2 wet, 8 dry | 2 wet, 8 dry |
| Remove the ticket at two wet blocks and probe the unloaded chunk | 0 loaded samples out of 850 | 0 loaded samples out of 850 |
| Reload that chunk and wait 100 ticks | 2 wet, 8 dry | 2 wet, 8 dry |
| Uninterrupted control in the same chunk after 840 ticks | 10 wet | 10 wet |

Every server process exited cleanly. Abrupt process termination remains untested by this fixture.

#### Unloading one NeoForge dimension during a pour

The two Gradle commands under [NeoForge port acceptance](#neoforge-port-acceptance) run `unloadOnlyCancelsItsOwnPour` in a headless GameTest world. The test starts five-block pours at identical coordinates in the Overworld and the End. Each pour immediately wets the first block and reserves the other four. The fixture saves the empty End, posts the NeoForge unload event, closes the level and removes it from the server's level map. It checks all four reservations on each side of the unload. After another 50 ticks, all five Overworld blocks must be wet and their reservations cleared.

Both TFC 4.2.11 and 4.2.16 passed this scenario with RNR 1.0.4 and NeoForge 21.1.234. Each clean build passed nine unit tests, all 20 required GameTests and release JAR inspection.

Two separate dedicated servers exercised the loader's own unload events during orderly shutdown with the packaged JAR identified above. A test-only observer prepared two pours with a 1,200-tick wave interval and counted reservations immediately before and after the addon's event handler. Both versions produced the same counts.

| Observation | Overworld reservations | Nether reservations |
| --- | ---: | ---: |
| Before the Overworld unload event | 4 | 4 |
| After the Overworld unload event | 0 | 4 |
| Before the Nether unload event | 0 | 4 |
| After the Nether unload event, before the server stopped event | 0 | 0 |

#### NeoForge server settings across restarts

Run the packaged-server command with `--loader neoforge --config-restart`, Java 21, the release addon and the matching RNR, TFC and runtime dependencies. Use a fresh output directory per TFC version. The runner starts the world four times, with a clean shutdown between launches, and checks a unique marker saved in the world before rebuilding the fixtures. The first launch uses generated defaults. The other three read the server TOML written while the server was stopped.

The road fixture checks all 30 positions after 820 ticks. A scheduled function samples once per tick and records when each of the first four blocks becomes wet. The support fixtures start with a stone pedestal and two horizontal supports. One support is removed from each sample. The runner checks the wet road, the sand and the material that reaches the catch floor. The barrel receives 32 powder and 10,000 mB of water on each launch.

The following results matched on TFC 4.2.11 and 4.2.16 with NeoForge 21.1.234, RNR 1.0.4 and the release JAR identified above. Each row shows the settings relative to the defaults.

| Server settings | Wet blocks out of 30 | Measured ticks between waves | Wet road with one side support | Barrel contents |
| --- | ---: | ---: | --- | --- |
| Defaults | 25 | 10 | Stayed | 6,400 mB concrete, no powder |
| Connected flow off, interval 30 | 4 | 10 | Stayed | 6,400 mB concrete, no powder |
| Interval 30, single-side support off | 25 | 30 | Slid and landed as base course | 6,400 mB concrete, no powder |
| Partial mixing off | 25 | 10 | Stayed | 10,000 mB water, all 32 powder |

The TFC sand slid and reached the catch floor on all eight launches. Each server saved the world and stopped after every row.

### Forge client acceptance on the same artifact

On each of the six supported RNR/TFC pairs in the table above, a Forge client with the same release JAR opened an isolated singleplayer world. Once the player joined, a test function started a scheduled pour and checked every block of the 30-block road. Each integrated server verified 25 wet blocks and five remaining foundations, and the client received the result in chat. The Windows client used Java 17 and Mesa software OpenGL after the installed AMD driver crashed during window creation.

On all six pairs, a Forge client containing RNR, TFC and Patchouli joined a dedicated server running the packaged addon. Each client used a local test identity and connected to loopback with server authentication disabled for this check. The server recorded the player entering the world, verified the 25 wet blocks and five foundations after a scheduled pour, and sent the result to the client in chat.

Separate sessions with the release addon installed on both client and dedicated server passed the same login and road checks on the minimum pair (0.2.2 / 3.2.20) and the newest pair (0.2.7 / 3.2.30). Some first attempts in the client matrix timed out during startup or login. Each recorded pass required a completed world join and the road result in the actual client log.

**Survival bucket click on RNR 0.2.7.** Prepare 30 supported foundations in a straight line and equip one filled RNR concrete bucket. From a client without the addon, right-click the first foundation once. In the 8 December run the server verified all 25 nearest blocks were wet and the last five remained foundations. A subsequent server query of the player's selected item returned one `minecraft:bucket`. This checks the initial pour. Wet-road refills and concurrent clicks by two real players have separate acceptance scenarios below.

### Guided manual session

Allow about 15–20 minutes after login for one player on a dedicated server. Use survival mode and a client with RNR, TFC and Patchouli. Have the player report what they saw after each stage. Check the server's block states and held item before preparing the next stage.

| Stage | Fixture and player action | Expected server result | Time |
| --- | --- | --- | --- |
| 1. First pour | Right-click the first of 30 supported foundations once with a full RNR concrete bucket. | The first 25 turn wet in waves, five remain foundations, and the player holds one empty bucket. | 3–5 min |
| 2. Full barrel refill | Prepare one wet block followed by 42 reachable foundations. Right-click the wet road once with a TFC barrel containing 10,000 mB of concrete. | 25 new wet blocks, 17 foundations left, 9,000 mB in the barrel. | 5–7 min |
| 3. Partial refill | On the same strip, click the wet road again with the same barrel. After the waves finish, click once more. | The second click fills the last 17 for 680 mB. The third fills zero. The barrel holds 8,320 mB after each of those two clicks. | 5–8 min |

On 8 December 2026 a player completed stages 1–3 on RNR 0.2.7 / TFC 3.2.30 from a client without the addon. The server confirmed the empty bucket and the barrel balance of 9,000 mB after the first refill. It recorded 8,320 mB when the last 17 foundations became wet and again after the player reported the final click. At the final inspection all 43 road positions were filled, one had already hardened and the space above the clicked block was air.

For a separate two-player run, allow another 5–10 minutes. Give both players a filled barrel and share one wet block connected to 17 foundations. Have them click before the first wave finishes. Check that exactly 17 foundations fill and the **combined** charge is 680 mB.

The two-player check passed on 8 December 2026 on RNR 0.2.7 / TFC 3.2.30 with two Forge clients without the addon. For manual window switching, the test world used a 400-tick wave interval and delayed hardening of the center block. The second player swapped the barrel to the off hand immediately after clicking. The server observed the swap while all 17 positions were still foundations and one barrel had already paid for them. It then verified all 17 were wet. The two barrels held 9,320 and 10,000 mB. Both clients received the pass message. The original center-block timestamp and the default 10-tick interval were restored after verification.

Continue the guided session with two short checks on 0.2.7 / 3.2.30:

| Stage | Player action | Expected result | Time |
| --- | --- | --- | --- |
| 5. Mixing | Open the unsealed barrel with an empty hand. Put all 64 concrete powder into its ingredient slot. | 10,000 mB of water becomes 6,400 mB of concrete and the ingredient slot empties. | 2 min |
| 6. Landslides | Remove one of two side supports from each sample (wet road and TFC sand). After inspecting both, remove the wet road's last side support. | With support underneath and one side support, the road stays and the sand slides. The road slides after losing the last side support. | 3–5 min |

Stage 5 passed on 8 December 2026. The player observed 6,400 mB of liquid concrete. The dedicated server confirmed exactly 6,400 mB of `rnr:concrete` and an empty ingredient slot after the player added 64 powder to 10,000 mB of water.

Stage 6 passed on 8 December 2026. With one side support removed from each sample, the player saw the TFC sand fall while the wet RNR road stayed. The server confirmed both stone pedestals and both remaining side supports were intact. The player then removed the road's last side support and saw the road fall. The server confirmed the original road position was empty, all four horizontal neighbors were air and the stone underneath remained intact.

## Dedicated server

Test with the minimum and newest supported RNR/TFC versions.

1. Start a dedicated Forge server and confirm there are no mixin errors.
2. Connect with the addon installed on both sides.
3. Connect with the addon absent on the client.
4. Pour onto straight foundations one, two, and three blocks wide.
5. Verify exactly 25 blocks are filled when enough foundations are reachable.
6. Test turns, branches, obstacles, gaps, chunk borders, and stepped descents.
7. Verify concrete never climbs upward.
8. Break a newly filled frontier block before the next wave and verify it is
   not restored and does not continue spreading.
9. Unload a dimension during a long configured delay and verify no task leaks.
10. Toggle every config option and restart.

### Road widths, chunk borders and turns

Add `--road-layouts` to the packaged-server command, select the loader, and use a new output directory per dependency pair. The runner keeps six chunks loaded. After 40 ticks it checks the initial layout, starts four independent scheduled RNR pours, and checks the same 114 positions again after 320 ticks. A mismatch reports the position and expected block in `road-layouts.log`.

| Fixture | Expected wet positions |
| --- | --- |
| 30 long × 1 wide | The first 25 in the row |
| 15 long × 2 wide, start at one corner | The nearest 13 in the starting lane and 12 in the adjacent lane |
| 10 long × 3 wide, start in the middle lane | The nearest 9 in the middle lane and 8 in each outer lane |
| Nine-block path with a turn and two one-block descents | All nine, including the first lower foundation across the chunk border |

Each rectangle crosses a loaded chunk border. The fourth fixture also checks that foundations touching only diagonally, above a wall, across a gap or behind a solid obstacle stay dry. Stone braces on the raised foundation and the terrace edges keep TFC landslides from moving the test road during the pour.

On 9 December 2026 all four fixtures passed on these dedicated servers. The Forge runs used the build with the shared flow manager (SHA-256 `f5ea6bce70ca73ee1cae0ad0a4a7995b14d8a59a0bf105f347d5dc33f2555d2d`). The NeoForge runs used the fixed JAR (SHA-256 `4a3c194b29021678f9e1a9bce1cfe6694b29d54c941478225ad2b6cfe825f140`).

| Minecraft | Loader | RNR | TFC |
| --- | --- | --- | --- |
| 1.20.1 | Forge 47.4.15 | 0.2.1 | 3.2.15 |
| 1.20.1 | Forge 47.4.18 | 0.2.7 | 3.2.30 |
| 1.21.1 | NeoForge 21.1.234 | 1.0.4 | 4.2.11 |
| 1.21.1 | NeoForge 21.1.234 | 1.0.4 | 4.2.16 |

## Extending existing wet concrete

Use both the RNR metal bucket and TFC fluid containers.

**Short-road regression.** Before the bucket fix, both RNR 0.2.2 / TFC 3.2.20 and RNR 0.2.7 / TFC 3.2.30 left the full metal bucket and the first dry foundation untouched on a 17-foundation strip. The same happened when refilling through an adjacent wet road. Use survival mode for the following checks.

| Container and action | Expected world and inventory |
| --- | --- |
| Click the first of 17 dry foundations with a full metal bucket. | All 17 fill in waves. The held item becomes one empty Minecraft bucket. |
| Click a wet road with 17 new foundations using a full metal bucket. | All 17 fill and the bucket empties. |
| With another full bucket, click the same wet road or an already reserved dry foundation before the wave ends. Click the wet road again after the wave ends. | The second bucket stays full on each click. No extra concrete appears above the road. |
| Click a three-foundation strip with a TFC barrel containing 1,000 mB. | All three fill and the barrel retains 880 mB. |

On 8 December 2026 the corrected candidate passed the 14 required Forge GameTests on all six pairs listed in the packaged server matrix. The reference clean build also passed all nine unit tests and JAR inspection. The same corrected JAR (SHA-256 `0f23f9aeeab47b833333e0fad16f152787890e3576ac729df3654cfe5a59dc82`) passed the separate 30-foundation production-server check on both dependency boundaries. When switching dependencies for RNR 0.2.6 an incremental build omitted the refmap. A clean build on that pair passed artifact inspection and all GameTests. On RNR 0.2.7 / TFC 3.2.30, a player using a client without the addon completed the short first pour. The server verified 17 wet blocks and one empty Minecraft bucket. The same player then clicked one wet block connected to 17 dry foundations. The server verified all 17 new blocks were wet, the block beyond the strip was air and the player held one empty Minecraft bucket. The client received both pass messages.

Earlier, separate barrel controls at 39, 40, 999 and 1,000 mB passed their block-count and fluid-balance checks. Disabling partial mixing left the powder and water intact. Disabling single-side support restored the stock landslide route.

For containers that support partial draining:

- 39 mB: no block is reserved and no fluid is consumed.
- 40 mB: one block is filled.
- 100 mB: two blocks are filled and 20 mB remains.
- 999 mB: 24 blocks are filled and 39 mB remains.
- 1,000 mB: 25 blocks are filled.
- Normal-click a 10,000 mB TFC barrel: at most 25 blocks are filled and
  9,000 mB remains when enough foundations are reachable.
- Repeat normal clicks with the same 10,000 mB barrel: each click fills at most
  25 blocks and ten successful full clicks consume the barrel.
- Sneak-click concrete, water, and another non-concrete fluid container and
  verify the addon's handler does not intercept their original behavior.
- A TFC barrel spends 680 mB on 17 foundations. An RNR metal bucket spends 1,000 mB.
- With no reachable foundation, consume nothing and do not place a concrete
  fluid block above the road.
- Refill a wet area whose original spread is still active.
- Have two players refill the same active area in quick succession.
- Join two independently active wet areas and verify no foundation is filled or
  charged twice.
- Break a reserved frontier parent and verify neither it nor dependent blocks
  are restored.
- Repeat the metal-bucket cases from a client without this addon. A temporary
  client prediction is acceptable only if the server immediately corrects it;
  the final world state and fluid amount must be authoritative.

### Joining two active pours

Run `clean build runGameTestServer` for the chosen Forge or NeoForge dependency row. Both loaders run `joiningActivePoursChargesOnlyNewFoundations` with two server-side test players using TFC barrels through the normal block interaction.

Start with two separate wet origins on a supported straight road and 10,000 mB in each barrel. After the first wave, verify that both sides have wet blocks and still hold reservations on dry foundations. Add one foundation in the gap and three more beyond the right-hand strip. Refill from the left so the new pour must cross the bridge and the other player's paid area to reach those three foundations.

| Action | Left barrel | Right barrel |
| --- | ---: | ---: |
| Refill the left strip with three dry foundations | 9,880 mB | 10,000 mB |
| Refill the right strip with four dry foundations | 9,880 mB | 9,840 mB |
| Click from the left after adding the bridge and the extension | 9,720 mB | 9,840 mB |
| Repeat from both sides during flow and after completion | 9,720 mB | 9,840 mB |

After 140 ticks, check all 13 road blocks and verify their reservations have cleared. The gap beyond the extension must still contain air and the isolated foundation on its far side must remain dry. The two starting wet blocks plus 11 newly filled blocks account for the combined charge of 440 mB.

On 9 December 2026 the observed balances matched the table on all seven Forge dependency rows (RNR 0.2.1 through 0.2.7) and both NeoForge rows (RNR 1.0.4 with TFC 4.2.11 and 4.2.16). Every row passed a clean build, nine unit tests and release JAR inspection. The Forge servers passed all 15 required GameTests and the NeoForge servers passed all 21.

A negative control on NeoForge with TFC 4.2.16 deliberately omitted the transfer of pending reservations in a disposable copy of the flow manager. The right player's repeat click then debited another 80 mB. This GameTest was the only failure out of 21 and reported 9,760 mB where it expected 9,840 mB.

The newly built Forge release JAR (SHA-256 `d46ed08b21f69435d1dadb9f84ca69d627d1434c9104f8fe96edf3162638d35f`) also passed the separate packaged-server check with RNR 0.2.1 / TFC 3.2.15 and RNR 0.2.7 / TFC 3.2.30. Both production servers applied the three addon mixins, filled the nearest 25 of 30 foundations and shut down cleanly.

### Sneak-clicking the top of a wet road

Three GameTests use a sneaking survival test player with an RNR concrete bucket, a Minecraft water bucket or a Minecraft lava bucket. Each fixture has a wet road with one reachable dry foundation. It checks the player's hit on the top face, sends the block interaction and follows with ordinary item use if the block did not consume the click. The server records the held item and the block above the road immediately, then checks the wet road and dry foundation again after 40 ticks.

| Bucket | Forge, stock or with addon | NeoForge, stock | NeoForge, with addon |
| --- | --- | --- | --- |
| RNR concrete | Empty bucket, concrete source above road | Empty bucket, concrete source above road | Filled concrete bucket, air above road |
| Water | Empty bucket, water source | Empty bucket, water source | Empty bucket, water source |
| Lava | Empty bucket, lava source | Empty bucket, lava source | Empty bucket, lava source |

On 9 December 2026 all seven Forge rows (RNR 0.2.1 through 0.2.7) and both NeoForge rows (RNR 1.0.4 with TFC 4.2.11 and 4.2.16) matched the table. The 54 paired server interactions all returned `PASS` at the block interaction step. The clicked road stayed wet and the neighboring foundation stayed dry. Clean builds passed nine unit tests per row, plus 18 required Forge GameTests or 24 required NeoForge GameTests. Each upstream control passed all three bucket tests.

Run the usual `clean build runGameTestServer` command for the addon. To compare a fresh upstream control, run the following commands from the repository root, using Java 17 for Forge and Java 21 with Gradle 8.14.4 for NeoForge. Supply the same dependency parameters on both sides of a comparison. The control project contains the same three tests and a test-only mod named `sneak_qa`.

```powershell
python scripts/prepare_sneak_control.py --loader forge --output run/sneak-stock-forge
.\gradlew.bat -p run/sneak-stock-forge runGameTestServer --no-daemon `
  -Pforge_version=47.4.15 -Prnr_curse_file=5852507 -Ptfc_curse_file=6656048

python scripts/prepare_sneak_control.py --loader neoforge --output run/sneak-stock-neo
gradle -p run/sneak-stock-neo runGameTestServer --no-daemon -Ptfc_file=zM6ZmilV
```

Prepare each output directory once. For subsequent rows, rerun Gradle with the other dependency parameters. Check `Sneak bucket result` for each item and `All 3 required tests passed` in the control server log.

### Ordinary second bucket on a paid Forge road

Three required GameTests replay an ordinary right-click with two survival test players. The first player empties an RNR bucket on a wet origin and reserves 17 dry foundations. Before the first wave, the second player aims at the top of the wet origin, the first reserved foundation, or a separate stone block. Each target has its own fresh road. The test checks that block use alone leaves 1,000 mB in the second bucket and air above the target, then submits ordinary item use with the same hand. At 190 ticks it checks all 18 road blocks and records the source and both buckets in the server log under `Second bucket:`.

| Target | Expected immediately after ordinary item use | Before the Forge fix, both endpoints |
| --- | --- | --- |
| Wet origin | Full second bucket and air above origin | Empty bucket and concrete source |
| Dry, reserved foundation | Full second bucket and air above foundation | Empty bucket and concrete source |
| Stone | Empty second bucket and concrete source | Passed |

On 9 December 2026, Forge 47.4.15 with RNR 0.2.1 / TFC 3.2.15 and Forge 47.4.18 with RNR 0.2.7 / TFC 3.2.30 produced the same result. All three strips on each endpoint gained 17 wet blocks. Each source still existed at 190 ticks. Clean builds, nine unit tests and release JAR inspection passed on both. Of 21 required GameTests per endpoint, only the two protected road targets failed. On the [fixed NeoForge build](#neoforge-port-acceptance), both road targets retained a full bucket and air above the clicked block.

The Forge test submits both actions explicitly. A client without the addon decides whether to send the second action from its local block interaction. For example, upstream RNR ships a matching first-pour recipe for dry base course. This server replay therefore establishes what happens **if the second action arrives**. A physical click with two Forge clients remains a separate acceptance step.

The Forge handler uses `FillBucketEvent`, which receives the actual bucket ray before fluid placement. With connected flow enabled, it cancels ordinary use of the filled RNR bucket on a wet road or a reserved foundation and synchronizes the predicted adjacent block and inventory. A fourth GameTest compares a Shift-click on a still-dry reserved foundation with the same click on a free foundation. It checks both interaction results, the empty bucket, the target block and the space above it. A separate bucket aimed at another reserved foundation exercises Shift item use directly and must place a source. The existing sneak tests cover the top of the wet road.

All seven Forge rows from RNR 0.2.1 through 0.2.7 passed clean builds, nine unit tests and all 22 required GameTests. In every ordinary road case, the second bucket retained 1,000 mB, the space above the clicked face stayed air, and all 17 paid foundations filled. Stone accepted a source and emptied the bucket. A Shift-click on wet road also poured a source on every row. On dry base course the paired Shift-clicks produced the following results.

| RNR | Shift-click on free or reserved dry base course |
| --- | --- |
| 0.2.1–0.2.3 | A source appeared above the foundation. The bucket emptied. |
| 0.2.4–0.2.7 | RNR turned the foundation into pouring road and emptied the bucket. The space above stayed air. |

The corrected Forge release JAR built on RNR 0.2.4 / TFC 3.2.23 has SHA-256 `410d9f440294dc4ecdb274129ca8127cc5af367ecdd2eea7632fdd20fc6cb434`. This exact JAR loaded all three mixins, filled 25 of 30 foundations and shut down cleanly on dedicated servers at both endpoints. Two clients without the addon joined a separate RNR 0.2.7 / TFC 3.2.30 server running that JAR. For stage one, both clients hold a full concrete bucket and aim at the same wet block. The world uses the default 10-tick waves. Only the origin's hardening timestamp was moved forward so the setup can wait for the players.

During stage one on 9 December, the players clicked the same wet origin in reverse account order. B held an empty bucket and A retained the full RNR bucket. The observer verified all 17 new wet blocks and air above all 18 road positions. The player saw a brief concrete source on both clients. The server recorded the completed strip when the offhand marker arrived. The timing of the second click relative to the last wave remains unverified. Stage two uses a separate strip and records whether B's target is still dry at the marker.

During stage two, A paid at the wet origin and B clicked the fifteenth foundation. At B's offhand marker, that foundation was still dry, the space above it was air, A held an empty bucket and B retained the concrete bucket. Three seconds later the observer confirmed all 17 new wet blocks and air above the entire strip. The player saw liquid concrete flash on both clients. The server confirmed air again above B's target after completion.

Stage three passed on the same server. A used ordinary right-click on stone and B used Shift-right-click on a wet road. The server found an empty Minecraft bucket in each player's hand and a level-0 RNR concrete source above each target. The stone and the wet road were both still present beneath the sources. The world was saved, the server shut down and both clients closed.

Allow about five minutes in a prepared world for two survival clients without the addon.

1. Aim both players at the top of the wet origin beside 17 dry foundations. Player one clicks once, then player two clicks the same face before the wave completes. Check both hands, the space above the origin and all 17 new wet blocks on the server.
2. On a fresh strip, have player two aim at a dry foundation toward the far end. Player one pays at the wet origin, then player two clicks while that foundation is still reserved and dry. Verify the same balances and the space above the foundation. Finish with a fresh bucket on separate stone and verify an empty bucket and one source. A deliberate Shift-click with a full RNR bucket on the wet road should also yield one source.

## Landslides

- No horizontal supports: the RNR road block may slide.
- One horizontal support plus support below: it stays.
- Two horizontal supports: it stays.
- Confirm ordinary TFC landslide blocks retain their original behavior.

## Barrel

- Forge 1.20.1: 10,000 mB water plus 64 powder produces 6,400 mB concrete.
- NeoForge 1.21.1: the same result uses 32 powder. With 64 powder, expect 10,000 mB concrete and 14 powder left.
- Exact ratios still work.
- Other instant barrel recipes retain their original matching behavior.
