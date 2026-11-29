package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DrawEvent;
import axelotol.modules.impl.combat.AntiBot;
import axelotol.modules.impl.combat.AutoCrystal;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.clickgui.ClickGui;
import axelotol.util.ColorUtil;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.icon.Icon;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "Arrows", category = ModuleCategory.RENDER, description = "Радар-стрелки на игроков вокруг прицела")
public class Arrows extends ModuleStructure {
    final SelectSetting style = new SelectSetting("Стиль", "Вид указателей")
            .value("Дуга и шеврон", "Неоновая дуга", "Шеврон")
            .selected("Дуга и шеврон");
    final MultiSelectSetting targets = new MultiSelectSetting("Показывать", "На кого указывать")
            .value("Игроки", "Друзья", "Вектор цели")
            .selected("Игроки", "Друзья", "Вектор цели");
    final MultiSelectSetting info = new MultiSelectSetting("Инфо", "Подписи возле стрелки")
            .value("Дистанция", "Здоровье", "Ник")
            .selected("Дистанция");
    final BooleanSetting onlyOffscreen = new BooleanSetting("Только за экраном", "Скрывать стрелку, если игрок уже виден в центре экрана")
            .setValue(false);
    final SliderSettings radius = new SliderSettings("Радиус", "Отступ стрелок от прицела")
            .range(28f, 110f)
            .setValue(48f);
    final SliderSettings size = new SliderSettings("Размер", "Масштаб стрелок и дуг")
            .range(0.7f, 1.6f)
            .setValue(1.0f);

    public Arrows() {
        super();
        settings(style, targets, info, onlyOffscreen, radius, size);
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (mc.player == null || mc.world == null || mc.options.hudHidden || ClickGui.isOpen()) return;
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        float cx = sw * 0.5f;
        float cy = sh * 0.5f;
        float s = size.getValue();
        float r = radius.getValue();
        float dt = event.getPartialTicks();
        AntiBot antiBot = AntiBot.getInstance();
        Entity combatTarget = activeTarget();
        boolean showPlayers = targets.isSelected("Игроки");
        boolean showFriends = targets.isSelected("Друзья");
        boolean highlightTarget = targets.isSelected("Вектор цели");
        String selStyle = style.getSelected();
        boolean drawArc = !"Шеврон".equals(selStyle);
        boolean drawChevron = !"Неоновая дуга".equals(selStyle);
        float pulse = Ease.pulse(900L, 0L);

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || player.isRemoved() || !player.isAlive() || player.isSpectator()) continue;
            if (player.getCustomName() != null && player.getCustomName().getString().startsWith("Ghost_")) continue;
            if (antiBot != null && antiBot.isState() && antiBot.isBot(player)) continue;
            boolean isFriend = FriendUtils.isFriend(player);
            if (isFriend && !showFriends) continue;
            if (!isFriend && !showPlayers) continue;
            Vec3d pos = player.getLerpedPos(dt);
            if (onlyOffscreen.isValue() && isVisibleInCenter(pos, player.getHeight(), sw, sh)) continue;

            boolean isTarget = highlightTarget && player == combatTarget;
            double dist = Math.sqrt(mc.player.squaredDistanceTo(pos));
            float distFade = isTarget ? 1f : MathHelper.clamp(1.1f - (float) (dist / 140.0) * 0.45f, 0.48f, 1f);
            float ang = heading(pos.x, pos.z);
            float rad = (float) Math.toRadians(ang);
            float dx = MathHelper.sin(rad);
            float dy = -MathHelper.cos(rad);
            int baseCol = resolveColor(isFriend, isTarget, pulse);
            int alpha = Math.round((isTarget ? 245f : 215f) * distFade);
            int mainCol = ColorUtil.applyAlpha(baseCol, alpha);
            int glowCol = ColorUtil.applyAlpha(baseCol, Math.round(alpha * 0.34f));

