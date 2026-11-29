package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import axelotol.util.sounds.SoundManager;

import java.util.List;
import java.util.Locale;

public final class ScriptSoundApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public void play(String id) {
        play(id, 1, 1);
    }

    public void play(String id, double volume, double pitch) {
        SoundEvent sound = resolve(id);
        if (sound != null) SoundManager.playSoundDirect(sound, (float) volume, (float) pitch);
    }

    public void playAt(String id, double volume, double pitch) {
        SoundEvent sound = resolve(id);
        if (sound != null) SoundManager.playSound(sound, (float) volume, (float) pitch);
    }

    public void playAt(String id, double x, double y, double z, double volume, double pitch) {
        if (axelotol.modules.impl.misc.Selfmedia.shouldMuteSounds()) return;
        SoundEvent sound = resolve(id);
        if (sound == null || MC.world == null) return;
        MC.world.playSoundClient(x, y, z, sound, SoundCategory.BLOCKS, (float) volume, (float) pitch, false);
    }

    public void click() {
        SoundManager.playSoundDirect(SoundManager.ON, 0.3f, 1.7f);
    }

    public void on() {
        SoundManager.playSoundDirect(SoundManager.MODULE_ENABLE, 0.5f, 1f);
    }

    public void off() {
        SoundManager.playSoundDirect(SoundManager.MODULE_DISABLE, 0.5f, 1f);
    }

    public void ping() {
        SoundManager.playSoundDirect(SoundManager.METALLIC, 0.5f, 1f);
    }

    public double volume() {
        return MC.options.getSoundVolume(SoundCategory.MASTER);
    }

    public List<String> names() {
        return List.of("on", "off", "enable", "disable", "metallic", "crime", "welcome", "kill");
    }

    private static SoundEvent resolve(String id) {
        if (id == null || id.isBlank()) return null;
        String raw = id.trim();
        SoundEvent client = named(raw.toLowerCase(Locale.ROOT));
        if (client != null) return client;
        Identifier identifier = Identifier.tryParse(raw.contains(":") ? raw : "minecraft:" + raw);
        return identifier == null ? null : SoundEvent.of(identifier);
    }

    private static SoundEvent named(String key) {
        return switch (key) {
            case "on" -> SoundManager.ON;
            case "off" -> SoundManager.OFF;
            case "enable" -> SoundManager.MODULE_ENABLE;
            case "disable" -> SoundManager.MODULE_DISABLE;
            case "metallic" -> SoundManager.METALLIC;
            case "crime" -> SoundManager.CRIME;
            case "welcome" -> SoundManager.WELCOME;
            case "kill" -> SoundManager.KOLOKOLNIA_KILL;
            default -> null;
        };
    }
}
