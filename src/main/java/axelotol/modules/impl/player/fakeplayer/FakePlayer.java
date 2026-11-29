package axelotol.modules.impl.player.fakeplayer;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.mixin.PlayerInteractEntityC2SPacketAccessor;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.Instance;

import java.util.UUID;

@FunctionRegister(name = "FakePlayer", category = ModuleCategory.PLAYER, description = "Спавнит настраиваемого фейкового игрока для тестов", extendedAccess = true)
public class FakePlayer extends ModuleStructure {
    public final SelectSetting mode = new SelectSetting("Поведение", "Режим движения бота")
            .value("Стоять", "Следовать", "Бродить", "Атаковать", "Зеркало");
    public final BooleanSetting lookAtMe = new BooleanSetting("Смотреть на меня", "Поворачивать голову на игрока").setValue(true);
    public final BooleanSetting jump = new BooleanSetting("Прыжки", "Прыгать при движении").setValue(false);
    public final BooleanSetting sneak = new BooleanSetting("Приседать", "Всегда на корточках").setValue(false);
    public final BooleanSetting swingHand = new BooleanSetting("Взмахи рукой", "Периодически махать рукой").setValue(false);
    public final SliderSettings speed = new SliderSettings("Скорость", "Скорость перемещения бота").range(0.1f, 1.0f).setValue(0.35f);
    public final SliderSettings distance = new SliderSettings("Дистанция", "Дистанция остановки при следовании").range(1.0f, 10.0f).setValue(3.0f);
    public final SliderSettings health = new SliderSettings("Здоровье", "Количество сердец / HP").range(1, 100).setValue(20);
    public final SelectSetting armor = new SelectSetting("Броня", "Сет брони на боте")
            .value("Незеритовая", "Алмазная", "Железная", "Нет");
    public final SelectSetting mainHand = new SelectSetting("В руке", "Предмет в главной руке")
            .value("Меч", "Кристалл", "Тотем", "Булава", "Лук", "Нет");
    public final SelectSetting offHand = new SelectSetting("Левая рука", "Предмет во второй руке")
            .value("Тотем", "Щит", "Золотое яблоко", "Нет");
    public final SelectSetting skin = new SelectSetting("Скин", "Внешний вид бота")
            .value("Свой", "Стив", "Алекс");
    public final TextSetting nameSetting = new TextSetting("Имя", "Никнейм фейкового игрока").setText("FakePlayer");
    public final ButtonSetting tpToMe = new ButtonSetting("Телепорт ко мне", "Переместить бота к позиции игрока");
    public final ButtonSetting respawn = new ButtonSetting("Воскресить", "Восстановить HP и обновить бота");

    private FakePlayerEntity fakePlayer;

    public FakePlayer() {
        super();
        tpToMe.setRunnable(() -> {
            if (fakePlayer != null && mc.player != null) {
                Vec3d forward = mc.player.getRotationVec(1.0f).multiply(2.0, 0, 2.0);
                fakePlayer.refreshPositionAndAngles(mc.player.getX() + forward.x, mc.player.getY(), mc.player.getZ() + forward.z,
                        mc.player.getYaw() + 180f, 0f);
                fakePlayer.setVelocity(0, 0, 0);
            }
        });
        respawn.setRunnable(this::spawn);
        health.onChange(() -> {
            if (fakePlayer != null) fakePlayer.setHealth(health.getValue());
        });
        settings(mode, lookAtMe, jump, sneak, swingHand, speed, distance, health, armor, mainHand, offHand, skin, nameSetting, tpToMe, respawn);
    }

    public static FakePlayer getInstance() {
        return Instance.get(FakePlayer.class);
    }

    public FakePlayerEntity getFakePlayer() {
        return fakePlayer;
    }

    public void spawn() {
        if (mc.world == null || mc.player == null) return;
        remove();
        String name = nameSetting.getText();
        if (name == null || name.isBlank()) name = "FakePlayer";
        fakePlayer = new FakePlayerEntity(mc.world, new GameProfile(UUID.randomUUID(), name), this);
        fakePlayer.setId(-7777);
        Vec3d forward = mc.player.getRotationVec(1.0f).multiply(2.0, 0, 2.0);
        fakePlayer.refreshPositionAndAngles(mc.player.getX() + forward.x, mc.player.getY(), mc.player.getZ() + forward.z,
                mc.player.getYaw() + 180f, 0f);
        fakePlayer.setHeadYaw(mc.player.getYaw() + 180f);
        fakePlayer.setBodyYaw(mc.player.getYaw() + 180f);
        fakePlayer.setHealth(health.getValue());
        fakePlayer.syncEquipment();
        mc.world.addEntity(fakePlayer);
    }

    public void remove() {
        if (fakePlayer != null) {
            fakePlayer.discard();
            if (mc.world != null) {
                mc.world.removeEntity(fakePlayer.getId(), Entity.RemovalReason.DISCARDED);
            }
            fakePlayer = null;
        }
    }

    @Override
    public void activate() {
        super.activate();
        spawn();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        remove();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getType() == PacketEvent.Type.SEND && event.getPacket() instanceof PlayerInteractEntityC2SPacket packet) {
            if (fakePlayer != null && ((PlayerInteractEntityC2SPacketAccessor) packet).getEntityId() == fakePlayer.getId()) {
                event.cancel();
            }
        }
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        remove();
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        remove();
    }
}
