<div align="center">

# ⚡ UltimateGenerators
### Advanced energy generation for Slimefun Legacy (EN)

Expand your Slimefun world with fuel processing, advanced generators, high-capacity electricity storage, solar power, reactors, and modular energy systems — built for the Slimefun Legacy ecosystem.

[![Development](https://img.shields.io/badge/Status-Development%20Preview-orange)](https://github.com/wickidcow/SF_UltimateGen/pull/1)
[![License](https://img.shields.io/github/license/wickidcow/SF_UltimateGen?label=license)](LICENSE)
[![Java](https://img.shields.io/badge/Build-Java%2025-orange)](https://adoptium.net/)
[![Paper](https://img.shields.io/badge/Target-Paper-blue)](https://papermc.io/)
[![Slimefun Legacy](https://img.shields.io/badge/Slimefun-Legacy-45a049)](https://github.com/wickidcow/Slimefun-Legacy)
[![Language](https://img.shields.io/badge/Player%20language-English-brightgreen)](#-english-first)

[Releases](https://github.com/wickidcow/SF_UltimateGen/releases) ·
[Development](https://github.com/wickidcow/SF_UltimateGen/pull/1) ·
[Builds](https://github.com/wickidcow/SF_UltimateGen/actions) ·
[Slimefun Legacy](https://github.com/wickidcow/Slimefun-Legacy) ·
[Report a Bug](https://github.com/wickidcow/SF_UltimateGen/issues)

**Maintained by [wickidcow](https://github.com/wickidcow) for [AlbionMC.com](https://albionmc.com) and the Slimefun community.**

</div>

> [!IMPORTANT]
> **UltimateGenerators is an independent implementation inspired by the original UltimateGenerators and UltimateGenerators2 projects, designed for Slimefun Legacy.**
> The addon is currently a development preview. The implementation is being developed in [pull request #1](https://github.com/wickidcow/SF_UltimateGen/pull/1); no stable release or official addon-bundle admission has been announced. Existing UltimateGenerators installations must not be replaced with preview builds.

---

## ✨ What is UltimateGenerators?

UltimateGenerators extends the familiar Slimefun electricity system with additional ways to produce, process, and store energy. The goal is to preserve the spirit of the classic generator addons while using Slimefun Legacy's native machinery and energy APIs.

| Focus | What it means |
| --- | --- |
| **Advanced power** | Additional fuel-based, solar, reaction and modular generation equipment. |
| **Industrial automation** | Fuel production and refining using native machine menus, recipes and cargo integration. |
| **Energy storage** | Tiered electricity storage, including experimental long-capacity equipment. |
| **English first** | Clear English item names, lore, guide categories, configuration and messages. |
| **Stability focused** | Core-owned machine processing, bounded world access and no addon-owned repeating ticker or forced chunk loading. |
| **Modern Slimefun Legacy** | Designed around the maintained Legacy API, with explicit build and runtime validation before release. |

---

## 🔋 Features

The following features are implemented as development previews. Recipes, capacities, rates and in-game behavior remain subject to validation and balancing.

| Category | Equipment |
| --- | --- |
| 🌱 **Renewable fuels** | Biomass Extractor, Biofuel Refinery, Biofuel Generator |
| 🛢️ **Industrial fuels** | Diesel Refinery, Diesel Generator, fuel components and four enlarged native generators |
| 🐉 **Special generators** | Dragon Breath Generator, Nether Star Generator and Quantum Solar Generator |
| ⚛️ **Nuclear technology** | Reaction Generator, Heavy Water Refining Machine and Thermal Neutron Reactor |
| 🔋 **Electricity storage** | Eight storage tiers from Basic through Phi, with battery upgrades and glass transmitters |
| 🌈 **Modular equipment** | Ender Crystal Generator and Rainbow Reactor previews |
| 🛠️ **Creative utilities** | Admin-controlled Endless Generator, disabled by default |

The native Slimefun Guide organizes the equipment into Components and Fuels, Processing Machines, Generators, Electricity Storage and Modular Generators.

---

## 📦 Download and requirements

The owner-requested release series is 3.0.X, beginning with 3.0.0. Every build has exactly one distributable addon JAR: `SF_UltimateGenerator3.0.X.jar` with the patch number substituted. There are no Minecraft-version or platform suffixes. All native runtime lanes download and verify the same artifact; the newer API compile check does not publish another JAR. The compatibility target is 1.21.11 through 26.3+, subject to the matching Slimefun Legacy core's supported runtime and version-specific test evidence. A future Minecraft release is not automatically certified.

| Requirement | Development target |
| --- | --- |
| **Required plugin** | [Slimefun Legacy](https://github.com/wickidcow/Slimefun-Legacy), development baseline v4.1.83 |
| **Server API** | One 1.21.11-baseline JAR for the 1.21.11–26.3+ target; modern 26.3 compile check |
| **Java runtime** | Java 21 for the 1.21.11 line; Java 25 for modern 26.x targets |
| **Build toolchain** | Java 25, Gradle 9.9.2, Java 21 addon bytecode |
| **Distribution** | `SF_UltimateGenerator3.0.0.jar` (one raw JAR per version) |
| **Additional libraries** | No separate GuizhanLibPlugin, Kotlin or CS-CoreLib dependency |
| **Client** | Standard Minecraft Java client; no client-side mod required |

Check [GitHub Releases](https://github.com/wickidcow/SF_UltimateGen/releases) for published builds and [GitHub Actions](https://github.com/wickidcow/SF_UltimateGen/actions) for development artifacts. Development artifacts are not stable production releases.

---

## 🚀 Installation (development testing only)

1. Stop a disposable test server and back up all worlds and plugin data.
2. Install the matching Slimefun Legacy core build and the standalone UltimateGenerators addon JAR in the server's `plugins` directory.
3. Start the server normally and inspect the console for errors.
4. Open the Slimefun Guide using `/sf guide` and verify the UltimateGenerators equipment, recipes and menus.
5. Test fuel consumption, cargo transfers, output handling, electricity storage and a full restart before considering production use.

> [!WARNING]
> Do not install this preview over an existing UltimateGenerators or UltimateGenerators2 installation. Historical IDs and persisted data have not been fully audited, and no automatic migration is available. Never use `/reload` to install or update the addon. Test reactor behavior only in disposable worlds.

---

## 🌐 English first

All addon-owned player-facing content is written directly in English. No translation plugin is needed for the addon's own text. Native Slimefun and Minecraft interface text continues to follow their respective language settings.

Item identity must remain independent of presentation. Language fixes must not change persistent IDs or silently rewrite stored player items.

---

## 🔌 Compatibility

| Server software | Status |
| --- | --- |
| Paper 1.21.11 / 26.3 | ✅ Universal 3.0.0 native gameplay/network/Doctor tests passed |
| Paper 26.2 | ✅ Universal 3.0.0 native gameplay/restart tests passed |
| Purpur 26.3 build 2646 | ✅ Native gameplay/restart tests passed |
| Folia 26.3 build 3 | ✅ Scoped experimental region tests passed; public artifact does not declare support |
| Leaf 26.2 build 137 | ✅ Universal 3.0.0 native gameplay/restart tests passed |
| Spigot / CraftBukkit | ❌ Outside the current support targets |
| Fabric / Forge / NeoForge | ❌ Not a server-mod distribution |

Compilation and startup checks alone do not certify gameplay, multi-region safety, old-world migration or production stability. Follow the [development pull request](https://github.com/wickidcow/SF_UltimateGen/pull/1) for the latest validation evidence.

---

## ⚙️ Development & building from source

The detailed technical reference below retains the current generator specifications, build commands, safety boundaries and validation milestones.

For now, the source implementation is on the [development branch](https://github.com/wickidcow/SF_UltimateGen/tree/feat/legacy-generator-foundation). To check out that implementation before it is merged:

```bash
git clone --branch feat/legacy-generator-foundation https://github.com/wickidcow/SF_UltimateGen.git
cd SF_UltimateGen
```

<details>
<summary>Show technical specifications, build instructions and development milestones</summary>

## Feature reference and provenance

- Original concept: [UltimateGenerators by freeze-dolphin](https://github.com/freeze-dolphin/UltimateGenerators), source reference `22f013651ef97b6dd923151d5ad0079bada858f8` (2021-10-31).
- Later feature reference: [UltimateGenerators2 by GuizhanCraft / ybw0014](https://github.com/GuizhanCraft/UltimateGenerators2), source reference `224257ae161106500dd6d69126215d8262c271c9` (2025-02-11).

The original has an AGPL-3.0 license and a README distribution warning. The later repository is archived and has no license file at the inspected revision. This implementation does not import their source, translations, textures or binaries. Their generator concepts are credited; this repository retains its GPL-3.0 license.

## Implemented development milestones

| ID | Item | Nominal operation |
| --- | --- | --- |
| SFUG_BIOFUEL_PELLET | Biofuel Pellet | Enhanced Crafting Table fuel |
| SFUG_BIOFUEL_GENERATOR | Biofuel Generator | 12 J/Slimefun tick, 40-second fuel, 512 J buffer |
| SFUG_DRAGON_BREATH_GENERATOR | Dragon Breath Generator | 18 J/Slimefun tick, 20-second fuel, 512 J buffer; returns an empty bottle |
| SFUG_BIOMASS_BRIQUETTE | Biomass Briquette | Made from four dried kelp blocks |
| SFUG_BIOMASS_EXTRACTOR | Biomass Extractor | 4 J/tick, 128 J buffer, 10-second processing |
| SFUG_BIOFUEL_REFINERY | Biofuel Refinery | 8 J/tick, 256 J buffer, 10 seconds per briquette; produces a Biofuel Pellet |
| SFUG_DIESEL_FUEL_CELL | Diesel Fuel Cell | Made from one Slimefun oil bucket |
| SFUG_DIESEL_REFINERY | Diesel Refinery | 8 J/tick, 256 J buffer, 15-second processing |
| SFUG_DIESEL_GENERATOR | Diesel Generator | 24 J/tick, 1024 J buffer, 45-second fuel; returns an empty bucket |

Rates and recipes are provisional for balance review. Generators use the core's fuel matching, inventory menus, cargo slots, energy buffer, and byproduct handling; no addon-owned repeating task, entity scan or chunk loading is introduced. English names are registered directly through SlimefunItemStack. Refineries use the core's AContainer processing and guide recipe display, rather than parallel machine implementations. The original manual Biofuel Pellet crafting recipe remains available. There is no GuizhanLibPlugin, Kotlin, CS-CoreLib, upstream updater or telemetry dependency.

New IDs are intentionally isolated until the old releases' actual IDs and persisted formats have been audited. **Do not replace an older UltimateGenerators installation with this preview**; no automatic migration is implemented.

## Additional original generator equipment

- Nether Star Generator: nominal 128 J/s, 1,024 J buffer, 120 seconds per Nether Star (15,360 J total). Native fuel processing, no entity effect or coolant.
- Glass Electricity Transmitter: native 16 J capacitor with a transparent cyan glass shell, four canonical blocks per recipe. It extends the native network without generating energy.

Both use new SFUG item IDs. See the [historical compatibility audit](docs/historical-compatibility.md) for source-pinned identity differences and remaining features.

## Enlarged generators and storage components

Solid Storage Expansion and Liquid Storage Expansion are crafting components used to upgrade existing native machines into four separate SFUG items. Every enlarged generator uses a 54-slot menu with six fuel slots and six byproduct slots instead of two each. Core-native fuel recipes, energy generation, output handling, cargo routing and break cleanup remain inherited. No independent ticking loop or storage database is introduced.

| Generator | Nominal generation | Buffer |
| --- | ---: | ---: |
| Enlarged Coal Generator | 16 J/s | 256 J |
| Enlarged Bio Reactor | 8 J/s | 512 J |
| Enlarged Lava Generator | 20 J/s | 2,048 J |
| Enlarged Combustion Reactor | 24 J/s | 1,024 J |

The preview keeps native energy yield per fuel and increases the buffer to four times the corresponding base machine. These are provisional balance values. New native probe cases check the actual 54-slot preset, cargo slot mappings, blocked output, exact bucket return and extra-slot restart persistence. This does not yet exercise real cargo nodes or player clicks. No old placed machine is resized or converted.

## Advanced energy equipment

Four crafting-only battery upgrades (Advanced, Alpha, Beta and Gamma) and an Electricity Storage Unit are required for the storage progression. These are not handheld rechargeable tools.

| Electricity storage | Nominal capacity (J) |
| --- | ---: |
| Basic | 1,048,576 |
| Advanced | 4,194,304 |
| Alpha | 16,777,216 |
| Beta | 67,108,864 |
| Gamma | 268,435,456 |
| Lambda | 1,073,741,824 |
| Kappa | 2,147,483,648 |
| Phi | 4,294,967,296 |

The eight storage tiers delegate persistence and transfer to the native Legacy capacitor implementation. Their exact capacity is exposed through its long API; the legacy integer getter saturates instead of overflowing. Kappa and Phi are experimental until native runtime transfer, restart persistence and addon compatibility are verified beyond the signed integer boundary. Static block shells are used instead of copied custom head textures; the core still controls its charge-update callbacks.

The Quantum Solar Generator produces a nominal 1,024 J/s by day and 512 J/s at night or in storm conditions with sky access. It uses the core SolarGenerator, has no internal buffer and defaults to zero production outside the Overworld. The core's existing other-dimensions setting may change this behavior.

All equipment recipes, rates and capacities remain provisional. Existing legacy IDs have not been remapped.

## Reaction and thermal reactor equipment

| Item | Nominal operation |
| --- | --- |
| Reaction Generator | 16 J/s, 256 J buffer; burns Tiny Uranium, Small Uranium or Uranium |
| Heavy Water Refining Machine | 18 J/s consumption, 128 J buffer; 120 seconds per water bucket |
| Heavy Water Canister | Refined coolant ingredient; the water bucket is consumed |
| Neutron Moderator | Crafting component |
| Thermal Neutron Reactor Coolant Cell | Consumable coolant; made with two heavy water canisters |
| Thermal Neutron Reactor | 896 J/s, 16,384 J buffer; Uranium produces Neptunium |

These are independent gameplay implementations; the new Heavy Water Canister uses a non-fluid material to avoid vanilla bucket behavior and is not an old-stack migration. Reaction and thermal rates use the original concepts as balance references. The thermal machine delegates all fuel, coolant, access-port, water-surround and explosion behavior to the pinned Legacy core Reactor class. It requires the native Reactor Access Port for cargo and water on all eight neighboring horizontal blocks. Missing coolant or water may cause a Minecraft explosion. It introduces no separate task or entity scan. The core's inherited reactor behavior needs dedicated runtime and region-boundary tests before any production release; the addon does not claim Folia safety from delegation alone.

## Modular generator previews and guide

The survival guide uses the native nested item group with five child categories: Components and Fuels, Processing Machines, Generators, Electricity Storage, and Modular Generators. The original `generators` group key remains attached to the normal generator category. Search remains native to Slimefun. Cheat-mode category navigation and in-game layout are not yet tested.

- Ender Crystal Generator: 512 J/s nominal, up to 1,024 J/s with one linked crystal, 14,336 J buffer. Fuel: Complex Ender Rune; returns Stone Chunk. Place the generator directly above its registered Base, with the registered Stabilizer immediately below the Base.
- Rainbow Reactor: 1,536 J/s nominal, up to 2,304 J/s during thunder, 32,768 J buffer. Fuel: Rainbow Alloy; returns Magnesium Dust. Build a 5x5x5 cube of registered Reinforced Rainbow Glass around the core, leaving the core and two central shaft cells above it out of the glass requirement (122 modules). The entire footprint must stay in one chunk; a redstone signal pauses generation. Glass crafts eight blocks per recipe and uses the native WitherProof handling. The previous four-block column preview is no longer sufficient.

The Ender column checks two loaded block-cache identities. The Rainbow enclosure validates at most 122 physical blocks and cached identities, short-circuiting on the first invalid cell and skipping the enclosure scan when no fuel can progress. Passive modules do not require metadata hydration or database reads. Missing, unloaded, removed, disabled or incorrectly ordered modules pause native fuel processing. All locations share the generator's X/Z chunk; the code does not scan entities, force-load chunks, or create repeating tasks. Actual world/cache reconciliation, fuel pause/resume and region safety remain runtime gates. The Ender Crystal Enhancer and Modular Generator Regulator are now implemented. Place an ordinary obsidian block directly above the complete generator column and a live Ender Crystal on that block, then right-click it with the enhancer. One active crystal per generator is supported outside the End; a successful link consumes one enhancer. The bonus requires a progressing fuel tick and enough buffer space. A missing, moved, unowned, dead or mismatched crystal stops the bonus. Associations are stored as an exact entity UUID plus a fresh matching token on both sides, not a display name or a nearby-entity scan. No beam changes or overload explosion are introduced. The full Rainbow enclosure, thunder bonus, redstone pause and native glass explosion protection are implemented; the original multi-crystal/overload behavior and historical conversion remain parity tasks. Recipes and rates are provisional.

## Creative Endless Generator

`SFUG_ENDLESS_GENERATOR` is registered with no survival crafting recipe and is hidden from the guide by default. The default configuration disables new power production. A server administrator must explicitly set `creative-endless-generator: true` and restart before distributing it. At redstone signal 0 it produces no power; each signal level contributes 256 J/Slimefun tick, up to 3,840 J/tick (nominal 7,680 J/s). The buffer is 3,840 J. Disabling production does not erase an existing stored charge.

World access requires the owning scheduler context and an already loaded chunk. The generator has no repeating task and uses an inert obsidian shell. Modular generation now also verifies the actual physical module material alongside the cached identity, with same-chunk bounds and ownership checks.

## Universal artifact evidence

The exact baseline-compiled `SF_UltimateGenerator3.0.0.jar` passed all five runtime lanes in [run 47589224591](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47589224591), including the scoped private Folia fixture. Its SHA-256 was `5c692564649b39316fe335a98e8cb42150e662051419cd625d5c8dfbc013c34f`. New CI adds Leaf 26.2 using the official Fill v3 default-server metadata, exact filename/URL and SHA-256 validation. Leaf 26.3 is not asserted. A final aggregate job checks the source commit, distribution, installed artifact, core and probe checksums, both native log digests and all six platform receipts; a passing aggregate does not authorize an automatic release or Folia admission.

## Paper-family runtime validation

The 48-item Paper 1.21.11 and Paper 26.3 native network and Doctor suite passed [run 47584741886](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47584741886). The experimental Purpur lane uses the same pinned 26.3 Paper API and the same gameplay suite on Purpur 26.3 build 2646, matching the reviewed Legacy full-stack build pin. CI requires the official build metadata and checksum (SHA-256 if provided, otherwise the official MD5), records its own SHA-256 and checks the actual runtime platform on both boots. This lane is not a compatibility claim until the exact-revision run passes. No Folia support flag is enabled by this change.

## Experimental Folia validation

The Paper/Purpur suite passed on all three lanes in [run 47585424871](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47585424871). A separate experimental lane now boots Folia 26.3 build 3, using the exact SHA-256 pinned by Legacy's native entity-retirement workflow. The production artifact still has no Folia support flag. CI creates a disposable install-only JAR with only its plugin descriptor changed, verifies every other entry is identical, records both SHA-256 values, and never uploads that flagged test copy as a release artifact.

The new Folia probe schedules two distant chunks independently on their region owners, verifies each owner cannot access the other location, tests native long storage, enlarged fuel processing, refinery conservation, modular structure and live crystal association, and checks the completed state on restart. Doctor must defer on regionized execution instead of trying to create an inventory on an unsafe thread. These cases must pass before additional Folia admission work. Full native cross-region energy/cargo, player interactions, thermal reactor behavior, and Rainbow weather checks on Folia remain separate gates. This does not declare production Folia support.

## Native network validation

The dedicated CI-only probe now constructs a separate real EnergyNet using an Energy Regulator, a Glass Electricity Transmitter, Phi storage, a Dragon Breath Generator and a Biomass Extractor. It checks topology discovery beyond the regulator's direct range, distribution of more than 2^31 joules, exact consumer debit/replenishment, fuel-to-network conservation and aggregate charge after a clean restart.

A second fixture uses actual Cargo Manager, Input Node and Output Node blocks with channel configuration to transfer a real Biomass Extractor output to a Biofuel Refinery. It checks a full destination, conservation, canonical metadata and restart inventory state. These cases exercise the native network code in a disposable Paper world; no player placement, real third-party protection integration or regionized platform claim is made. New cases require their exact-revision CI results.

## Slimefun Doctor diagnostics

UltimateGenerators registers a native Legacy `AddonDoctor` provider. Use `/sf doctor addons status` and `/sf doctor addons scan` to check the catalogue. The provider audits expected IDs and ownership, detached native copies from the guide and give factories, canonical recipe output, two-way item similarity, physical stack merging and template immutability. Disabled entries are skipped and counted separately; stack-compatible serialized-byte drift is informational.

Even when an operator runs `/sf doctor addons repair confirm`, this provider reports only and never rewrites player inventories, block records or item templates. No historical migration provider or aliases are registered. The current native test lane checks the provider before/after gameplay and on restart. Regionized or non-owned invocation fails closed pending Folia validation. Existing old items and placed machines require genuine historical fixtures before migration is enabled.

## English language contract

All addon-owned item names, descriptions, lore, guide labels, custom menus, recipe explanations, configuration comments/defaults, messages and console output must be written in clear English. Addon-owned text must not depend on a translation plugin or the server's locale. Native Slimefun and Minecraft interface text continues to follow their own language settings. Future optional translations must have complete English fallbacks; never change an item ID or rewrite stored player items just to translate display text.

The build runs a source/resource script regression test that flags non-Latin letters in the current English-only addon. Symbols such as the startup gear are permitted. This is a limited automated guard, not a substitute for reviewing English wording or checking actual in-game item presentation.

## Build and validation

Java 25 toolchain, Java 21 output. Gradle 9.9.2 (same build generation as Legacy). CI compiles against the SHA-256-verified published Slimefun Legacy v4.1.83 jar with Paper 1.21.11 and 26.3 API lanes. To build locally, first obtain the official core jar and verify its digest:

```bash
mkdir -p .deps
curl --fail --location --output .deps/Slimefun-Legacy.jar https://github.com/wickidcow/Slimefun-Legacy/releases/download/v4.1.83/Slimefun-Legacy4.1.83.jar
echo '1be90c31dd69f42c3508e81b5575d38c57cdc12a9aa03923cf4d6774d1dc5f73  .deps/Slimefun-Legacy.jar' | sha256sum -c -
gradle clean build
```

Use `-PpaperApiVersion=26.3.build.273-stable` for the newer API compilation lane. The 26.3 API build is pinned; the 1.21.11 coordinate remains a snapshot, so compile evidence must record the resolved version, and a production release needs an exact tested server/core pair. The CI distribution is built once against the 1.21.11 API as `build/libs/SF_UltimateGenerator3.0.X.jar`, using the version in `gradle.properties`. The separate 26.3 source compile check does not publish a JAR. Every native runtime job downloads the same raw artifact and checks its SHA-256 and source commit; the experimental Folia install copy is descriptor-only and never published. The artifact is not a shaded copy of Slimefun. A separate native smoke stage boots the pinned published core and exact addon jar twice in an isolated disposable server, checks registration and clean process exit, and preserves the exact server build and SHA-256 receipts plus both logs. The 38-item revision passed both native startup/restart gates in [run 47522308204](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47522308204). The next CI-only probe exercises the registered provider and ticker methods in a disposable world: Dragon Breath fuel/bottle conservation, full buffer and blocked output handling, biomass refining and canonical output, physical module changes, creative default-off behavior, and long charge/completed inventory persistence across restart. The probe is built as a separate test plugin and is never shipped in the addon JAR. Player placement, guide clicks, actual energy-network/cargo transfer, in-flight persistence and historical migration require separate validation. These new gameplay checks are not claimed as passing until the exact-revision run reports success.

## Next milestones

1. Validate the implemented diesel and biofuel refinery chains, including canonical outputs, blocked-output, cargo and restart tests.
2. Validate the implemented battery, capacitor and long-capacity progression; test over-int charging/discharging, restart and third-party consumers. Audit IDs against all maintained addons.
3. Validate Quantum Solar, Reaction Generator and Thermal Neutron Reactor. Test coolant depletion, explosion events, access-port transfer and output blockage on disposable worlds; audit region ownership. Validate the new modular column previews, then validate bounded crystal linking and the full Rainbow enclosure and weather/protection cases, and validate the creative Endless Generator with bounded work and explicit location ownership.
4. Audit historical item IDs, research, block/menu persistence and migration before enabling legacy upgrade support.
5. Real server tests for guide, fuel consumption, cargo, restart, blocked outputs and energy accounting; Paper/Purpur first, Folia and Leaf only after explicit scheduler/runtime evidence. Do not add to the official addon bundle until validated.

Issues: https://github.com/wickidcow/SF_UltimateGen/issues

</details>

---

## 🤝 Contributing and reporting bugs

Pull requests and reproducible bug reports are welcome. Please preserve English presentation, persistent item identity, native Slimefun behavior, and server-thread or region ownership. Include tests for behavioral changes.

Use the [GitHub Issue Tracker](https://github.com/wickidcow/SF_UltimateGen/issues) and include the exact Minecraft, server, Java, Slimefun Legacy and UltimateGenerators versions, full console errors and steps to reproduce.

---

## 🌳 Project lineage & thanks

UltimateGenerators acknowledges the developers and communities that inspired this project:

- **[freeze-dolphin](https://github.com/freeze-dolphin)** — creator of the original [UltimateGenerators](https://github.com/freeze-dolphin/UltimateGenerators).
- **[GuizhanCraft / ybw0014](https://github.com/GuizhanCraft/UltimateGenerators2)** — developers of UltimateGenerators2, the later feature reference.
- **[TheBusyBiscuit](https://github.com/TheBusyBiscuit)** and the original Slimefun community — creators and contributors of the Slimefun ecosystem.
- **[wickidcow](https://github.com/wickidcow)** — maintainer of this independent implementation and Slimefun Legacy.

This implementation is based on independently written code; it does not import upstream source, translations, textures or binaries. The original projects and their authors retain their own rights and credit.

---

## ⚖️ Independence & non-affiliation

UltimateGenerators is an independent community-maintained addon for Slimefun Legacy. It is not an official release of the original UltimateGenerators or UltimateGenerators2 projects and does not imply endorsement by their developers.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**

All third-party trademarks and project names remain the property of their respective owners.

---

## 📄 License

This repository is distributed under the [GNU General Public License v3.0](LICENSE). Upstream projects remain governed by their respective licensing and copyright terms.

<div align="center">

### Generate more. Automate more. Keep Slimefun alive.

Made for **Slimefun Legacy** · Maintained by **wickidcow** · Built for the community

[Back to top](#-ultimategenerators)

</div>

### Native thermal and Leaf startup validation

The thermal coolant now uses Legacy's native `CoolantCell` item type so the Reactor Access Port routes it into coolant rather than fuel slots. The non-regionized native probe checks blocked outputs, port-fed uranium, full-buffer pause, 100 real progressing ticks (44,800 J and two coolant cells), a full 2,400-tick native fuel cycle in bounded CI-only batches, exact canonical Neptunium in the access port, and completed fuel/byproduct state on restart. The verified fixture executes every native fuel tick, checks the complete 48-cell coolant debit and 1,075,200 J of emitted energy, and checks the completed result on restart. It accelerates test invocations rather than waiting 1200 wall-clock seconds. Actual reactor explosions remain untested.

Leaf 26.2 build 137's first launch intentionally generates `config/leaf-loader.yml` and exits before Slimefun enables. The downloaded official server digest is now pinned; CI accepts at most one clean, exact QuantumLeaper config-only exit on the first launch and preserves its log separately, then requires both full native gameplay boots. A loader bootstrap alone never satisfies the release evidence gate.

### Six-platform universal verification and expanded Folia fixtures

[Run 47593128942](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47593128942) passed the aggregate six-platform gate, including the pinned Leaf loader lifecycle and native thermal coolant/access-port tests. The single distribution was `SF_UltimateGenerator3.0.0.jar`, SHA-256 `b991aed799a5a1509fccbad724496f57f37a4b8a0e3fc6100f9e9411857b6824`. The subsequent Folia-only test expansion reuses the native electricity and cargo fixtures at two distant independently owned chunks, verifies local network conservation and canonical transport across restart, and adds full Rainbow enclosure, invalid material, full buffer, wrong-owner rejection and shortened final-tick completion on both region owners. These new cases must pass fresh CI. They do not certify transport between distinct regions, complete long-duration reactor behavior, player interaction, or production Folia admission. Legacy v4.1.83's native `Reactor` uses a shared non-concurrent explosion queue and scheduled neighbor checks; thermal operation on Folia remains unverified and must not be admitted on this evidence alone.

### Core reactor safety boundary (Legacy 4.1.83 / 4.1.84 coordination)

On regionized execution, the Thermal Neutron Reactor now deliberately refuses fuel progression, inherited explosion processing, and its reactor-side access-port lookup. The item remains registered with the same ID; persisted inventory and stored charge are retained. This is a temporary fail-closed boundary, not Folia admission. The scoped native Folia fixture requires unchanged fuel, coolant, charge and output across restart in both independent regions. Non-regionized access-port resolution uses loaded cached data, physical identity and owner checks instead of synchronous database lookup or an asynchronous GUI callback. The core must address the inherited Reactor and EnergyNet lifecycle hazards before removing this guard. See `docs/core-reactor-safety-request.md`.

### Remaining fuel-chain validation

The six-platform full thermal-cycle and paused regionized thermal fixture passed [47594154524](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47594154524). The next test-only revision adds shared native biofuel/diesel/heavy-water and three uranium-grade reaction fuel cases on every non-regionized server and both independently owned Folia fixtures. It uses authentic refinery output as generator fuel and checks look-alike rejection, blocked output/start/completion, power starvation, exact consumption/production, full-buffer pause, empty diesel bucket return, canonical quantities and persisted inventories. New exact-source results required. No recipes, rates or historical item identities are changed.

### Fuel-chain checkpoint and solar/storage gates

The native fuel-chain suite passed Paper 1.21.11, 26.2 and 26.3, Purpur 26.3 and both independent Folia regions in [47595316475](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47595316475). Leaf's metadata endpoint returned HTTP 530 before server startup. CI now directly downloads the already reviewed official Leaf 26.2 build 137 URL and SHA-256 from successful runtime receipt 15964286003, retaining strict validation and bounded transient retries. No lane is made optional. Quantum Solar now wraps the native provider with loaded/owned/live identity checks, with no rate, recipe or dimension-setting change. New native cases cover all eight current capacitor capacities, long and legacy-int clamps, stored charge after restart, exposed/shaded solar, day/night/thunder on non-regionized servers, stale block/data rejection and wrong-region refusal. Folia weather is observed rather than changed by region callbacks. Fresh CI required. Historical capacity balance remains an explicit owner decision; no charge or capacity is silently reduced.

### Official addon bundle

The owner requires stable UltimateGenerators releases to join the coordinated Slimefun Legacy addon archive. [Legacy issue #714](https://github.com/wickidcow/Slimefun-Legacy/issues/714) tracks admission after exact-source stable publication and bundle qualification. The bundle must contain the identical official `SF_UltimateGenerator3.0.X.jar` asset, not a separate build or preview. Existing releases remain unchanged. [Run 47604433558](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47604433558) passed all six lanes and universal verification, including solar/storage and all fuel chains. New changes reject wrong live data objects in modular and creative providers, and test every inherited enlarged fuel catalogue, runtime wood/plant tags, actual extra-row consumption, full-buffer pauses, blocked liquid byproducts and persisted inventories across all six lanes. Fresh CI is required; production Folia admission, historical migration, and the stable publication decision remain outstanding.

### Complete modular native fuel cycles

[Run 47609247419](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47609247419) passed all six runtime lanes including expanded native fuel parity and extra-row restart evidence. The next test-only revision completes all 1,200 actual native fuel ticks for the linked Ender and Rainbow generators in small owner-scheduled batches. It replaces the prior shortened Folia Rainbow completion, asserts actual native redstone pause, full fuel/byproduct conservation with blocked outputs, exact per-tick energy and completed inventories and all 122 registered Rainbow modules after restart. The earlier prefix tick assertions remain part of each complete cycle. No production rates or recipes are changed. Tests accelerate the invocation count, not real-time 600-second server behavior; fresh CI is required. Legacy bundle admission remains deferred until stable addon qualification.

### Rainbow redstone compatibility correction

The full modular-cycle run [47611387417](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47611387417) failed before fuel-cycle execution. Retained Paper 26.3, Leaf 26.2 and Folia 26.3 logs report `Native redstone did not reach Rainbow core` with an adjacent real redstone block. Paper's CraftBlock implements `isBlockPowered()` as the direct-signal query and `isBlockIndirectlyPowered()` as the neighbor-signal query. The Rainbow provider now uses the latter, so ordinary weak neighbor power is recognized. The native regression requires an actual unpowered baseline, an adjacent redstone source, five zero-output/no-progress invocations, and an unpowered state after source removal. Full modular fuel cycles and restart checks remain mandatory. The Folia test now records its initial observed weather-dependent output in the complete 1,200-tick accounting instead of reporting a partial total. No compatibility claims until exact new CI passes; no production recipe or capacity change.

### Creative generator qualification

[Run 47663391421](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47663391421) passed the complete modular-cycle/redstone and six-platform universal gates. New CI keeps the original two default-off native boots and adds two isolated boots: explicit Endless Generator opt-in, then restoring the original default-off configuration. The test-only probe verifies the hidden/null recipe contract, real redstone block and intermediate native wire block-data signals, wrong-data and stale-block refusal, foreign-region rejection in Folia fixtures, actual EnergyNet charge conservation over two powered ticks, and retained energy without new production after opt-out. The aggregate evidence gate requires all four complete logs and restored configuration. Intermediate signal fixtures explicitly set native redstone-wire block data; this does not certify arbitrary redstone circuit propagation. No production code, recipe, capacity or default configuration is changed by this test-only work. New CI results required. Legacy bundle inclusion remains deferred until stable qualification.

### Read-only guide and recipe qualification

[Run 47668789214](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47668789214) passed the full four-boot, six-platform creative opt-in/out and universal receipt gate. The next revision extends the existing Addon Doctor with a read-only native guide/recipe audit: registered root and five child groups, exact item membership, hidden creative item/no survival recipe, all enabled declared crafting recipes against the real Enhanced Crafting Table registration, the three machine-only guide recipes and extra biofuel refinery route, missing/disabled ingredients, and cycles within the addon-owned dependency graph. The existing detached canonical item checks remain. Native non-regionized CI adds deliberate temporary missing/hidden guide entries and duplicate native recipe negative controls, restoring the exact registry state in finally. This is registry/recipe evidence, not connected-player GUI clicks, third-party protection, or historical migration. Regionized Doctor execution remains deferred; no item, balance, recipe, or Legacy bundle changes. Fresh CI required.

### Historical installation guard and reproducible build qualification

[Run 47669576950](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47669576950) passed the four-boot six-platform gate with the expanded read-only Doctor recipe/guide audit. The next production revision refuses known original/rewrite installation markers before writing defaults or registering items: original `config.properties`, rewrite plugin/data folder or configuration keys, unknown existing config and unreadable/oversized config. This is a conservative fresh-install guard, not a world scan or migration. Operators must preserve original data and verify their server has no historical world records; do not delete old files merely to bypass the guard. The CI build independently reruns the baseline build and probe compilation with clean outputs, cache disabled and the same resolved offline dependencies, compares both archives byte-for-byte, and distributes only the first verified raw JAR. No additional distributable artifact, no capacity reduction, and no Legacy ZIP admission yet. New exact-source CI required.

### Refineries: retain unfinished inputs across restart

[Run 47675693486](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47675693486) passed the reproducible baseline and all six four-boot native lanes with the historical installation guard. Legacy 4.1.83's native `MachineProcessor` retains operations only in memory; standard `AContainer.findNextRecipe` consumes ingredients before completion. UltimateGenerators' four single-input refineries now use the existing native `findNextRecipe`, `canProgressOperation`, and `commitOperationInputs` hooks to retain matching ingredients in the real input inventory until the already capacity-checked completion. Missing or incorrect inputs pause progress without additional energy, including when the output has already finished processing. Native input slot movement is allowed only when the same canonical ingredient and sufficient quantity are present. No extra ticker, persistence queue, or copied core implementation. New tests require retained in-flight input and exact remaining charge after an ordinary restart, a fresh fully paid operation and one canonical output, on all platforms and both Folia regions. Already spent progress/energy is not refunded; no crash-atomicity or active generator fuel persistence claim. Fuel, capacity, and item IDs unchanged. Fresh CI required. No Legacy bundle change.

### Idle generator fuel admission and core active-operation handoff

[Run 47681879664](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47681879664) passed all six four-boot lanes, including the new in-flight refinery input restart protections. This revision gates native AGenerator-based equipment on live owned block/data identity and prevents starting a fresh fuel operation when there is not enough buffer room for one production tick. Already-started and paid finished operations retain native progression/completion semantics. The native Reactor production-mode semantics are not changed. Complete Ender and Rainbow fixtures check the idle gate before starting; nine additional generator cases verify stale/foreign data, full and near-full capacity, actual untouched fuel and charge on restart, then a fully paid native burn and exact byproduct even with the final buffer full. No new timer or persistent per-tick writes. Active native fuel restore remains a core lifecycle issue: see [core handoff](docs/core-fuel-persistence-request.md). New CI required; no recipe/rate/ID changes, no bundle admission.

### Isolate native fixture elevations

[Run 47688528783](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47688528783) compiled and reproduced its JAR, and the retained Paper 26.3 and Folia 26.3 consoles show the idle-fuel first-phase checks passing. The run failed at the subsequent solar skylight assertion. The new idle-fuel fixture placed its first generator at the exposed solar panel's exact X/Z, ten blocks above the panel (plus the unrelated test block another four blocks above). The idle-fuel fixture now uses a dedicated origin-relative Y=245 plane; its unrelated blocks at Y=249 are below both solar panels (Y=255), above the refinery restart plane (Y=235) and distinct from the storage plane (Y=220). The solar readiness assertion is retained and now reports actual light levels and highest block Y on failure. No production code changes, no waived checks, and no claim that the failed run qualified the addon. Fresh complete CI required.

### Actual expanded inventory cargo qualification

[Run 47689906810](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47689906810) passed all six four-boot lanes and reproducible universal verification with the idle-fuel guard and corrected solar fixture. New CI-only native CargoNet fixture uses two channels, one manager and a connector inside one owned chunk, delivering a seeded vanilla lava bucket to the only available expanded input slot 48. It then executes all 80 native fuel ticks (800 J), returns exactly one bucket to the only available expanded output slot 53, and withdraws that real byproduct into the receiving native inventory. Full destination controls, non-overwritten fillers, exact source/destination conservation and restart verification are required. The source inventory is deliberately seeded, not a claim that the source machine produces lava. Test-only change, no new production ticks or APIs. Fresh full matrix required. Cross-region cargo, player GUI interaction, historical migration and the outstanding Legacy core reactor/active-fuel lifecycle remain outside this evidence. No bundle mutation.

### Native loaded-block removal and replacement qualification

[Run 47690616763](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47690616763) passed the complete six-platform, four-boot matrix, including real expanded CargoNet insertion and extraction. The exact raw development JAR is artifact 16005565567, 82,493 bytes, SHA-256 `de682c612dfcc1c8533278f8ec44aa01ad4de5564c21de85de4139dc34c21a37`. New test-only replacement fixtures dispatch the real native loaded-block explosion listener using a synthetic EntityExplodeEvent (no actual blast) for a partially processed refinery and an active enlarged lava generator. Each begins with a genuinely completed earlier output and an unfinished operation. Check exact real entity drops, native operation removal, fresh empty menus/charge, stale generator data refusal, untouched newly placed fuel, replacement storage generation marker, and native restart. The bounded test-only entity query stays within the owning chunk. This is not a claim about player clicks, actual explosion geometry, deferred unloaded callbacks or cross-region reactor hazards. No production change or Legacy bundle admission. Fresh CI required.

### Same-position replacement: native core storage blocker

[Run 47715252491](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47715252491) compiled reproducibly and passed five native lanes. Paper 26.3 build 273 passed in-memory loaded-block replacement but its first console ([retained artifact 16015093141](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47715252491/artifacts/16015093141)) contained SQLite foreign-key failures for replacement slot 48, energy-charge, and sfug-replacement-probe at `smoke-world;8203:170:8196`. Core reported failed inventory persistence and unclean database shutdown; the following restart never hydrated the fixture. This is a real intermittent storage failure, not a test timeout to waive. All five other lanes' complete logs were independently checked for these storage failure markers and had none. The root cause is not yet proven; [Legacy issue #725](https://github.com/wickidcow/Slimefun-Legacy/issues/725) tracks native delete/create ordering and generation-safe parent/child persistence. CI now rejects these actual storage failure markers even if the gameplay probe passes and exit is zero, provides replacement coordinate/physical/cache diagnostics, and retains failed disposable world and SQLite evidence separately. No sleep, native retry, disabled foreign keys, or softened replacement checks. No production code change, publication or bundle mutation. Fresh green results alone cannot resolve the intermittent failure; exact corrected core qualification remains required.

### Separate unpublished-core diagnostic lane

[Run 47720786641](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47720786641) passed all six four-boot published-core lanes with strict storage error rejection. This does not clear [Legacy #725](https://github.com/wickidcow/Slimefun-Legacy/issues/725). The current Legacy master is still `426d9a6bcd9f2085c0483ff8880ec8819e602b4a`. Its successful push build [47459964983](https://github.com/wickidcow/Slimefun-Legacy/actions/runs/47459964983) produced raw artifact 15906233899 (8,949,028 bytes, SHA-256 `cb29686b9bfc0641d5e845abcd4e2485303c043942c02c2ae0b9bdd68fc7f4ee`); the downloaded JAR was inspected and CRC verified, and its descriptor is still 4.1.83 despite differing from the published bytes. The separately pinned diagnostic workflow consumes the exact earlier green raw addon and probe plus this actual master build on Paper 1.21.11/132, Paper 26.3/273 and private Folia 26.3/3. It verifies upstream run/artifact identity, exact bytes and the prior baseline receipt, rejects mixed candidate/published receipts, and emits diagnostic-only results. It never republishes or rebuilds the addon, changes the primary core pin, or claims the known issues are fixed. Cross-repo download may need a read-only `LEGACY_ACTIONS_READ_TOKEN` secret scoped to the Legacy repository; if unavailable, the separate diagnostic must fail closed. No Legacy bundle mutation or stable admission.

### Persisted-row audit and second confirmed replacement failure

The first isolated unpublished-master diagnostic [47722647196](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47722647196) passed Paper 1.21.11, Paper 26.3 and experimental Folia 26.3 with the exact prior green addon/probe and reviewed current master JAR. The concurrent published-core run [47722647020](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47722647020) reproduced [Legacy #725](https://github.com/wickidcow/Slimefun-Legacy/issues/725) on Folia: replacement refinery at smoke-world;4100:210:4100, slot 20 and sfug-replacement-probe foreign-key failures, followed by unclean database shutdown despite native first-phase PASS. Retained console artifact 16018341999 and failed world artifact 16018386839. Independent archive inspection showed that the original collector retained the world, but **no SQLite database**: Legacy's pinned SlimefunDatabaseManager uses data-storage/Slimefun/block-storage.db and profile.db, not plugins/Slimefun. Both failure collectors now retain that actual isolated directory including hidden lifecycle markers. New mandatory first/restart audits copy the stopped database and any sidecars into a private temporary directory, check SQLite integrity and foreign keys, exact replacement parent IDs, generation marker, charge, sole expected inventory slot, native binary envelope and payload digest, plus the actual clean-shutdown marker. Both receipt verifiers require the two hashed audit reports; unit controls exercise missing/changed parents, stale metadata/charge, missing/extra slots and altered reports. Native restart remains the proof of actual item identity/quantity; the Python audit does not deserialize item NBT. No production code, raw addon, core pin, release or bundle change. A new green result is not a fix for the intermittent core issue.

### Confirmed current-master replacement ordering defect

The direct SQLite audit passed five published-core lanes and both Paper candidate lanes. Both Folia runs [47723755576](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47723755576) and [47723755565](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47723755565) failed the storage log gate. Actual retained databases establish missing enlarged lava parent records on both published and current-master core bytes. The exact source/JAR queue-ordering witness, actually executed locally against the pinned master artifact, demonstrates create/delete/recreate compaction reordering and silent child loss without timing. See [deterministic storage diagnosis](docs/replacement-queue-diagnosis.md) and Legacy #725. The runner now also records diagnostic-only stopped database reports when a boot fails before the normal audit, without altering the original failure or accepting a failed receipt. No production addon changes, core edits, bundle admission or release. Fresh primary validation is required; a clean native run does not clear this demonstrated core defect.

### Ready for reviewed Legacy 4.1.84 candidate versions

The candidate harness previously hardcoded the 4.1.83 startup string even when testing unpublished core bytes. It now takes the expected descriptor version from the reviewed, exact candidate lock; verifies the actual core descriptor before staging, requires exact matching enable and disable version markers on every boot, and retains that version in the runtime receipt. Published-core validation remains fixed to the actual 4.1.83 release and refuses candidate provenance. Candidate lock shape, repository, artifact names, IDs, SHA-256 and complete reviewed server lanes are validated before download; the separate candidate workflow now also verifies the reviewed baseline addon run and all three artifact IDs through the Actions API. Unit tests reject wrong versions, prefix matches, mixed provenance and malformed pins. This prepares a future reviewed 4.1.84 candidate without pretending it exists yet. No core pin, production addon byte, recipe, rate, release or bundle change; all new CI required. Legacy #725 remains open.

### Connected-player guide and Enhanced Crafting Table qualification

Both version-aware workflows [47725358589](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47725358589) and [47725358231](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47725358231) passed. The known intermittent Legacy #725 remains unresolved. New mandatory baseline Paper 1.21.11 build 132 lane uses the same raw JAR and internal probe, an isolated loopback server and an actual offline wire player. It observes real join/profile/quit, opens the native guide recipe for Biofuel Pellet (1) and Glass Electricity Transmitter (4), verifies grid and canonical output, invokes the actual Enhanced Crafting Table handler with real dispenser contents, tests cancelled craft, completed craft and no duplicate output, and checks unchanged recipe templates. The npm manifest and lock are the already reviewed Legacy client dependency pins from core 426d9a6bcd9f2085c0483ff8880ec8819e602b4a at scripts/runtime/live_identity_monitor/client; the test-specific client and probe are separate from production. No simulated player or manual event dispatch for craft. The handler is invoked on the server side, not via a packet-level mouse click; no protection-plugin or cross-version client claim. Aggregate qualification additionally requires the exact connected-player receipt and logs. No production changes; fresh CI required. No release or bundle mutation.

### Connected crystal interaction controls

The Paper 1.21.11 connected-player job of [47726836459](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47726836459/artifacts/16019798916) passed actual guide display and native ECT cancellation/consumption/quantity checks. The new test-only revision extends that same real player and isolated server to the production Ender Crystal Enhancer listener. It dispatches synthetic Bukkit entity interaction events (not mouse packets), verifies canceled/offhand/vanilla look-alike/invalid structure and two real Legacy item permission denials preserve input and link state, requires exactly one canonical enhancer consumed on initial binding, no extra consumption or token changes on duplicate/occupied sockets, and exactly one consumed on replacement after the old entity is removed. It then checks the listener-created link through a full native rune fuel cycle and canonical Stone Chunk return. Real permission-service settings are restored and no third-party protection provider is mocked. Exact connected receipt requires the new result. No production recipe, energy rate, ID, or bundle change. Fresh full CI required; the known native core replacement race remains unresolved.

### First corrected storage core: exact PR-build diagnostics

Legacy [PR #730](https://github.com/wickidcow/Slimefun-Legacy/pull/730) introduced FIFO lifecycle barriers in the storage queue. Its first core build [47730497581](https://github.com/wickidcow/Slimefun-Legacy/actions/runs/47730497581) passed, with 19 of 22 workflows successful; the remaining bundle build hit Maven Central HTTP 429 for maven-install-plugin 3.1.4, and the dependent full-stack and Folia admission workflows could not retrieve the bundle. The exact raw core artifact 16021008179 is 8,950,054 bytes, SHA-256 `a0c24b687d6676bc7cfbe489f153029d30791157c706034ee1fb95fc6ace75b4` per build checksum and raw-upload metadata. Its actual CI checkout is merge commit `292700945a5695c9a6d841b5fede19c0d4f437fa`, not the PR head reported by the Actions API. The immutable merge commit parents and tree were independently verified. The diagnostic lock now pins both revisions, base, PR number and tree; CI verifies the exact successful build/run, actual merge commit parents/tree, reviewed raw bytes and existing addon/probe baseline. Three separate native lanes retain strict replacement and stopped-database checks. The existing published-core six-platform gate remains unchanged. This is not a complete fix for Legacy #725: deferred save generation ownership and other controller ordering still require work. No release, production addon changes or bundle admission.

The first diagnostic run 47737534728 failed closed before runtime because GitHub's actual nested PR head/base repository objects contain `id`, `url` and `name`, not `full_name`. The retained failure artifact 16023829150 was downloaded and inspected. The provenance check now uses the immutable reviewed repository ID 1309316921 at run and nested PR levels, checks the head ref, and retains exact SHA/tree/parent checks. Negative controls reject mismatched repository IDs. Independently downloaded raw core artifact 16021008179: 8,950,054 bytes, the exact pinned SHA-256, complete ZIP CRC success, no duplicate names, Slimefun descriptor 4.1.83. New diagnostic CI required; no claim from the failed provenance check.

The second diagnostic run 47737920096 failed closed again. Inspection of the actual downloaded artifact 16024986800 shows the nested `pull_requests[0].head.sha` is now db5d05ed (the later PR update), while the immutable `run.head_sha` remains 89dd3f37 and the exact merge commit's parents/tree remain unchanged. The nested PR association is therefore checked for PR number, repository IDs and refs, not mutable current head/base SHA. Historical revisions are still verified using the immutable run head and both ordered merge-commit parents, pinned tree and raw artifact hash. Regression covers advancing live head/base with unchanged historical evidence. No native results from either failed diagnostic.

### Retired inventory generation candidate

The first storage queue correction passed all three native exact-core diagnostics in [run 47741822779](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47741822779). Legacy PR #730 head `ea390922b8cd9241b9dd116a337245149cea2a08` additionally serializes metadata set/delete and retires removed block inventory save generations, with late success/failure regression tests. Its build [47742204680](https://github.com/wickidcow/Slimefun-Legacy/actions/runs/47742204680) passed. The raw JAR artifact 16027135021 was independently downloaded: 8,950,800 bytes, SHA-256 `995170d179c5e06859cd4b55c7059bcf5d8d2a99a9f368a21dc45fa30ee604aa`, valid CRC, unique entries, descriptor version 4.1.83. Actual merge checkout `69ca7c9472ab4224e6439e952642b6932ca7ef3d` and ordered parents/tree verified. Pin that exact core for the next three-lane diagnostic, keeping the same previously reviewed addon/probe, strict stored-row audits, immutable published baseline and separate diagnostic scope. Legacy 19/22 workflows green; two addon build jobs (GeneticChickEngineering and MilitaryArsenal) hit Maven Central HTTP 429 for maven-install-plugin 3.1.4, blocking the bundle and dependent full-stack/Folia admission checks. This new core is not yet runtime-qualified by UltimateGenerators. Delayed metadata, additional removal/move paths and active fuel persistence remain under review. No production addon or bundle changes.

### Metadata retirement candidate and another published-core failure

The retired-inventory correction passed all three strict native diagnostic lanes in [47745962169](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47745962169). In contrast, the immutable published 4.1.83 baseline reproduced #725 on Folia in [47745962215](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47745962215). The retained log 16027179454 shows foreign-key failures for the east replacement refinery slot 20 and generation marker. Independently inspected retained DB artifact [16027573378](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47745962215/artifacts/16027573378): SHA-256 `45b57a6f0466d09799a3cff649e3150e01df1e17570dd7e2ab2162b742a63ae2`, 393 block parents, zero parent/KV/inventory rows at smoke-world;4100:210:4100, integrity_check=ok, no foreign_key_check violations, no clean-shutdown marker. The failure was not waived; the aggregate published-core gate remains blocked. New diagnostic pins metadata-retirement core artifact 16027554105, build [47746018320](https://github.com/wickidcow/Slimefun-Legacy/actions/runs/47746018320), PR head `d17b690c1ce99381fdae48b0923888f9c3b09670`, actual merge checkout `9df1c00c2e2a69c3dba78500b296faddad0ce26b`, verified ordered parents/tree. Downloaded raw 8,950,938-byte JAR SHA-256 `30538842bda94a22c11590abbd15d0c78957b6bc065438274075d70f68524655`, CRC/unique names and 4.1.83 descriptor verified. Same reviewed addon/probe and strict separate candidate lanes; new core native tests required. No published-core pin change, release or bundle admission.

### Six-platform corrected-core qualification

The metadata-retirement core passed all three exact native diagnostic lanes in [47747026627](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47747026627). The immutable published 4.1.83 baseline independently reproduced the replacement defect on Purpur 26.3 in [47747026618](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47747026618): raw log 16028666641 and retained DB artifact 16028244809. Direct read-only inspection of the DB (SHA-256 `43a087a98806556e6a4494f57d3a417d23b378923d2bb42d72d8bb373cc79c42`) found 200 parents, zero parent/data/inventory rows at smoke-world;8203:170:8196, integrity_check=ok, no foreign_key_check rows, and no clean-shutdown marker. Slot 48, charge and replacement marker writes failed with FK errors. All five other runtime lanes and connected-player passed; published aggregate was skipped. No waiver. Legacy PR #730 head 068d581c3d138d58e00cbee398b754dba6f8e60d core build [47747162425](https://github.com/wickidcow/Slimefun-Legacy/actions/runs/47747162425) passed; actual merge checkout 92ff77c8a5ddd0edfa429d6e00e4abb00bae2479, ordered parents/tree verified. Downloaded raw JAR 16027898783, 8,951,074 bytes, SHA-256 `9243015c0e14a721cd53290f8ca4b1f4035ea78a825781537c99d63c282ce40a`, CRC and 5270 unique names, descriptor 4.1.83 verified. The diagnostic matrix now requires all six platforms (Paper 1.21.11/26.2/26.3, Purpur 26.3, Folia 26.3, Leaf 26.2) pinned to the exact previously verified server builds and hashes in the independently downloaded baseline receipt (SHA-256 59e309f34f38efa1000b55513219aaba70ca53bb251022a61d0171d395b4a4d3). Legacy 21/22 workflows green, including addon bundle and Folia admission; the remaining full-stack Paper 26.3 runtime failed its complete-log gate after the Networks/Fluffy conservation probe passed, with a shutdown watchdog trace in vanilla server tasks and spark stop, not a demonstrated storage race or addon defect. Retain that failure separately. No published-core pin substitution or stable release; movement and other removal paths and active fuel lifecycle are not fully qualified.

### Refinery native ticker context protection

The previously reviewed Legacy storage-correction JAR passed the complete six-platform exact-core diagnostic [47824672569](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47824672569). Published-core run [47824672299](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47824672299) failed Folia, Purpur and Leaf at the existing native storage write-error gate; all three Paper lanes and connected-player checks passed, aggregate correctly skipped. Legacy's later inventory-chain correction build 47825120672 failed its invariant step; its newer bytes are not qualified. The addon now independently guards the four refinery tickers before delegating to the exact native AContainer ticker, preserving the native scheduling policy, unique tick callback, operation context and recipe processing. Refuse wrong item, absent/unloaded/pending-removal data, wrong coordinates or cache generation and foreign Folia region. The non-regionized asynchronous native ticker is not forced onto the main thread and no extra world-state read or ticker is added. Mandatory refinery restart and replacement fixtures now exercise invalid ticker context at idle and during work, then valid native progress and existing restart/input/output checks; stale old-menu test uses a deliberately seeded detached test-only inventory. All four refinery IDs, ingredients, recipes, rates, capacities, and production distribution naming are unchanged. Fresh exact-source CI is required; this does not prove a race-free Legacy core lifecycle, restore active consumed fuel or admit thermal reactor Folia support. No change to the published core pin, Legacy repository or addon bundle.

### Same-build corrected-core diagnostics

The six-platform historical candidate workflow continues to pin and replay the previously verified addon/probe. In addition, the normal development-branch build now tests its **current** reproducibly built raw addon and runtime probe on all six reviewed server pins using the exact reviewed unpublished core. The build job supplies independent addon/probe digests; native jobs verify source, reproducibility, archive integrity and core provenance before installation. Candidate receipts and failure archives are named separately, and the published-core runtime and connected-player aggregate remains unchanged. The cross-repository read token is used only on the owned development branch (push or manual dispatch), never on a PR checkout. These are diagnostic-only receipts, not stable release approval or Folia admission. Four input-verification tests cover provenance separation, mixed hashes/source, changed core, missing reproducibility and unexpected production descriptors. New CI required.

### Live thermal reactor menu navigation

The refinery context protection passed all nine jobs in [47942781205](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47942781205). The thermal reactor now preserves the native menu rendering but re-resolves the source and access port for each mode/navigation click; both registered item permission and native menu protection are checked, missing, locked, pending-removal and stale physical port states are rejected, and the original captured callback cannot open an old port. The mode handler checks the current live reactor menu before toggling its existing native mode key. Source bounds checks and locked port rejection also apply to native energy/access-port lookup. The connected-player probe exercises the real menu handlers with actual configurable item permissions, valid mode toggling, pending removal, stale material, missing port and discovery of a newly placed port from a previously rendered button. The receipt requires an explicit reactor menu PASS. These are server-invoked menu controls, not wire clicks or third-party protection certification. This change does not fix the reverse core ReactorAccessPort navigation callback, native hazard scheduling or active consumed-fuel persistence; Folia thermal processing remains paused. No recipe, rate, capacity, fuel, coolant or ID changes. Fresh exact-head CI required.

### Connected reactor research fixture correction

Run [47944767891](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47944767891) passed all 12 native platform jobs (six published-core, six corrected-core) and the reproducible build. The connected-player gate failed its initial positive-use control, before reaching the new reactor menu callbacks. Retained logs [16115548012](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47944767891/artifacts/16115548012) show both native guide/craft cases and crystal interaction passed first. Source review of Legacy SlimefunItem.canUse confirms item permissions alone do not grant use of an item with locked research. The fixture now saves the original research state, unlocks the required native research, reports item-specific permission/research diagnostics, verifies that temporarily locking the access port research denies navigation, and restores all original research and permission state. Production access controls, existing negative tests and the mandatory connected-player receipt remain unchanged. Exact-source validation is required; no waiver or release approval.

### Corrected-core matrix aggregate

The current-addon corrected-core jobs now have a separate aggregate that revalidates all six retained receipts against the same reproducible build outputs, exact reviewed core and server pins, historical build provenance and raw core artifact digest. It reruns the native console and storage evidence checks, checks the Leaf loader evidence and requires the exact retained per-lane receipt. The aggregate refuses missing or extra lanes, altered receipts and mixed core/artifact provenance. It produces a diagnostic-only matrix receipt independent of the published-core aggregate. It does not waive connected-player checks or authorize a release. New matrix-contract tests added; fresh CI required.

### Reactor initialization timing and idle fuel protection

Run [47949786106](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47949786106) passed the reproducible build, all 12 native runtime jobs and the separate corrected-core matrix aggregate (raw receipt artifact 16118487459). The connected-player log [16119111061](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47949786106/artifacts/16119111061) was downloaded and inspected: both guide/craft cases and the crystal listener passed, the initial item/research checks passed, but the reactor fixture checked its mode immediately after placing it and reported "Unexpected initial reactor mode". Core BlockMenuPreset.newInstance schedules via Slimefun.runSyncAt even on Paper. The test now awaits the actual native initialization of both reactor and port, with bounded owner-thread polling, retaining the research/permission checks and only reporting connected PASS after asynchronous completion and cleanup. It does not supply default mode metadata, fake native callbacks or waive the failure. Production Thermal Neutron Reactor now also refuses a new Generator-mode fuel start unless the buffer can fit one complete paid tick, while retaining full-buffer Production-mode starts, ongoing native operation progression and pending byproducts. Native thermal probe explicitly verifies full/one-short Generator-mode admission rejection, full-buffer Production-mode positive control, and the existing full 2,400-tick cycle with exact energy/coolant/byproduct conservation. Folia thermal processing remains paused, consumed-fuel restart restoration still needs the native core contract. No recipe, capacity, output rate or ID changes. Fresh exact-head CI required.

The initial idle-fuel change failed compilation in [47952599621](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47952599621) because it used the newer location-aware capacity overload from Legacy master. Published v4.1.83 exposes only `getCapacityLong()`. The thermal reactor has a fixed capacity, so both the production admission check and native probe now use the existing no-argument long API, with unchanged capacity and test assertions. No runtime result was produced by the failed build; fresh validation is required.

### Shared idle-fuel admission and corrupt-charge controls

Ordinary fuel generators and the Thermal Neutron Reactor now share an overflow-safe idle admission predicate. A malformed, negative or over-capacity persisted charge is not free buffer space: idle Generator-mode processing returns zero without consuming the ingredient or rewriting the original stored value. Preserve native unchargeable-generator behavior, active operations and intentional full-buffer reactor Production mode. Unit controls exercise the exact one-tick threshold, one-joule-short rejection and long bounds. Native idle-fuel probes add malformed/negative/out-of-range charge controls with exact restoration of the prior fixture value; the thermal cycle progresses its first tick at exactly 448 J of free capacity before completing its existing conservation test. No production recipes, capacities, rates or IDs change. This does not restore already consumed active fuel, nor repair historical corrupted charge automatically. Fresh CI required.
