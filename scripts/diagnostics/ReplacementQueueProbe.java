import com.xzavier0722.mc.plugin.slimefun4.storage.common.DataScope;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.FieldKey;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.RecordKey;
import com.xzavier0722.mc.plugin.slimefun4.storage.task.QueuedWriteTask;
import java.util.ArrayList;
import java.util.List;

/** Deterministic ordering witness using the actual Legacy JAR's queue and keys.
 * In-memory parent/child ledger, not a JDBC or complete-controller simulation.
 */
public final class ReplacementQueueProbe {
    private static final String LOCATION = "smoke-world;4107:210:4100";

    private static RecordKey createKey() {
        // BlockDataController.saveNewBlock: BLOCK_RECORD without conditions.
        return new RecordKey(DataScope.BLOCK_RECORD);
    }

    private static RecordKey deleteKey() {
        // BlockDataController.deleteBlockRecordAfterPreflight.
        RecordKey key = new RecordKey(DataScope.BLOCK_RECORD);
        key.addCondition(FieldKey.LOCATION, LOCATION);
        return key;
    }

    private static RecordKey childKey() {
        RecordKey key = new RecordKey(DataScope.BLOCK_DATA);
        key.addCondition(FieldKey.LOCATION, LOCATION);
        key.addCondition(FieldKey.DATA_KEY, "sfug-replacement-probe");
        key.addField(FieldKey.DATA_VALUE);
        return key;
    }

    private static final class Ledger {
        String parent;
        String child;
        final List<String> trace = new ArrayList<>();

        void create(String generation) {
            trace.add("create:" + generation);
            parent = generation;
        }

        void delete() {
            trace.add("delete");
            parent = null;
            child = null; // model the native ON DELETE CASCADE
        }

        void write(String generation) {
            trace.add("child:" + generation);
            if (parent == null) throw new IllegalStateException("child without parent");
            child = generation;
        }
    }

    private static void enqueue(QueuedWriteTask queue, RecordKey key, Runnable task) {
        if (!queue.queue(key, task)) throw new IllegalStateException("Unexpected enqueue refusal");
    }

    private static boolean finish(String name, QueuedWriteTask queue, Ledger ledger,
                                  String parent, String child) {
        queue.run();
        boolean completed = !queue.getCompletionFuture().isCompletedExceptionally();
        boolean pass = completed && java.util.Objects.equals(parent, ledger.parent)
                && java.util.Objects.equals(child, ledger.child);
        System.out.printf("%s %s trace=%s parent=%s child=%s completion=%s%n",
                name, pass ? "PASS" : "FAIL", ledger.trace, ledger.parent, ledger.child, completed);
        return pass;
    }

    public static void main(String[] args) {
        // All submissions precede draining: no timing, sleep or async race needed.
        Ledger control = new Ledger();
        control.parent = "old";
        control.child = "old";
        QueuedWriteTask q = new QueuedWriteTask();
        enqueue(q, deleteKey(), control::delete);
        enqueue(q, createKey(), () -> control.create("new"));
        enqueue(q, childKey(), () -> control.write("new"));
        boolean controlPass = finish("delete-create-child-control", q, control, "new", "new");
        if (!controlPass) throw new IllegalStateException("Baseline control failed; witness invalid");

        Ledger parent = new Ledger();
        q = new QueuedWriteTask();
        enqueue(q, createKey(), () -> parent.create("old"));
        enqueue(q, deleteKey(), parent::delete);
        enqueue(q, createKey(), () -> parent.create("new"));
        enqueue(q, childKey(), () -> parent.write("new"));
        boolean parentPass = finish("queued-create-delete-recreate-child", q, parent, "new", "new");

        Ledger child = new Ledger();
        child.parent = "old";
        q = new QueuedWriteTask();
        enqueue(q, childKey(), () -> child.write("old"));
        enqueue(q, deleteKey(), child::delete);
        enqueue(q, createKey(), () -> child.create("new"));
        enqueue(q, childKey(), () -> child.write("new"));
        boolean childPass = finish("queued-child-delete-recreate-child", q, child, "new", "new");
        if (!parentPass || !childPass) {
            System.out.println("REPLACEMENT_QUEUE_ORDERING FAIL");
            System.exit(1);
        }
        System.out.println("REPLACEMENT_QUEUE_ORDERING PASS");
    }
}
