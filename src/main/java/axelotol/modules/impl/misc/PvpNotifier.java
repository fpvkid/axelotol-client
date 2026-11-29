package axelotol.modules.impl.misc;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.Instance;
import axelotol.cmd.Chat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@FunctionRegister(name = "PvpNotifier", category = ModuleCategory.MISC, description = "Оповещения в чате и на экране о действиях в PvP")
public class PvpNotifier extends ModuleStructure {

    public static PvpNotifier getInstance() {
        return Instance.get(PvpNotifier.class);
    }

    private final BooleanSetting totemNotifier = new BooleanSetting("Снятие тотемов",
            "Оповещать в чате, когда игроки тратят тотем")
            .setValue(true);

    private final BooleanSetting ownPops = new BooleanSetting("Свои тотемы",
            "Оповещать, когда вы используете тотем")
            .setValue(true);

    private final BooleanSetting deathNotifier = new BooleanSetting("Смерти игроков",
            "Оповещать в чате при смерти игроков")
            .setValue(true);

    private final BooleanSetting damageNotifier = new BooleanSetting("Показывать урон",
            "Оповещать в чате о нанесенном уроне")
            .setValue(true);

    private final BooleanSetting hudNotifications = new BooleanSetting("HUD Уведомления",
            "Показывать уведомления на экране (HUD)")
            .setValue(true);

    private final BooleanSetting showCoords = new BooleanSetting("Координаты смерти",
            "Показывать координаты смерти игроков")
            .setValue(true);

    private final BooleanSetting showDistance = new BooleanSetting("Дистанция до смерти",
            "Показывать дистанцию до места смерти")
            .setValue(true);

    private final Map<String, Integer> popMap = new HashMap<>();
    private final Map<String, Float> healthMap = new HashMap<>();
    private final Set<String> deadPlayers = new HashSet<>();

    private Entity lastAttackedEntity;
    private long lastAttackTime;

    public PvpNotifier() {
        super();
        settings(totemNotifier, ownPops, deathNotifier, damageNotifier, hudNotifications, showCoords, showDistance);
    }

    @Override
    public void deactivate() {
        super.deactivate();
        popMap.clear();
        healthMap.clear();
        deadPlayers.clear();
        lastAttackedEntity = null;
        lastAttackTime = 0;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player == null || mc.world == null) return;
        lastAttackedEntity = event.getTarget();
        lastAttackTime = System.currentTimeMillis();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) {
            deadPlayers.clear();
            healthMap.clear();
            return;
        }

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) continue;

            String name = player.getName().getString();
            float totalHealth = player.getHealth() + player.getAbsorptionAmount();

            if (damageNotifier.isValue() && healthMap.containsKey(name)) {
                float lastHealth = healthMap.get(name);
                if (totalHealth < lastHealth) {
                    float diff = lastHealth - totalHealth;
                    if (diff > 0.05f && player == lastAttackedEntity && (System.currentTimeMillis() - lastAttackTime < 1500)) {
                        Chat.info("Нанесли #" + Chat.hex(Chat.CL_ERR) + String.format("%.1f", diff) + " HP #игроку #" + Chat.hex(Chat.CL_VALUE) + name);
                    }
                }
            }
            healthMap.put(name, totalHealth);

            if (player.isDead() || player.getHealth() <= 0) {
                if (!deadPlayers.contains(name)) {
                    deadPlayers.add(name);
                    handlePlayerDeath(player);
                }
            } else {
                deadPlayers.remove(name);
            }
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.world == null || mc.player == null) return;
        if (event.getType() == PacketEvent.Type.RECEIVE && event.getPacket() instanceof EntityStatusS2CPacket packet) {
            if (packet.getStatus() == 35) {
                Entity entity = packet.getEntity(mc.world);
                if (entity instanceof PlayerEntity player) {
                    handleTotemPop(player);
                }
            }
        }
    }
    private void handleTotemPop(PlayerEntity player) {
        String name = player.getName().getString();
        int pops = popMap.getOrDefault(name, 0) + 1;
        popMap.put(name, pops);

        if (player == mc.player) {
            int left = getTotemCount();
            if (ownPops.isValue()) {
                Chat.info("Вы использовали тотем! (Осталось в инвентаре: #" + Chat.hex(Chat.CL_VALUE) + left + "#)");
            }
            if (hudNotifications.isValue()) {
                NotificationCenter.get().ownTotemPopped(left);
            }
        } else {
            boolean wasUs = player == lastAttackedEntity && (System.currentTimeMillis() - lastAttackTime < 1500);
            if (totemNotifier.isValue()) {
                if (wasUs) {
                    Chat.info("Вы сняли тотем игроку #" + Chat.hex(Chat.CL_VALUE) + name + "#! (Всего: #" + Chat.hex(Chat.CL_ERR) + pops + "#)");
                } else {
                    Chat.info("Игрок #" + Chat.hex(Chat.CL_VALUE) + name + "# использовал тотем! (Всего: #" + Chat.hex(Chat.CL_ERR) + pops + "#)");
                }
            }
            if (hudNotifications.isValue()) {
                NotificationCenter.get().totemPopped(name, pops);
            }
        }
    }
    private void handlePlayerDeath(PlayerEntity player) {
        String name = player.getName().getString();
        popMap.remove(name);

        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        double distance = mc.player != null ? mc.player.distanceTo(player) : 0;

        boolean wasUs = player == lastAttackedEntity && (System.currentTimeMillis() - lastAttackTime < 3000);

        if (deathNotifier.isValue()) {
            StringBuilder sb = new StringBuilder();
            if (wasUs) {
                sb.append("Вы убили игрока #").append(Chat.hex(Chat.CL_VALUE)).append(name).append("#!");
            } else {
                sb.append("Игрок #").append(Chat.hex(Chat.CL_VALUE)).append(name).append("# умер!");
            }

            if (showCoords.isValue()) {
                sb.append(" Координаты: #").append(Chat.hex(Chat.CL_ACCENT))
                  .append(String.format("X: %.0f, Y: %.0f, Z: %.0f", x, y, z)).append("#");
            }

            if (showDistance.isValue() && mc.player != null) {
                sb.append(" (#").append(Chat.hex(Chat.CL_WARN)).append(String.format("%.1f", distance)).append("#м)");
            }

            Chat.info(sb.toString());
        }

        if (hudNotifications.isValue()) {
            if (wasUs) {
                NotificationCenter.get().playerKilled(name);
            } else {
                NotificationCenter.get().info(name + " умер");
            }
        }
    }

    private int getTotemCount() {
        if (mc.player == null) return 0;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            if (mc.player.getInventory().getStack(i).getItem() == Items.TOTEM_OF_UNDYING) {
                count++;
            }
        }
        if (mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING) {
            count++;
        }
        return count;
    }
}
