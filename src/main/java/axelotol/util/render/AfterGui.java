package axelotol.util.render;

import java.util.ArrayList;
import java.util.List;

public final class AfterGui {
    private static final List<Runnable> QUEUE = new ArrayList<>();

    private AfterGui() {}

    public static void add(Runnable draw) {
        if (QUEUE.size() >= 32) QUEUE.clear();
        QUEUE.add(draw);
    }

    public static void flush() {
        if (QUEUE.isEmpty()) return;
        List<Runnable> drain = new ArrayList<>(QUEUE);
        QUEUE.clear();
        for (Runnable draw : drain) draw.run();
    }
}
