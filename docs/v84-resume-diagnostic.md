# December 13 UltimateGenerators resume checkpoint

The owner resumed independent UltimateGenerators work. The latest public Legacy release remains v4.1.83. Preserve v84 PR #747 and its approved release gates; this isolated addon diagnostic must never change, rebuild or publish the Legacy integration branch or delay the public v84 release.

## Inputs

- Existing 16-job validated addon source 19a9c362d07854d026c0f28c7895b5e3a5496976, run 47955672925, exact raw 87,065-byte JAR and paired probe/verification receipts. No addon production changes.
- v84 integration head d292651344294a522132d04d666e18ca5acb7d5d, actual two-parent checkout 95b72bc4247556b34328c7a028a43a87dd27c03c, build 49056501671, artifact 16652205887. All 33 workflows returned SUCCESS at review. Actual raw core digest, ZIP CRC and descriptor verified independently. Draft, not published.
- Reuse Paper 26.3 build 273 from the verified addon baseline. Add the exact Paper 26.4 build 64 ALPHA launcher from the integration candidate's manifest, independently pinned by byte size/digest. Do not add 26.4 to the old published-core receipt. This branch runs only these two diagnostic lanes and retains the same four-boot/native/SQLite audit gates. No standard addon rebuild or core CI trigger.

## Active fuel status

Legacy PR #746 head bb24ce3ca8a381a1febbd2ad4e651876069a75fd has successful main build 48196020079 and external database workflow 48196020167. The actual test XML in artifact 16232603732 confirms two tests (MySQL and PostgreSQL), zero failures/errors/skips. Together with the earlier ten focused codec/SQLite tests this validates detached primitives, not live restore. The #747 integration tree does not contain FuelOperationCheckpoint or FuelCheckpointBatch. Do not activate or transplant them into the qualified v84 draft. Future work must coordinate generation/operation IDs, quiesced snapshots, old queue fences and exactly-once activation/completion. No crash-safety or thermal Folia claim. Retain draft PR #1 and #746.

This isolated diagnostic does not grant historical migration qualification or authorize publication.
