# Historical compatibility inventory — read-only design record

Reviewed the original [freeze-dolphin/UltimateGenerators at 22f0136](https://github.com/freeze-dolphin/UltimateGenerators/blob/22f013651ef97b6dd923151d5ad0079bada858f8/src/main/java/io/freeze_dolphin/ultimate_generators/UGImplementor.java) and the later [UltimateGenerators2 catalogue at 224257a](https://github.com/GuizhanCraft/UltimateGenerators2/blob/224257ae161106500dd6d69126215d8262c271c9/src/main/kotlin/net/guizhanss/ultimategenerators2/implementation/UGItems.kt) and [setup](https://github.com/GuizhanCraft/UltimateGenerators2/blob/224257ae161106500dd6d69126215d8262c271c9/src/main/kotlin/net/guizhanss/ultimategenerators2/implementation/setup/UGItemSetup.kt).

This is a source-derived inventory of candidate identities, NOT an automatic migration table. The original contains commented-out experiments and the rewrite declares some items that it does not register. No historical JAR, world database, serialized item or entity fixture has been verified yet. Never use this document to bulk rewrite inventory or block IDs. Some old IDs belong to Slimefun core or other addons.

| Historical identifier | Current concept candidate | Qualification |
| --- | --- | --- |
| `ADVANCED_BATTERY` | `SFUG_ADVANCED_BATTERY` | Concept match only; recipe, material or state not certified |
| `ADVANCED_ELECTRICITY_STORAGE` | `SFUG_ADVANCED_ELECTRICITY_STORAGE` | Concept match only; recipe, material or state not certified |
| `ALPHA_BATTERY` | `SFUG_ALPHA_BATTERY` | Concept match only; recipe, material or state not certified |
| `ALPHA_ELECTRICITY_STORAGE` | `SFUG_ALPHA_ELECTRICITY_STORAGE` | Concept match only; recipe, material or state not certified |
| `BASIC_ELECTRICITY_STORAGE` | `SFUG_BASIC_ELECTRICITY_STORAGE` | Concept match only; recipe, material or state not certified |
| `BETA_BATTERY` | `SFUG_BETA_BATTERY` | Concept match only; recipe, material or state not certified |
| `BETA_ELECTRICITY_STORAGE` | `SFUG_BETA_ELECTRICITY_STORAGE` | Concept match only; recipe, material or state not certified |
| `BIOFUEL_BUCKET` | `SFUG_BIOFUEL_PELLET` | Material and container semantics changed |
| `BIOFUEL_GENERATOR` | `SFUG_BIOFUEL_GENERATOR` | Concept match only; recipe, material or state not certified |
| `BIOFUEL_REFINERY` | `SFUG_BIOFUEL_REFINERY` | Concept match only; recipe, material or state not certified |
| `BIOMASS_BUCKET` | `SFUG_BIOMASS_BRIQUETTE` | Material and container semantics changed |
| `BIOMASS_EXTRACTION_MACHINE` | `SFUG_BIOMASS_EXTRACTOR` | New recipe and machine ID |
| `DIESEL_BUCKET` | `SFUG_DIESEL_FUEL_CELL` | Material and container semantics changed |
| `DIESEL_GENERATOR` | `SFUG_DIESEL_GENERATOR` | Concept match only; recipe, material or state not certified |
| `DIESEL_REFINERY` | `SFUG_DIESEL_REFINERY` | Concept match only; recipe, material or state not certified |
| `DRAGON_BREATH_GENERATOR` | `SFUG_DRAGON_BREATH_GENERATOR` | Concept match only; recipe, material or state not certified |
| `ELECTRICITY_STORAGE_UNIT` | `SFUG_ELECTRICITY_STORAGE_UNIT` | Concept match only; recipe, material or state not certified |
| `ENDER_CRYSTAL_ENHANCER` | `SFUG_ENDER_CRYSTAL_ENHANCER` | New bounded UUID/token link; historical entities unresolved |
| `ENDER_CRYSTAL_GENERATOR` | `SFUG_ENDER_CRYSTAL_GENERATOR` | Simplified preview; not equivalent |
| `ENDER_CRYSTAL_GENERATOR_BASE` | `SFUG_ENDER_CRYSTAL_GENERATOR_BASE` | Simplified preview; not equivalent |
| `ENDER_CRYSTAL_GENERATOR_STABILIZER` | `SFUG_ENDER_CRYSTAL_GENERATOR_STABILIZER` | Simplified preview; not equivalent |
| `ENDER_LUMP_4` | `SFUG_ENDER_LUMP_4` | Concept match only; recipe, material or state not certified |
| `ENDLESS_GENERATOR` | `SFUG_ENDLESS_GENERATOR` | Concept match only; recipe, material or state not certified |
| `ENERGY_ACUMULATED_ENDER_CRYSTAL` | `SFUG_ENDER_CRYSTAL_ENHANCER` | Historical name differs; live entity migration unresolved |
| `ENLARGED_BIO_REACTOR` | `SFUG_ENLARGED_BIO_REACTOR` | New native 54-slot layout; historical menu migration unresolved |
| `ENLARGED_COAL_GENERATOR` | `SFUG_ENLARGED_COAL_GENERATOR` | New native 54-slot layout; historical menu migration unresolved |
| `ENLARGED_COMBUSTION_REACTOR` | `SFUG_ENLARGED_COMBUSTION_REACTOR` | New native 54-slot layout; historical menu migration unresolved |
| `ENLARGED_LAVA_GENERATOR` | `SFUG_ENLARGED_LAVA_GENERATOR` | New native 54-slot layout; historical menu migration unresolved |
| `GAMMA_BATTERY` | `SFUG_GAMMA_BATTERY` | Concept match only; recipe, material or state not certified |
| `GAMMA_ELECTRICITY_STORAGE` | `SFUG_GAMMA_ELECTRICITY_STORAGE` | Concept match only; recipe, material or state not certified |
| `GLASS_ELECTRICITY_TRANSMITTER` | `SFUG_GLASS_ELECTRICITY_TRANSMITTER` | Concept match only; recipe, material or state not certified |
| `HEAVY_WATER_BUCKET` | `SFUG_HEAVY_WATER_CANISTER` | Material and container semantics changed |
| `HEAVY_WATER_REFINING_MACHINE` | `SFUG_HEAVY_WATER_REFINING_MACHINE` | Concept match only; recipe, material or state not certified |
| `KAPA_ELECTRICITY_STORAGE` | `SFUG_KAPPA_ELECTRICITY_STORAGE` | Spelling and capacity changed |
| `LAMBDA_ELECTRICITY_STORAGE` | `SFUG_LAMBDA_ELECTRICITY_STORAGE` | Concept match only; recipe, material or state not certified |
| `LIQUID_STORAGE_EXPANSION` | `SFUG_LIQUID_STORAGE_EXPANSION` | Crafting component for enlarged generators; not migration certified |
| `MAGNESIUM_GENERATOR` | None | Conflicts with native core identity; do not alias |
| `MAGNESIUM_SALT` | None | Conflicts with native core identity; do not alias |
| `MODULAR_GENERATOR_REGULATOR` | `SFUG_MODULAR_GENERATOR_REGULATOR` | New crafting component; no migration alias |
| `NETHER_STAR_GENERATOR` | `SFUG_NETHER_STAR_GENERATOR` | Original only; new recipe |
| `NEUTRON_MODERATOR` | `SFUG_NEUTRON_MODERATOR` | Concept match only; recipe, material or state not certified |
| `PHI_ELECTRICITY_STORAGE` | `SFUG_PHI_ELECTRICITY_STORAGE` | Concept match only; recipe, material or state not certified |
| `QUANTUM_SOLAR_GENERATOR` | `SFUG_QUANTUM_SOLAR_GENERATOR` | Concept match only; recipe, material or state not certified |
| `RAINBOW_ALLOY` | `SFUG_RAINBOW_ALLOY` | Concept match only; recipe, material or state not certified |
| `RAINBOW_REACTOR` | `SFUG_RAINBOW_REACTOR` | Full fixed enclosure and weather behavior; same-chunk constraint, migration unverified |
| `REACTION_GENERATOR` | `SFUG_REACTION_GENERATOR` | Concept match only; recipe, material or state not certified |
| `REINFORCED_RAINBOW_GLASS` | `SFUG_REINFORCED_RAINBOW_GLASS` | Native WitherProof block; historical presentation/identity unresolved |
| `RUNE_COMPLEX_ENDER` | `SFUG_RUNE_COMPLEX_ENDER` | Concept match only; recipe, material or state not certified |
| `SOLID_STORAGE_EXPANSION` | `SFUG_SOLID_STORAGE_EXPANSION` | Crafting component for enlarged generators; not migration certified |
| `THERMAL_NEUTRON_REACTOR` | `SFUG_THERMAL_NEUTRON_REACTOR` | Concept match only; recipe, material or state not certified |
| `THERMAL_NEUTRON_REACTOR_COOLANT_CELL` | `SFUG_THERMAL_NEUTRON_REACTOR_COOLANT_CELL` | Concept match only; recipe, material or state not certified |

## Balance and upgrade risks

The rewrite actually registered its six craftable capacitor tiers with capacities 640, 2,560, 5,120, 40,960, 327,680 and 2,621,440 J. Kapa and Phi were hidden/noncraftable at 20,971,520 and 167,772,160 J. Current SFUG tiers are intentionally different experimental designs, ranging from 1,048,576 to 4,294,967,296 J; Kappa and Phi are currently craftable. A separate balance decision and native energy tests are required before release. Never infer a safe energy conversion ratio from matching names.

The rewrite's modular setup was commented out. The original includes an enhancer, real crystal binding, expanded storage menus and a much larger rainbow structure. The current Rainbow design restores the full bounded enclosure with a same-chunk constraint; previous compact preview columns are unsupported. The Ender design still differs from the original. Do not silently convert a functioning historical structure to a different design.

## Required migration evidence

1. Obtain exact historical JARs and isolated fixture worlds/items, with their real Slimefun IDs and stored metadata.
2. Identify ownership from historical plugin/source/version and persisted records; reject ambiguous IDs, particularly MAGNESIUM_SALT and MAGNESIUM_GENERATOR.
3. Check serialized item material, metadata, model, display and PDC identity without mutating original stacks.
4. Inspect block/menu persistence, fuel operations, energy charge, module associations and linked entities; preserve quantity and exact charge.
5. Implement a read-only report first, then an explicit backed-up opt-in conversion with round-trip and rollback tests. Unsupported records remain unchanged. Slimefun Doctor should not mistake this inventory for a migration authorization.

No historical aliases are registered and no automatic migration is enabled by this development change.

## Doctor integration

The addon now exposes a read-only `AddonDoctor` service for its current catalogue and detached canonical copies. This is not a historical migration provider. A matching old identifier remains only a design candidate until genuine source and state fixtures establish safe conversion.

### Storage balance decision before publication

All eight current capacities remain deliberate provisional values; the native solar/storage tests pin these values for technical validation, not an economy recommendation. For example, Basic 1,048,576 J is 1,638.4 times the historical 640 J, and Phi 4,294,967,296 J is 25.6 times historical 167,772,160 J, while historical Kapa/Phi were noncraftable. Before the first stable release, decide whether to retain the new progression or rebalance the craftable tiers and restrict the end tiers. Any reduction on already tested worlds needs explicit safe stored-charge treatment rather than silent truncation. No migration or capacity reduction in this revision.

### Fresh-install guard

Original v1.0.8 source uses Bukkit plugin name `UltimateGenerators` and `config.properties` ([descriptor](https://github.com/freeze-dolphin/UltimateGenerators/blob/v1.0.8/src/main/resources/plugin.yml), [configuration](https://github.com/freeze-dolphin/UltimateGenerators/blob/v1.0.8/src/main/resources/config.properties)). The rewrite's source describes `UltimateGenerators2` and historical `auto-update`, `lang`, `glass-electricity-transmitter` and `ender-crystal-generator` config keys ([configuration](https://github.com/GuizhanCraft/UltimateGenerators2/blob/224257ae161106500dd6d69126215d8262c271c9/src/main/resources/config.yml), [build descriptor](https://github.com/GuizhanCraft/UltimateGenerators2/blob/224257ae161106500dd6d69126215d8262c271c9/build.gradle.kts)). UltimateGenerators 3.0.X now refuses these recognizable installation markers (including an installed rewrite plugin or sibling data directory) before registering any item or writing defaults. An unknown existing config also fails closed. Existing 3.0.X preview configuration remains accepted. This is source-based detection; the official original v1.0.8 release asset exists but its actual JAR/world bytes have not been inspected here. The absence of markers does not prove that no old item or machine exists in the database. Back up the entire server and use a new disposable world for evaluation. Do not delete historical files to bypass the guard. No conversion, database scan, alias, or automatic deletion is authorized.
