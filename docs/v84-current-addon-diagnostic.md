# Exact UltimateGenerators 3.0.0 / unpublished v84 diagnostic (Dec 13–14, 2026)

This two-lane diagnostic **does not build, publish or deploy** either plugin. It consumes independently verified JARs from already completed source-pinned CI:

- UltimateGenerators `7c06032b21a018cc60c1e48e90f109d7437e7cf6`, [16-job PASS run 49204935611](https://github.com/wickidcow/SF_UltimateGen/actions/runs/49204935611), raw JAR artifact 16714421097: 88,169 bytes, SHA-256 `7a427113a64a535306af911f884aab6013027bc69fd25fc14d357d234cf9b2f7`. Paired probe artifact 16714346944, verified baseline receipt artifact 16714760888.
- Slimefun Legacy **unpublished** v84 PR #747 head `3cb1302d8965ab8142cd633b852faf8c93bfdbee`, exact synthetic merge checkout `f4898309dc09da438c4d385c77259a923257399e`, [33-workflow qualified core run 49184497179](https://github.com/wickidcow/Slimefun-Legacy/actions/runs/49184497179), raw JAR artifact 16705329253: 9,210,312 bytes, SHA-256 `abe1f478594a3d65d165fe87a77147a6116c07b0084b093f6c01129a9d1a6403`.
- Paper 26.3 build 273 and experimental Paper **26.4 ALPHA build 64**, SHA-256 `0836f9303b8a4e5b251c6029965f81447105d6123247a9e53ed9c212a47a6bea`. The previously reviewed v84 manifest in commit `d2926513` is byte-identical (blob `fde8bd953909a7b0e37dcdd225912575c0041201`) at the new v84 head. The original pinned manifest URL is deliberately preserved in the runtime launcher validator.

The two jobs independently verify exact CI identities, complete published-core baseline receipts, byte counts/SHA-256 and JAR descriptors, then conduct **four disposable localhost server boots per lane** with native gameplay, SQLite audits, inventory/charge conservation and startup-log gates. Neither job modifies #747, core fuel branch, addon PR #1, releases or the official addon ZIP.

**Unqualified:** stable Paper/Purpur 26.4 support, native active burned-fuel restart, true network settlement, crash atomicity, old-world migration, Folia thermal operation, and stable UltimateGenerators 3.0.0. Core fuel work in #746 remains isolated. #714 requires a new published, verified raw JAR before inclusion in a future official Legacy addon ZIP.
