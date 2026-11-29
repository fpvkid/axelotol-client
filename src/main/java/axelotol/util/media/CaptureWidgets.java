package axelotol.util.media;

import net.minecraft.client.gui.widget.ClickableWidget;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class CaptureWidgets {
    private static final Set<ClickableWidget> PRIVATE = Collections.newSetFromMap(new WeakHashMap<>());

    private CaptureWidgets() {}

    public static <T extends ClickableWidget> T mark(T widget) {
        PRIVATE.add(widget);
        return widget;
    }

    public static boolean hidden(ClickableWidget widget) {
        return CaptureContext.isCleanPass() && PRIVATE.contains(widget);
    }
}
