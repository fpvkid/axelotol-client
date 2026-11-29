package axelotol.util.network;

import java.util.ArrayDeque;
import java.util.Queue;

public final class Outbox {
    private static final Queue<Runnable> queue = new ArrayDeque<>();
    private static int tick;

    private Outbox() {}

    public static void post(Runnable action) {
        queue.add(action);
    }

    public static boolean busy() {
        return !queue.isEmpty();
    }

    public static void flush() {
        tick++;
        while (!queue.isEmpty()) {
            queue.poll().run();
        }
    }

    public static int tick() {
        return tick;
    }

    public static void clear() {
        queue.clear();
    }
}
