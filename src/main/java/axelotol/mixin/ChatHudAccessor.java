package axelotol.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.util.collection.ArrayListDeque;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(ChatHud.class)
public interface ChatHudAccessor {
    @Accessor("messages")
    List<ChatHudLine> getMessages();

    @Accessor("visibleMessages")
    List<ChatHudLine.Visible> getVisibleMessages();

    @Accessor("messageHistory")
    ArrayListDeque<String> getMessageHistory();

    @Accessor("scrolledLines")
    int getScrolledLines();

    @Accessor("scrolledLines")
    void setScrolledLines(int lines);

    @Accessor("hasUnreadNewMessages")
    boolean getHasUnreadNewMessages();

    @Accessor("hasUnreadNewMessages")
    void setHasUnreadNewMessages(boolean unread);

    @Invoker("refresh")
    void invokeRefresh();
}
