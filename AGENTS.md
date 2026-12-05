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
