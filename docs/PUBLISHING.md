# Publishing checklist

## GitHub

- Review `git status`, the staged diff, and repository visibility.
- Confirm no secrets, local paths, downloaded dependency JARs, logs, or worlds
  are tracked.
- Choose the next version in `gradle.properties` and update `CHANGELOG.md`.
  Both builds read this version. The existing `v1.0.0` tag identifies the
  earlier Forge release.
- Run all seven Forge and both NeoForge dependency combinations. Build the
  Forge distribution on the reference pair (RNR 0.2.4 / TFC 3.2.23).
- For each loader, keep the release JAR and matching sources JAR together.
  Record the release SHA-256 before running the packaged dedicated-server,
  client-join and singleplayer checks in `docs/TESTING.md`.
- Commit only after manual approval.
- Create an annotated `v<version>` tag only after manual approval.
- On publication approval, attach both release JARs and both sources JARs.

## CurseForge project

- Project name: RNR Concrete Flow
- Upload separate files for Minecraft 1.20.1 / Forge and Minecraft 1.21.1 / NeoForge.
- Release type: Release
- Categories: Addons, Server Utility, Player Transport
- Required dependencies: TerraFirmaCraft, Roads and Roofs TFC
- Upload only the release JAR, not the sources JAR.
- Use `docs/curseforge-description.md` as the project description.
- Use `assets/logo.png` only if it meets CurseForge's current image rules.
- State that the addon is independent and does not redistribute RNR/TFC assets.

Before uploading, complete every scenario in `docs/TESTING.md`. A successful
compile does not replace dedicated-server, client-join, singleplayer, or
in-game behavior testing.
