package axelotol.events.impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import axelotol.events.api.events.Event;

@Getter
@AllArgsConstructor
public class RotationUpdateEvent implements Event {
    byte type;
}
