# AGENTS.md

Instructions for coding agents working in this repository.
Scope: the **master** branch — Minecraft 1.21.1 + Cobblemon 1.8.x. Older version/loader branches
exist and are out of scope (§6).

`fightorflight` (Cobblemon Fight or Flight) makes Cobblemon Pokémon flee, defend their owner and
fight back after a player attack or failed capture. It adds ranged move projectiles, move/ability
effects, a Poke Staff command item, and HUD elements. It is a maintained fork of rufia's mod.

## 1. Working agreement — read before the first edit

- **Plan first, every time.** Investigation is free: reading, grepping, `git log`, `javap`. The
  first file write requires an approved plan naming (a) the files to touch, (b) the mechanism of
  the change, (c) how it will be verified, (d) what could regress. Then wait for an explicit
  go-ahead. Do not "start with the easy part".
- **"Find the cause" is read-only.** No edits, no branch. Answer with `file:line` evidence and the
  mechanism; when two causes fit, state the one observation that would discriminate them.
- **No commits, pushes, branch switches, rebases, or version bumps** unless asked.
- **Never** `git add -A`, `git stash`, `git checkout --`, `git reset --hard` in this tree — it
  carries line-ending noise (§6). Stage files by name.
- **No build claims without a build.** Report who ran what; if only static checks were done, say so.
- Comments, log messages and commit subjects in **English**.
- Every user-visible feature or fix ships with entries in **both** `CHANGELOG.md` and
  `CHANGELOG_CN.md`, in the same change.
- Do not edit `forge/` or the repository-root `src/` — both are dead code (§3).

## 2. Toolchain facts (do not re-derive, do not upgrade unasked)

- Minecraft 1.21.1; `officialMojangMappings()` + Parchment `2024.11.17` → the source uses **Mojang**
  class/member names. Yarn names (`class_1471`, `world`) are compile errors here.
- Java 21 (`options.release = 21`, toolchain 21). The Kotlin plugin is applied but there are **no
  `.kt` sources** — write Java.
- Architectury `13.0.8`, Cobblemon `1.8.4+1.21.1`, Cloth Config `15.0.140`.
- Fabric Loader `0.17.2` / Fabric API `0.116.6`; NeoForge `21.1.206` (+ Kotlin for Forge on NeoForge
  only).
- Mod id `fightorflight`; assets under `assets/fightorflight`, data under `data/fightorflight`.
- Loader version floors live in `fabric.mod.json` (`cobblemon >= 1.8.2`) and `neoforge.mods.toml`.
  Raising a dependency means touching those files, not only `gradle.properties`.

## 3. Layout

- `common/` — the mod: 168 Java files. Loader-agnostic
  (`architectury { common("neoforge", "fabric") }`). No `net.fabricmc.*` / `net.neoforged.*` imports.
- `fabric/` — 5 files: `CobblemonFightOrFlightFabric` (ModInitializer), `FabricClient`
  (ClientModInitializer), `event/EntityLoadHandler`, `mixin/MobEntityAccessor`,
  `platform/fabric/EffectRegisterImpl`.
- `neoforge/` — 5 files under `me.rufia.fightorflight.forge` (`@Mod` ctor, client entrypoint, two bus
  classes, `platform/neoforge/EffectRegisterImpl`).
- `forge/` — present on disk but **not in `settings.gradle.kts`**, `#abandoned` in
  `gradle.properties`. Ignore it; do not build, fix or port it.
- `src/` at the repo root — leftover single-loader Forge metadata (`mods.toml`, `pack.mcmeta`). Not
  compiled. Ignore.

## 4. Architecture

**Init order** (both loaders, keep it symmetric):
`EntityFightOrFlight.bootstrap()` → `ItemFightOrFlight.bootstrap()` → `FOFEffects.bootstrap()` →
`CobblemonFightOrFlight.init(modLoadedPredicate)`. `init` registers the three Cloth Config models,
the network, the two server-data reload listeners and `TargetingWhitelist`. Loader-only pieces stay
in the loader module: sensors (`FOFSensors.sensors` → `Registries.SENSOR_TYPE`), the NeoForge
`DeferredRegister` for mob effects, client renderers/keybinds/HUD.
Adding a registry or feature therefore means: define in `common`, register in **both** loader
entrypoints, and in the client entrypoints if it is client-side.

Loader-API seams use `@ExpectPlatform` (`platform/EffectRegister` →
`platform/<loader>/EffectRegisterImpl`). Follow that pattern rather than `FabricLoader` checks in
shared code.

