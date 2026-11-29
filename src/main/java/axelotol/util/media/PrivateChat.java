package axelotol.util.media;

import net.minecraft.client.gui.hud.ChatHudLine;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class PrivateChat {
    private static final Set<ChatHudLine> LINES = Collections.newSetFromMap(new WeakHashMap<>());
    private static final StackWalker WALKER = StackWalker.getInstance();

    private PrivateChat() {}

    public static void added(ChatHudLine line) {
        boolean clientOrigin = WALKER.walk(stack -> stack.anyMatch(frame -> {
            String name = frame.getClassName();
            return name.startsWith("axelotol.cmd.") || name.startsWith("axelotol.modules.")
                    || name.startsWith("axelotol.screens.") || name.startsWith("nprotected.")
                    || (name.startsWith("axelotol.util.") && !name.startsWith("axelotol.util.media.PrivateChat"));
        }));
        if (clientOrigin) LINES.add(line);
    }

    public static boolean contains(ChatHudLine line) {
        return LINES.contains(line);
    }
}
