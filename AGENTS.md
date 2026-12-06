# UltimateGenerators development instructions

## English-first requirement

- Write all addon-owned player-facing text, guide categories, item names and lore, recipe descriptions, menu titles, errors, configuration comments/defaults, documentation and startup messages in English.
- Keep the original author and upstream project attribution; do not copy upstream translations or assets without the appropriate rights.
- Do not require GuizhanLibPlugin or an external translation plugin for English text.
- Native Minecraft/Slimefun labels may follow their own localization settings.
- Keep identifiers, stored inventories and machine data separate from human-readable presentation. Do not rewrite old item stacks or change IDs just to translate names.
- If optional localized resources are introduced later, provide a complete English fallback and explicitly scope the English-source guard to the English resources.
- Review actual guide/menu appearance and canonical outputs during runtime validation. The source-script guard cannot prove wording is idiomatic English or certify runtime translation.

## Engineering and release

Use the modern Slimefun Legacy API, Java 25 build toolchain and Java 21 bytecode. Prefer native machine and energy facilities over separate ticking loops. Keep all recipes and fuel identities stable after publication. Verify both compile lanes, runtime behavior and migration before claiming compatibility or admitting this addon to the official bundle. Do not advertise Folia or Leaf without explicit runtime evidence.

## Universal distribution contract — owner directive

- Maintain one 3.0.X version in `gradle.properties`. The only distributable filename is exactly `SF_UltimateGenerator3.0.X.jar`, with X replaced by the patch number. Do not add Minecraft, Paper, Purpur, Folia, Leaf or SNAPSHOT suffixes, and do not wrap the distribution JAR in a ZIP.
- Build the distribution once against the supported 1.21.11 API baseline, with Java 21 bytecode. Use separate compile-only modern API verification and checksum-verified runtime lanes consuming the identical artifact. Never publish the modern compile check or a Folia test-only descriptor copy as a second distribution.
- Target one JAR for 1.21.11 through 26.3+ wherever the matching Legacy core and server are validated. Follow the core's version-specific support boundaries; future releases and 26.1.2 advisory runtime are not automatically certified.
- Increment the patch version for each distinct public release; never replace published release assets. Internal test-probe/log artifacts are not distributable addons.

## Official Legacy addon-bundle admission — owner directive

Once UltimateGenerators is stable, it must be included in the next coordinated Slimefun Legacy addon ZIP as the exact published raw `SF_UltimateGenerator3.0.X.jar`. Track [Legacy issue #714](https://github.com/wickidcow/Slimefun-Legacy/issues/714). Before admission, resolve or explicitly scope remaining support limitations, qualify the exact core/addon pair and publish an immutable stable addon release. Update the Legacy source matrix, official asset lock, canonical inventory, support routing, expected count and release notes together; verify the bundled entry's SHA-256 matches the official raw asset. No CI development JAR, rebuilt substitute, platform-specific duplicate or historical archive replacement. Folia subset admission requires separate qualification of the production descriptor. Keep Legacy's existing release blockers and all other addon pins intact.

- Require a second clean, cache-disabled baseline build against the same resolved dependencies; compare both distribution and internal native probe bytes before distributing a single raw JAR. Fresh-install qualification is distinct from historical upgrade qualification. Never remove the historical-install guard merely to make an old world load; migration requires genuine historical data evidence and a reviewed opt-in process.
