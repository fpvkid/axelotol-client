package axelotol.events.impl;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.screen.slot.Slot;
import axelotol.events.api.events.callables.EventCancellable;

@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScreenMouseScrollEvent extends EventCancellable {
    final double mouseX;
    final double mouseY;
    final double horizontal;
    final double vertical;
    final Slot slot;
}