**Config** — Cloth Config + AutoConfig/Jankson. Three models in `config/`, all
`@Config(name = "fightorflight")` → `config/fightorflight.json5`. Read through
`CobblemonFightOrFlight.commonConfig() / moveConfig() / visualEffectConfig()`. A new option needs a
field, an `@ConfigEntry` category, a default that preserves current behaviour, and a changelog line.
Renaming or removing a field silently resets users' values — avoid, or migrate.

**Data-driven content** — `data/fightorflight/fof_move_data/{misc,stat}`, `fof_type_data`,
`fof_behavior_data`, `recipe`, plus `data/cobblemon/behaviours/fights_range.json` (Cobblemon brain
wiring). Loaded by `MoveDataListener` / `TypeEffectivenessListener` through
`ReloadListenerRegistry` (SERVER_DATA) → `/reload` re-reads them. No datagen exists: the `fabric`
module references `src/main/generated/resources`, but the directory does not; hand-write JSON.

**Networking** — `net/NetworkPacket` interface, `net/packet` + `net/handler` pairs, registered in
`CobblemonFightOrFlightNetwork` via Architectury `NetworkManager`. `FOFPokemonStatePacket` replaced
the old `SynchedEntityData` injection: only client-read state is transferred, server-only fields stay
plain instance fields. **Do not re-add accessors to `PokemonEntity#defineSynchedData`** — that
conflict is why the packet exists. `StreamCodec.composite` caps at 6 components; beyond that write
the codec by hand as `StreamCodec.<FriendlyByteBuf, T>of(...)`.

**Mixins** — `common/src/main/resources/fightorflight.mixins_common.json` (package
`me.rufia.fightorflight.mixin`; client-only mixins go in its `client` array), Fabric-only additions in
`fightorflight.mixins_fabric.json`. Every mixin class must be listed in one of the two configs.
`PokemonMeleeTaskMixin` is deliberately `@Deprecated` and listed in neither — melee goes through
`MeleeAttackTaskMixin`; do not wire it up, and do not delete it, without asking. That means a mixin
class present in `common/.../mixin/` but absent from both configs is inert: no error, no effect.

**Client/server split** — client code lives in `common/.../client/**` and is reached only from
`FabricClient` / `FOFForgeClient`. There are no `@Environment(EnvType.CLIENT)` annotations: the split
is by package + entrypoint, so importing a `client.*` class from `CobblemonFightOrFlight.init` or a
common packet handler crashes dedicated servers. S2C receivers are registered behind
`Platform.getEnvironment() == Env.CLIENT`.

