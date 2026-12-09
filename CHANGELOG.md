# Changelog

All notable changes to this project will be documented in this file.

## 1.1.0 - 2026-12-09

- Added a separate Minecraft 1.21.1 NeoForge build for RNR 1.0.4. In this version
  one powder converts 200 mB of water to concrete. A first pour follows the RNR
  block recipe and returns the empty metal bucket on a successful paid pour.
- Fixed a NeoForge multiplayer refill where a second RNR bucket could place a
  concrete source beside wet concrete or a reserved foundation after the road
  was already paid for. An ordinary block still accepts a normal bucket pour.
- Fixed the same second-bucket issue on Forge. An ordinary right-click on a
  paid road keeps the bucket full. Shift-right-click on a wet road still pours a source.

- Added Forge 1.20.1 support for RNR 0.2.1, including the tested combination
  of Forge 47.4.15 and TerraFirmaCraft 3.2.15.

- Fixed the RNR metal bucket on short roads. First pours and refills spend one
  full bucket for 1–25 new foundations. Clicking a fully reserved or filled
  road keeps the bucket, and TFC barrels still pay 40 mB per new foundation.

## 1.0.0 - 2026-07-30

- Added connected breadth-first concrete spreading with a 25-block capacity.
- Added proportional refilling of connected wet-concrete areas from fluid
  containers at 40 mB per newly reserved block.
- Added safe proportional refills of up to 1,000 mB per normal click for
  containers, including repeated use of TFC barrels.
- Added atomic reservation and task merging for repeated or concurrent refills.
- Added same-level priority and downhill step support.
- Added configurable RNR-compatible spreading speed.
- Added one-side landslide support for RNR road blocks.
- Added partial concrete mixing with excess barrel water.
- Added server-only network compatibility.