            if (drawArc) {
                float span = isTarget ? 30f : 22f;
                float arcRot = ang + 90f;
                Render2D.arc(cx - r, cy - r, r * 2f, 3.6f * s, span + 4f, arcRot, glowCol);
                Render2D.arc(cx - r, cy - r, r * 2f, 1.55f * s, span, arcRot, mainCol);
            }
            if (drawChevron) {
                float cr = drawArc ? r + 5.2f * s : r;
                float px = cx + dx * cr;
                float py = cy + dy * cr;
                float iconSize = (isTarget ? 9.5f : 8.2f) * s;
                Icon.ARROW_UP.drawSpinning(px, py, iconSize + 2.2f * s, UiTheme.shade(Math.round(alpha * 0.72f)), ang);
                Icon.ARROW_UP.drawSpinning(px, py, iconSize, mainCol, ang);
            }
            String label = buildLabel(player, dist);
            if (!label.isEmpty()) {
                float lr = r + (drawChevron ? 15f : 11f) * s;
                float lx = MathHelper.clamp(cx + dx * lr, 24f, sw - 24f);
                float ly = MathHelper.clamp(cy + dy * lr, 12f, sh - 12f);
                float fontSize = 4.9f * MathHelper.clamp(s, 0.8f, 1.3f);
                float tw = Fonts.CODE.getWidth(label, fontSize);
                float th = Fonts.CODE.getHeight(fontSize);
                float pw = tw + 4.4f;
                float ph = th + 2.6f;
                float bx = lx - pw * 0.5f;
                float by = ly - ph * 0.5f;
                Ui.fill(bx, by, pw, ph, 1.8f, UiTheme.bg(Math.round(210f * distFade)));
                Ui.hairline(bx, by, pw, ph, 1.8f, ColorUtil.applyAlpha(baseCol, Math.round(115f * distFade)));
                Fonts.CODE.draw(label, bx + 2.2f, by + (ph - th) * 0.5f, fontSize, UiTheme.text(Math.round(240f * distFade)));
            }
        }
    }

    private String buildLabel(PlayerEntity player, double dist) {
        boolean showDist = info.isSelected("Дистанция");
        boolean showHp = info.isSelected("Здоровье");
        boolean showNick = info.isSelected("Ник");
        if (!showDist && !showHp && !showNick) return "";
        StringBuilder sb = new StringBuilder();
        if (showNick) sb.append(Ui.clip(player.getName().getString(), 42f, 5.0f));
        if (showHp) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Math.max(0, Math.round(player.getHealth() + player.getAbsorptionAmount()))).append("hp");
        }
        if (showDist) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Math.round(dist)).append('m');
        }
        return sb.toString();
    }

    private static int resolveColor(boolean isFriend, boolean isTarget, float pulse) {
        if (isFriend) return UiTheme.good(255);
        if (isTarget) return ColorUtil.lerpColor(UiTheme.bad(255), UiTheme.accent(255), 0.35f * pulse);
        return UiTheme.accent(255);
    }

    private static Entity activeTarget() {
        if (kkkkk.getInstance() != null && kkkkk.getInstance().isState() && kkkkk.target != null && kkkkk.target.isAlive()) {
            return kkkkk.target;
        }
        if (AutoCrystal.getInstance() != null && AutoCrystal.getInstance().isState() && AutoCrystal.target != null && AutoCrystal.target.isAlive()) {
            return AutoCrystal.target;
        }
        return null;
    }

    private static boolean isVisibleInCenter(Vec3d pos, float h, float sw, float sh) {
        Vec3d mid = pos.add(0.0, h * 0.5, 0.0);
        if (!Projection.isInFrontOfCamera(mid)) return false;
        Vec3d s = Projection.worldSpaceToScreenSpace(mid);
        if (!Double.isFinite(s.x) || !Double.isFinite(s.y)) return false;
        return s.x > sw * 0.22 && s.x < sw * 0.78 && s.y > sh * 0.16 && s.y < sh * 0.84;
    }

    private float heading(double x, double z) {
        double angle = Math.atan2(x - mc.player.getX(), z - mc.player.getZ())
                + Math.toRadians(mc.gameRenderer.getCamera().getYaw());
        return (float) -Math.toDegrees(angle);
    }
}
