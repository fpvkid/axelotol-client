package axelotol.modules.impl.render;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.render.Render3D;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@FunctionRegister(
        name = "Graffiti",
        category = ModuleCategory.RENDER,
        description = "Рисует граффити-спреи из EvoVis на стенах и полу по клавише"
)
public class Graffiti extends ModuleStructure {
    private static final Identifier TEX_EVO = Identifier.of("axelotol", "textures/evocosmetic/graffiti/evo.png");
    private static final Identifier TEX_NOAI = Identifier.of("axelotol", "textures/evocosmetic/graffiti/noai.png");

    private record Spray(Vec3d center, Direction face, Identifier tex, int tint, float halfSize, long createdMs, long lifeMs) {}

    private final SelectSetting style = new SelectSetting("Картинка", "Текстура граффити")
            .value("EvoVis", "NoAI")
            .selected("EvoVis");

    private final BindSetting sprayKey = new BindSetting("Клавиша спрея", "Нанести граффити на блок в прицеле");

    private final ButtonSetting sprayBtn = new ButtonSetting("Нанести сейчас", "Ставит граффити перед тобой")
            .setButtonName("Нанести")
            .setRunnable(this::placeSpray);

    private final ColorSetting tint = new ColorSetting("Оттенок", "Цвет подсветки рамки и оттенка")
            .value(0xFFFFFFFF);

    private final SliderSettings size = new SliderSettings("Размер", "Ширина граффити в блоках")
            .range(0.6f, 3.0f).setValue(1.35f);

    private final SliderSettings lifeSec = new SliderSettings("Время жизни (с)", "Через сколько секунд граффити исчезнет")
            .range(10f, 180f).setValue(60f);

    private final List<Spray> sprays = new ArrayList<>();

    public Graffiti() {
        settings(style, sprayKey, sprayBtn, tint, size, lifeSec);
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (mc.player == null || mc.currentScreen != null) return;
        if (event.action() == 1 && sprayKey.getKey() > 0 && event.key() == sprayKey.getKey()) {
            placeSpray();
        }
    }

    public void placeSpray() {
        if (mc.player == null || mc.world == null) return;
        HitResult hit = mc.player.raycast(6.0, 0f, false);
        if (!(hit instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) {
            NotificationCenter.get().info("Graffiti: посмотри на блок ближе 6 м", 1800L);
            return;
        }
        Direction face = bhr.getSide();
        Vec3d normal = Vec3d.of(face.getVector());
        Vec3d pos = bhr.getPos().add(normal.multiply(0.025));
        Identifier tex = style.isSelected("NoAI") ? TEX_NOAI : TEX_EVO;
        sprays.add(new Spray(pos, face, tex, tint.getColorNoAlpha(), size.getValue() * 0.5f,
                System.currentTimeMillis(), (long) (lifeSec.getValue() * 1000L)));
        if (sprays.size() > 24) {
            sprays.remove(0);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (sprays.isEmpty() || mc.world == null) return;
        long now = System.currentTimeMillis();
        Iterator<Spray> it = sprays.iterator();
        while (it.hasNext()) {
            if (now - it.next().createdMs() >= sprays.get(0).lifeMs()) {
                it.remove();
            }
        }
        if (sprays.isEmpty()) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        MatrixStack matrices = event.getStack();
        VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();

        for (Spray s : sprays) {
            float age = (now - s.createdMs()) / (float) s.lifeMs();
            float fadeIn = Math.min(1f, (now - s.createdMs()) / 180f);
            float fadeOut = age > 0.85f ? Math.max(0f, (1f - age) / 0.15f) : 1f;
            float alphaF = fadeIn * fadeOut;
            int a = Math.max(0, Math.min(255, (int) (alphaF * 255f)));
            if (a <= 2) continue;

            Vec3d right;
            Vec3d up;
            if (s.face() == Direction.UP || s.face() == Direction.DOWN) {
                right = new Vec3d(1, 0, 0);
                up = new Vec3d(0, 0, s.face() == Direction.UP ? -1 : 1);
            } else {
                Vec3d n = Vec3d.of(s.face().getVector());
                up = new Vec3d(0, 1, 0);
                right = up.crossProduct(n).normalize();
            }

            float hs = s.halfSize() * (0.85f + 0.15f * fadeIn);
            Vec3d c = s.center();
            Vec3d p1 = c.subtract(right.multiply(hs)).subtract(up.multiply(hs));
            Vec3d p2 = c.add(right.multiply(hs)).subtract(up.multiply(hs));
            Vec3d p3 = c.add(right.multiply(hs)).add(up.multiply(hs));
            Vec3d p4 = c.subtract(right.multiply(hs)).add(up.multiply(hs));

            RenderLayer layer = RenderLayers.entityTranslucent(s.tex());
            VertexConsumer vc = consumers.getBuffer(layer);
            matrices.push();
            matrices.translate(-cam.x, -cam.y, -cam.z);
            MatrixStack.Entry entry = matrices.peek();

            int r = (s.tint() >> 16) & 0xFF;
            int g = (s.tint() >> 8) & 0xFF;
            int b = s.tint() & 0xFF;
            float nx = s.face().getOffsetX();
            float ny = s.face().getOffsetY();
            float nz = s.face().getOffsetZ();

            vc.vertex(entry, (float) p1.x, (float) p1.y, (float) p1.z).color(r, g, b, a).texture(0f, 1f).overlay(OverlayTexture.DEFAULT_UV).light(0x00F000F0).normal(entry, nx, ny, nz);
            vc.vertex(entry, (float) p2.x, (float) p2.y, (float) p2.z).color(r, g, b, a).texture(1f, 1f).overlay(OverlayTexture.DEFAULT_UV).light(0x00F000F0).normal(entry, nx, ny, nz);
            vc.vertex(entry, (float) p3.x, (float) p3.y, (float) p3.z).color(r, g, b, a).texture(1f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(0x00F000F0).normal(entry, nx, ny, nz);
            vc.vertex(entry, (float) p4.x, (float) p4.y, (float) p4.z).color(r, g, b, a).texture(0f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(0x00F000F0).normal(entry, nx, ny, nz);
            matrices.pop();

            int border = (s.tint() & 0x00FFFFFF) | ((a / 2) << 24);
            Render3D.drawLine(p1.x, p1.y, p1.z, p2.x, p2.y, p2.z, border, border, 1.5f, false);
            Render3D.drawLine(p2.x, p2.y, p2.z, p3.x, p3.y, p3.z, border, border, 1.5f, false);
            Render3D.drawLine(p3.x, p3.y, p3.z, p4.x, p4.y, p4.z, border, border, 1.5f, false);
            Render3D.drawLine(p4.x, p4.y, p4.z, p1.x, p1.y, p1.z, border, border, 1.5f, false);
        }
        consumers.draw();
    }
}
