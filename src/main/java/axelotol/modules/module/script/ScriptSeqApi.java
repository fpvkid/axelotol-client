package axelotol.modules.module.script;

import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.Function;

import java.util.ArrayList;
import java.util.List;

public final class ScriptSeqApi {
    private final ScriptModule owner;

    public ScriptSeqApi(ScriptModule owner) {
        this.owner = owner;
    }

    public Seq create() {
        return new Seq();
    }

    public final class Seq {
        private final List<Function> steps = new ArrayList<>();
        private final List<Long> delays = new ArrayList<>();
        private final List<Integer> timers = new ArrayList<>();
        private long pending;
        private int loops = 1;

        public Seq delay(double ms) {
            pending += Math.max(0L, (long) ms);
            return this;
        }

        public Seq then(Function step) {
            if (step == null) return this;
            steps.add(step);
            delays.add(pending);
            pending = 0L;
            return this;
        }

        public Seq repeat(int times) {
            loops = Math.max(1, Math.min(1000, times));
            return this;
        }

        public long duration() {
            long total = pending;
            for (long d : delays) total += d;
            return total * loops;
        }

        public Seq run() {
            stop();
            long at = 0L;
            for (int loop = 0; loop < loops; loop++) {
                for (int i = 0; i < steps.size(); i++) {
                    at += delays.get(i);
                    timers.add(owner.after(at, steps.get(i)));
                }
                at += pending;
            }
            return this;
        }

        public void stop() {
            for (int id : timers) owner.clearTimer(id);
            timers.clear();
        }
    }
}