**AI** — sensors in `entity/ai/sensors` (`FOFSensors` map), tasks in `entity/ai/tasks`, goals in
`goals/` and `goals/targeting` (Cobblemon targeting priorities). Sensors are attached in
`PokemonEntityMixin` (a `HashSet<SensorType<?>>` added to the Pokémon's brain), not through
`data/cobblemon/behaviours`, so a new sensor needs a field in `FOFSensors` + an `add` in that mixin +
the per-loader registry call. Brain memories (`ATTACK_TARGET`,
`ANGRY_AT`) get exactly one writer: go through the priority/arbitration layer, never an ad-hoc
`setMemory` from a new task. `Brain.sensors` is a `HashMap`, so write order is hash order and two
sensors with the same `scanRate` fire on the same tick — "who writes last" is arbitrary by
construction. Any one-shot memory you consume must be erased afterwards, or the chain fires once per
entity lifetime.

**Projectiles** — base `entity/projectile/AbstractPokemonProjectile`; siblings `PokemonArrow`,
`PokemonBullet`, `PokemonTracingBullet`, `ExplosivePokemonProjectile`, spike/web and area effects.
Invariants that already caused bugs in this repo: set flight flags in an `init(...)` called by *every*
constructor (a `(EntityType, Level)` ctor body never runs on the shooter ctor path); aim from the
projectile's own spawn point, not the shooter's centre; `getYRot()`/`getXRot()` are **degrees**;
`shoot()` normalizes, so gravity compensation is `dy + 0.5*g*t*t`; gate a ballistic solver behind an
overridable gravity getter that returns 0 for straight-flying projectiles, and guard
`discriminant <= 0`.

**Resources** — a new item/effect/entity needs the registry id, bootstrap entry, model + texture under
`assets/fightorflight`, and lang keys in `en_us.json` **and** `zh_cn.json` (`fr_fr`, `pt_br` exist and
are community-maintained — extend them if trivial). A missing lang key or model is a silent
no-texture, not an error.

## 5. Traps specific to this tree

- Sensors register under `fightorflight:<key>` on **both** loaders (`FOFSensors.sensors`; Fabric via
  `BuiltInRegistries.SENSOR_TYPE` in the ModInitializer, NeoForge via `RegisterEvent` in
  `ForgeBusEvent`). They were once split across `cobblemon:` and `fightorflight:` — do not reintroduce
  a loader-specific namespace. Sensor ids are referenced from Java only, never from behaviour JSON, so
  renaming one is a code change, not a data migration.
- `fabric.mod.json` and `neoforge.mods.toml` carry the `${version}` placeholder, substituted by
  `processResources`; never hardcode a version there. Do not add other `$` tokens to those two files —
  Groovy `expand()` treats them as template expressions and fails on an unknown variable.
- `build/` output is not evidence: a 166-byte `*-transformProduction*.jar` means the last build
  aborted.
- Cobblemon's API in the Gradle cache is remapped to intermediary, so `javap` on a dependency jar
  prints `net.minecraft.class_1471`. Member names/arity are still correct; confirm MC names against
  the mapped MC jar.

## 6. Git

- `master` is the only branch in scope. `1.20.1`, `1.21.1`, `1.21.1-legacy`, `1.21.1-Cobblemon1.6`,
  `Cobblemon-1.7.3` are frozen snapshots — never port a change there unasked.
- Remotes: `origin` = LyquidQrystal fork, `upstream` = rufia. Do not touch `upstream`.
- **Line endings:** there is no `.gitattributes`, and the working tree routinely differs only in EOLs
  (currently ~29 files, `git diff --numstat` 1328 added / 1328 deleted while
  `git diff --ignore-all-space` is empty). Never commit that noise, never `git add -A`; stage by
  name. When editing an affected file, write it back with LF (`\r\n` → `\n`) so your one-line change
  is not accompanied by a whole-file diff.
- Commit subject: English, sentence case, describing the behaviour (`Fix the bug that …`); existing
  history also uses `fix:` / `refactor:` / `Update …` prefixes. One logical change per commit.

## 7. Release checklist

1. `mod_version` in `gradle.properties`.
2. Nothing else: `fabric.mod.json` and `neoforge.mods.toml` take the same value through
   `${version}` at `processResources` time, so a bump is one line. Confirm it landed by checking the
   packaged metadata inside the built jar, not the source file.
3. `CHANGELOG.md` **and** `CHANGELOG_CN.md`: `# V0.11.x:` heading, then `### New Features:` /
   `### Bug Fixes:` sections. The version-less `### TODO(...)` block at the top of `CHANGELOG.md` is
   the user's wishlist — append, don't rewrite.
4. `README.md` and `README_CN.md` when behaviour or config-visible features change (they are shipped
   as a pair).

## 8. Build and verification

- Build on Windows: `gradlew.bat :fabric:build`, `:neoforge:build`, or `build` for both + remap.
  From WSL: `cmd.exe /c gradlew.bat --offline :fabric:build`. Windows Gradle caches live at
  `/mnt/c/Users/<user>/.gradle` (~1.2 GB of `modules-2`); reuse them instead of resolving fresh.
- Network from WSL: `maven.fabricmc.net` and `maven.architectury.dev` respond,
  `maven.neoforged.net` and `maven.parchmentmc.org` time out → use `--offline` or the IDE. A timeout
  is a network fact, not a project bug.
- Signature checks without compiling: `javap -p` against the mapped MC jar
  (`caches/fabric-loom/minecraftMaven/.../minecraft-merged-*-loom.mappings.*.jar`) and dependency mod
  jars in `caches/modules-2/files-2.1/...`. Verify class → member → exact parameter list before
  writing a mixin target or a Cobblemon call.
- Runtime test: `<module>/run/` (`fabric/run`, `neoforge/run`); log at `run/logs/latest.log`. NeoForge
  loads through Kotlin for Forge, so a KFF/NeoForge mismatch fails at loader stage, before the mod's
  own log lines.
- What "verified" means in a report: which files were compiled by whom, which signatures were
  confirmed against a jar, and the concrete in-game steps (run configuration, entity, action, log
  line) that would prove the change. State what is still unverified.

## 9. Definition of done

- Plan approved before the first write.
- Change lives in `common` (plus loader modules when a loader API is involved) and both loaders stay
  symmetric.
- Compiles for the loaders the change touches — with the builder named.
- Resource/JSON/lang/key-metadata updated when content was added.
- `CHANGELOG.md` + `CHANGELOG_CN.md` updated for anything user-visible.
- Report: files changed, signatures verified and how, in-game verification steps, open risks.
