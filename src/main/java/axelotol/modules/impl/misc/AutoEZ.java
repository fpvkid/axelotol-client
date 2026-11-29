package axelotol.modules.impl.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.Formatting;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.ChatReceivedEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "AutoEZ", category = ModuleCategory.MISC, description = "Автоматическая отправка ez в чат после убийства игрока")
public class AutoEZ extends ModuleStructure {
    BooleanSetting mentionTarget = new BooleanSetting("Ник игрока", "Указывать ник убитого игрока в сообщении").setValue(true);
    SelectSetting chatMode = new SelectSetting("Чат", "Тип чата для отправки сообщения").value("Глобальный", "Локальный");

    Map<String, Long> attacked = new HashMap<>();
    Map<String, String> names = new HashMap<>();
    Map<String, Long> recentKills = new HashMap<>();
    Set<String> dead = new HashSet<>();

    public AutoEZ() {
        super();
        settings(mentionTarget, chatMode);
    }

    @Override
    public void deactivate() {
        super.deactivate();
        attacked.clear();
        names.clear();
        recentKills.clear();
        dead.clear();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.getTarget() instanceof PlayerEntity player && player != mc.player) {
            String name = player.getName().getString();
            String key = name.toLowerCase();
            attacked.put(key, System.currentTimeMillis());
            names.put(key, name);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) continue;
            String name = player.getName().getString();
            String key = name.toLowerCase();
            if (player.isDead() || player.getHealth() <= 0.0f) {
                if (dead.add(key)) {
                    Long hitTime = attacked.get(key);
                    if (hitTime != null && now - hitTime < 5000L) {
                        send(names.getOrDefault(key, name));
                    }
                }
            } else {
                dead.remove(key);
            }
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.world == null || mc.player == null) return;
        if (event.getType() == PacketEvent.Type.RECEIVE && event.getPacket() instanceof EntityStatusS2CPacket packet) {
            if (packet.getStatus() == 3) {
                Entity entity = packet.getEntity(mc.world);
                if (entity instanceof PlayerEntity player && player != mc.player) {
                    String name = player.getName().getString();
                    String key = name.toLowerCase();
                    Long hitTime = attacked.get(key);
                    if (hitTime != null && System.currentTimeMillis() - hitTime < 5000L) {
                        send(names.getOrDefault(key, name));
                    }
                }
            }
        }
    }

    @EventHandler
    public void onChat(ChatReceivedEvent event) {
        if (mc.player == null || event.getMessage() == null) return;
        String raw = Formatting.strip(event.getMessage());
        if (raw == null || raw.isEmpty()) return;
        String myName = mc.player.getName().getString();
        if (myName.isEmpty()) return;

        long now = System.currentTimeMillis();
        String lower = raw.toLowerCase();
        for (Map.Entry<String, Long> entry : attacked.entrySet()) {
            if (now - entry.getValue() > 6000L) continue;
            String key = entry.getKey();
            if (key.equalsIgnoreCase(myName)) continue;
            if (!lower.contains(key)) continue;

            boolean isDeath = lower.contains("убит") || lower.contains("умер") || lower.contains("killed")
                    || lower.contains("slain") || lower.contains("died") || lower.contains("погиб");
            if (!isDeath) continue;

            int myIdx = lower.indexOf(myName.toLowerCase());
            int targetIdx = lower.indexOf(key);
            if (myIdx != -1 && targetIdx != -1 && myIdx < targetIdx
                    && (lower.contains("killed by") || lower.contains("slain by") || lower.contains("был убит"))) {
                continue;
            }
            send(names.getOrDefault(key, key));
            break;
        }
    }

    private void send(String targetName) {
        if (mc.player == null || mc.player.networkHandler == null) return;
        long now = System.currentTimeMillis();
        String key = targetName.toLowerCase();
        if (now - recentKills.getOrDefault(key, 0L) < 5000L) return;
        recentKills.put(key, now);

        boolean global = chatMode.isSelected("Глобальный");
        String prefix = global ? "!" : "";
        String msg = mentionTarget.isValue() && !targetName.isBlank()
                ? prefix + targetName.trim() + " -ez"
                : prefix + "ez";
        mc.player.networkHandler.sendChatMessage(msg);
    }
}
