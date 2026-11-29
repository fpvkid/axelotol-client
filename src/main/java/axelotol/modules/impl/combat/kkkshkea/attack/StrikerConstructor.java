package axelotol.modules.impl.combat.kkkshkea.attack;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import axelotol.util.IMinecraft;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.UsingItemEvent;
import axelotol.modules.impl.combat.TriggerBot;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.module.setting.implement.SelectSetting;

import java.util.List;

@Getter
public class StrikerConstructor implements IMinecraft {
    StrikeManager attackHandler = new StrikeManager();

    public void tick() {
        attackHandler.tick();
    }

    public void onPacket(PacketEvent e) {
        attackHandler.onPacket(e);
    }

    public void performAttack(AttackPerpetratorConfigurable configurable) {
        attackHandler.handleAttack(configurable);
    }

    public void performTriggerAttack(AttackPerpetratorConfigurable configurable, TriggerBot triggerBot) {
        attackHandler.handleTriggerAttack(configurable, triggerBot);
    }

    public void onUsingItem(UsingItemEvent e) {
        attackHandler.onUsingItem(e);
    }
    @Getter
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    public static class AttackPerpetratorConfigurable {
        LivingEntity target;
        Angle angle;
        float maximumRange;
        boolean ignoreWalls;
        Box box;
        SelectSetting aimMode;

        public AttackPerpetratorConfigurable(LivingEntity target, Angle angle, float maximumRange, boolean ignoreWalls, Box box, SelectSetting aimMode) {
            this.target = target;
            this.angle = angle;
            this.maximumRange = maximumRange;
            this.ignoreWalls = ignoreWalls;
            this.box = box;
            this.aimMode = aimMode;
        }

        public AttackPerpetratorConfigurable(LivingEntity target, Angle angle, float maximumRange, List<String> options, SelectSetting aimMode, Box box) {
            this(target, angle, maximumRange, options.contains("Бить сквозь стены"), box, aimMode);
        }

        public AttackPerpetratorConfigurable withTarget(LivingEntity newTarget) {
            return new AttackPerpetratorConfigurable(newTarget, this.angle, this.maximumRange, this.ignoreWalls, newTarget.getBoundingBox(), this.aimMode);
        }
    }
}
