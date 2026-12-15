# Same-coordinate replacement: deterministic writer-order witness

Issue: [Slimefun Legacy #725](https://github.com/wickidcow/Slimefun-Legacy/issues/725). This document describes evidence and a core handoff, not a modification to Legacy or a release approval.

## Actual database evidence

Both Folia runs of addon head `d4bc633993e58266dd2260b347aa83678773c2c6` failed while the native first-phase gameplay checks passed in memory.

| Core | Failed database artifact | block-storage.db SHA-256 | Persisted replacement parents |
| --- | --- | --- | --- |
| Published v4.1.83 | [16019175398](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47723755576/artifacts/16019175398) | `fd0fa916fd4839ce092302c880bed98f08bfee63f925bfcc27b38c4959067b80` | East enlarged lava absent; other three present |
| Master `426d9a6bcd9f2085c0483ff8880ec8819e602b4a` | [16019145252](https://github.com/wickidcow/SF_UltimateGen/actions/runs/47723755565/artifacts/16019145252) | `e261e0fe0593b1d47b228da90e488d79565388498e5e182e70bfac0e6a716503` | Both enlarged lava parents absent; both refinery parents present |

Read-only queries on private copies found 393 and 392 parent records respectively. At missing locations `smoke-world;4107:210:4100` (east) and `smoke-world;-4085:210:-4092` (west, candidate only), there are no corresponding metadata or inventory rows. Both databases return integrity_check=ok and zero foreign_key_check violations, because the child inserts failed rather than creating orphan rows. Neither retained directory has a genuine clean-shutdown marker.

## Concrete queue-ordering mechanism

In the reviewed master source, BlockDataController.saveNewBlock uses a BLOCK_RECORD RecordKey without conditions. deleteBlockRecordAfterPreflight uses a BLOCK_RECORD RecordKey with the location condition. Both force the same location scope in ADataController.scheduleWriteTaskWithCompletion. QueuedWriteTask.queue uses a FIFO of keys and a map of replacement runnables: an equal key replaces its runnable without moving the earlier FIFO position. A queued original create and replacement create have equal keys, while the intervening deletion has a different key. A child record can likewise coalesce across a lifecycle boundary.

The standalone diagnostic in scripts/diagnostics/ReplacementQueueProbe.java directly imports the actual JAR's RecordKey, DataScope, FieldKey and QueuedWriteTask. All submissions precede queue draining. The parent/child ledger models cascade deletion and refuses a child write without a parent. It is a deterministic ordering witness, not a full controller/SQL integration test, and does not prove the exact thread interleaving of any retained native failure.

Run with a reviewed core JAR and Java 21 or newer (outside the Minecraft server):

```sh
mkdir -p /tmp/sfug-queue-probe
javac --release 21 -cp "$CORE_JAR" -d /tmp/sfug-queue-probe scripts/diagnostics/ReplacementQueueProbe.java
java -cp "/tmp/sfug-queue-probe:$CORE_JAR" ReplacementQueueProbe
```

Actually executed against exact master artifact [15906233899](https://github.com/wickidcow/Slimefun-Legacy/actions/runs/47459964983/artifacts/15906233899), 8,949,028 bytes, SHA-256 `cb29686b9bfc0641d5e845abcd4e2485303c043942c02c2ae0b9bdd68fc7f4ee`, with OpenJDK 21.0.12.1:

```text
delete-create-child-control PASS trace=[delete, create:new, child:new] parent=new child=new completion=true
queued-create-delete-recreate-child FAIL trace=[create:new, delete, child:new] parent=null child=null completion=false
queued-child-delete-recreate-child FAIL trace=[child:new, delete, create:new] parent=new child=null completion=true
REPLACEMENT_QUEUE_ORDERING FAIL
```

Exit code 1. The first failure reproduces the missing-parent ordering; the second shows silent child loss even with successful queue completion.

## Required core correction

Preserve parent creation/deletion as generation boundaries. Never coalesce a new-generation parent or child write into a FIFO position before the preceding deletion. Address stale inventory save chains, delayed metadata and location-cache replacement as part of the controller fix. Retain ordinary safe same-generation write compaction and acknowledgement semantics. Use deterministic controller tests with the actual SQL adapter and controlled queue interleavings, then run the existing immediate native replacement test on the exact corrected core. No sleeps or retry waivers. This standalone witness uses the historical caller key shape; if the core fixes its caller protocol rather than the generic queue, revise the core regression to exercise that protocol, not blindly require this old-key diagnostic to pass. No modification to Legacy's source or its published release by this addon revision.
