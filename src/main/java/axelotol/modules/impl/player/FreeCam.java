package axelotol.modules.impl.player;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.option.Perspective;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.*;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.math.MathUtils;
import axelotol.util.move.MoveUtil;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "FreeCam", category = ModuleCategory.PLAYER, description = "Отделяет камеру от игрока")
public class FreeCam extends ModuleStructure {
    public static FreeCam getInstance() {
        return Instance.get(FreeCam.class);
    }

    private final SliderSettings speedSetting = new SliderSettings("Скорость", "Выберите скорость камеры отладки").setValue(2.0F).range(0.5F, 5.0F);
    private final BooleanSetting freezeSetting = new BooleanSetting("Заморозка", "Вы замораживаетесь на месте").setValue(false);
    private final BooleanSetting reloadChunksSetting = new BooleanSetting("Перезагрузка чанков", "Перезагружает чанки при включении и выключении").setValue(true);
    private final BooleanSetting toggleOnLogSetting = new BooleanSetting("Выключать при выходе", "Выключает функцию при дисконнекте").setValue(true);

    public final ColorSetting fakeplayer = new ColorSetting("Цвет 1", "Первый цвет градиента")
            .value(ColorUtil.getColor(255, 50, 100, 255));

    public Vec3d pos, prevPos;

    public FreeCam() {
        super();
        settings(speedSetting, freezeSetting, reloadChunksSetting, toggleOnLogSetting);
    }

    @Override
    public void activate() {
        prevPos = pos = mc.getEntityRenderDispatcher().camera.getCameraPos();

        if (reloadChunksSetting.isValue()) {
            mc.worldRenderer.reload();
        }

        super.activate();
    }

    @Override
    public void deactivate() {
        if (reloadChunksSetting.isValue()) {
            mc.execute(mc.worldRenderer::reload);
        }

        super.deactivate();
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        switch (e.getPacket()) {
            case PlayerMoveC2SPacket move when freezeSetting.isValue() -> e.cancel();
            case PlayerRespawnS2CPacket respawn -> mc.execute(() -> setState(false));
            case GameJoinS2CPacket join -> mc.execute(() -> setState(false));
            default -> {}
        }
    }

    @EventHandler
    public void onMove(MoveEvent e) {
        if (freezeSetting.isValue()) {
            e.setMovement(Vec3d.ZERO);
        }
    }

    @EventHandler
    public void onInput(InputEvent e) {
        float speed = speedSetting.getValue();
        double[] motion = MoveUtil.calculateDirection(e.forward(), e.sideways(), speed);

        prevPos = pos;
        pos = pos.add(motion[0], e.getInput().jump() ? speed : e.getInput().sneak() ? -speed : 0, motion[1]);

        e.inputNone();
    }

    @EventHandler
    public void onCameraPosition(CameraPositionEvent e) {
        e.setPos(MathUtils.interpolate(prevPos, pos));
        mc.options.setPerspective(Perspective.FIRST_PERSON);
    }

    @EventHandler
    public void onChunkOcclusion(ChunkOcclusionEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        if (toggleOnLogSetting.isValue()) {
            setState(false);
        }
    }
}
