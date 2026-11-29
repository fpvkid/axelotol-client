package axelotol.modules.impl.misc;

import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityAttributesS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.Instance;
import axelotol.util.crash.AntiCrashGuard;

@FunctionRegister(
        name = "AntiCrash",
        category = ModuleCategory.MISC,
        description = "Защищает клиент от краш-пакетов, спама сущностей и партиклов"
)
public class AntiCrash extends ModuleStructure {

    public final MultiSelectSetting protections = new MultiSelectSetting("Защита", "Что фильтровать")
            .value("Партиклы", "Сущности", "Пакеты", "Телепорт", "Взрывы")
            .selected("Партиклы", "Сущности", "Пакеты", "Телепорт", "Взрывы");

    public final SliderSettings maxParticlesPerTick = new SliderSettings("Парт./тик", "Лимит спавна партиклов за тик")
            .range(10, 1500).visible(() -> protections.isSelected("Партиклы"));

    public final SliderSettings maxPacketParticles = new SliderSettings("Парт./пакет", "Макс. кол-во в одном пакете")
            .range(1, 500).visible(() -> protections.isSelected("Партиклы"));

    public final BooleanSetting debug = new BooleanSetting("Уведомления", "Показывать предупреждения в HUD")
            .setValue(false);

    private long lastNotifyMs;

    public AntiCrash() {
        super();
        maxParticlesPerTick.setValue(64f);
        maxPacketParticles.setValue(24f);
        settings(protections, maxParticlesPerTick, maxPacketParticles, debug);
    }

    public static AntiCrash getInstance() {
        return Instance.get(AntiCrash.class);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isState() || mc.world == null) return;

        if (AntiCrashGuard.consumeQueuedParticleClear() && mc.particleManager != null) {
            mc.particleManager.clearParticles();
        }

        AntiCrashGuard.beginTick(this);
        AntiCrashGuard.finishTick();

        if (debug.isValue()) {
            int blockedP = AntiCrashGuard.blockedParticlesThisTick();
            if (blockedP >= 40) {
                notifyBlocked("атака отфильтрована");
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        AntiCrashGuard.beginTick(this);
    }

    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!isState() || !protections.isSelected("Сущности")) return;
        Entity entity = event.getEntity();
        if (AntiCrashGuard.isInvalidEntity(entity)) {
            event.cancel();
            entity.discard();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!isState() || event.getType() != PacketEvent.Type.RECEIVE || mc.player == null) return;

        if (protections.isSelected("Партиклы") && event.getPacket() instanceof ParticleS2CPacket packet) {
            if (isBadParticlePacket(packet) || AntiCrashGuard.shouldBlockParticlePacket(Math.max(1, packet.getCount()))) {
                event.cancel();
            }
            return;
        }

        if (event.getPacket() instanceof EntitySpawnS2CPacket packet) {
            if (isBadEntitySpawnPacket(packet)) {
                event.cancel();
            }
            return;
        }

        if (protections.isSelected("Пакеты") && event.getPacket() instanceof EntityAttributesS2CPacket packet) {
            if (packet.getEntries().size() > 256) {
                event.cancel();
            }
            return;
        }

        if (protections.isSelected("Взрывы") && event.getPacket() instanceof ExplosionS2CPacket packet) {
            if (isBadExplosion(packet)) {
                event.cancel();
            }
            return;
        }

        if (protections.isSelected("Телепорт") && event.getPacket() instanceof PlayerPositionLookS2CPacket packet) {
            if (isBadTeleport(packet)) {
                event.cancel();
            }
        }
    }

    private boolean isBadParticlePacket(ParticleS2CPacket packet) {
        if (packet.getCount() < 0) return true;
        if (AntiCrashGuard.isInvalidDouble(packet.getX())
                || AntiCrashGuard.isInvalidDouble(packet.getY())
                || AntiCrashGuard.isInvalidDouble(packet.getZ())) {
            return true;
        }
        return AntiCrashGuard.isInvalidFloat(packet.getOffsetX())
                || AntiCrashGuard.isInvalidFloat(packet.getOffsetY())
                || AntiCrashGuard.isInvalidFloat(packet.getOffsetZ())
                || AntiCrashGuard.isInvalidFloat(packet.getSpeed());
    }

    private boolean isBadEntitySpawnPacket(EntitySpawnS2CPacket packet) {
        if (packet.getEntityType() == null) return true;
        if (AntiCrashGuard.isInvalidDouble(packet.getX())
                || AntiCrashGuard.isInvalidDouble(packet.getY())
                || AntiCrashGuard.isInvalidDouble(packet.getZ())) {
            return true;
        }
        Vec3d velocity = packet.getVelocity();
        return AntiCrashGuard.isInvalidVec(velocity)
                || AntiCrashGuard.isInvalidFloat(packet.getPitch())
                || AntiCrashGuard.isInvalidFloat(packet.getYaw())
                || AntiCrashGuard.isInvalidFloat(packet.getHeadYaw());
    }

    private boolean isBadExplosion(ExplosionS2CPacket packet) {
        Vec3d center = packet.center();
        if (AntiCrashGuard.isInvalidVec(center)) return true;
        if (AntiCrashGuard.isInvalidFloat(packet.radius()) || packet.radius() > 500f) return true;
        if (packet.blockCount() < 0 || packet.blockCount() > 100_000) return true;
        return packet.playerKnockback().map(AntiCrashGuard::isInvalidVec).orElse(false);
    }

    private boolean isBadTeleport(PlayerPositionLookS2CPacket packet) {
        Vec3d pos = packet.change().position();
        if (AntiCrashGuard.isInvalidVec(pos)) return true;
        Vec3d delta = packet.change().deltaMovement();
        if (AntiCrashGuard.isInvalidVec(delta)) return true;
        return AntiCrashGuard.isInvalidFloat(packet.change().pitch())
                || AntiCrashGuard.isInvalidFloat(packet.change().yaw());
    }

    public void notifyBlocked(String reason) {
        if (!debug.isValue()) return;
        long now = System.currentTimeMillis();
        if (now - lastNotifyMs < 2500L) return;
        lastNotifyMs = now;
        NotificationCenter.get().warn("AntiCrash: " + reason, 2500L);
    }
}
