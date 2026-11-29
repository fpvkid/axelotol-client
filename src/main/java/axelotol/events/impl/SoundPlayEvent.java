package axelotol.events.impl;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.minecraft.client.sound.SoundInstance;
import axelotol.events.api.events.Event;

@Getter
@RequiredArgsConstructor
public class SoundPlayEvent implements Event {
    private final SoundInstance sound;
}
