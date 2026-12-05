# UltimateGenerators for Slimefun Legacy

An independently implemented Java addon for [Slimefun Legacy](https://github.com/wickidcow/Slimefun-Legacy), maintained by wickidcow. **Development preview; not yet certified for production.**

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

- Ender Crystal Generator: 512 J/s nominal, 14,336 J buffer. Fuel: Complex Ender Rune; returns Stone Chunk. Place the generator directly above its registered Base, with the registered Stabilizer immediately below the Base.
- Rainbow Reactor: 1,536 J/s nominal, 32,768 J buffer. Fuel: Rainbow Alloy; returns Magnesium Dust. Place the generator above four consecutive registered Reinforced Rainbow Glass blocks.

Only two or four loaded block-cache identities are inspected per generation call. Missing, unloaded, removed, disabled or incorrectly ordered modules pause native fuel processing. All locations share the generator's X/Z chunk; the code does not scan entities, force-load chunks, or create repeating tasks. Actual world/cache reconciliation, fuel pause/resume and region safety remain runtime gates. This preview deliberately does not reproduce the original live crystal enhancement, giant Rainbow enclosure, weather bonus or blast-resistant glass. Those are parity tasks, not implemented features. Recipes and rates are provisional.

## Creative Endless Generator

`SFUG_ENDLESS_GENERATOR` is registered with no survival crafting recipe and is hidden from the guide by default. The default configuration disables new power production. A server administrator must explicitly set `creative-endless-generator: true` and restart before distributing it. At redstone signal 0 it produces no power; each signal level contributes 256 J/Slimefun tick, up to 3,840 J/tick (nominal 7,680 J/s). The buffer is 3,840 J. Disabling production does not erase an existing stored charge.

World access requires the owning scheduler context and an already loaded chunk. The generator has no repeating task and uses an inert obsidian shell. Modular generation now also verifies the actual physical module material alongside the cached identity, with same-chunk bounds and ownership checks.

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

Use `-PpaperApiVersion=26.3.build.273-stable` for the newer API compilation lane. The 26.3 API build is pinned; the 1.21.11 coordinate remains a snapshot, so compile evidence must record the resolved version, and a production release needs an exact tested server/core pair. The CI artifact is a standalone addon jar, not a shaded copy of Slimefun. A separate native smoke stage boots the pinned published core and exact addon jar twice in an isolated disposable server, checks registration and clean process exit, and preserves the exact server build and SHA-256 receipts plus both logs. It is a startup/restart check only, not a gameplay or migration test.

## Next milestones

1. Validate the implemented diesel and biofuel refinery chains, including canonical outputs, blocked-output, cargo and restart tests.
2. Validate the implemented battery, capacitor and long-capacity progression; test over-int charging/discharging, restart and third-party consumers. Audit IDs against all maintained addons.
3. Validate Quantum Solar, Reaction Generator and Thermal Neutron Reactor. Test coolant depletion, explosion events, access-port transfer and output blockage on disposable worlds; audit region ownership. Validate the new modular column previews, then address remaining live crystal and Rainbow structure parity, and validate the creative Endless Generator with bounded work and explicit location ownership.
4. Audit historical item IDs, research, block/menu persistence and migration before enabling legacy upgrade support.
5. Real server tests for guide, fuel consumption, cargo, restart, blocked outputs and energy accounting; Paper/Purpur first, Folia and Leaf only after explicit scheduler/runtime evidence. Do not add to the official addon bundle until validated.

Issues: https://github.com/wickidcow/SF_UltimateGen/issues
