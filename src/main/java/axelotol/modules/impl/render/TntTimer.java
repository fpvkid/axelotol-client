package axelotol.modules.impl.render;

import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Fonts;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "TntTimer", category = ModuleCategory.RENDER, description = "Показывает имя и точное время до взрыва обычного и кастомного TNT")
public class TntTimer extends ModuleStructure {

    final ColorSetting safeColor = new ColorSetting("Начальный цвет", "Цвет TNT в начале отсчёта")
            .value(0xFF69D7FF);

    final ColorSetting dangerColor = new ColorSetting("Опасный цвет", "Цвет TNT перед взрывом")
            .value(0xFFFF5578);

    final SliderSettings maxDistance = new SliderSettings("Дальность", "Максимальная дистанция отображения")
            .range(16, 160)
            .setValue(96);

    final GroupSetting display = new GroupSetting("Отображение", "Типы TNT и дополнительные элементы")
            .setValue(true)
            .settings(maxDistance);

    final GroupSetting colors = new GroupSetting("Цвета", "Градиент безопасного и опасного состояния")
            .setValue(true)
            .settings(safeColor, dangerColor);

    final Int2IntMap initialFuse = new Int2IntOpenHashMap();
    final Int2ObjectMap<Label> labels = new Int2ObjectOpenHashMap<>();
    final List<TntEntity> trackedExplosives = new ArrayList<>();
    final List<Entity> nameBuffer = new ArrayList<>();

    static final TypeFilter<Entity, TntEntity> TNT = TypeFilter.instanceOf(TntEntity.class);
    static final TypeFilter<Entity, Entity> NAMED = TypeFilter.instanceOf(Entity.class);
    static final Predicate<TntEntity> ANY = tnt -> true;
    static final Predicate<Entity> NAMED_TAG = candidate ->
            !(candidate instanceof PlayerEntity) && candidate.hasCustomName() && candidate.getCustomName() != null;

    static final String DIVIDER = " | ";
    static final float SIZE = 5.5F;
    float dividerWidth = -1.0F;
    float lineHeight = -1.0F;
    int fontRevision = -1;

    public static TntTimer getInstance() {
        return Instance.get(TntTimer.class);
    }

    public TntTimer() {
        super();
        settings(display, colors);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        deactivate();
    }

    @Override
    public void deactivate() {
        initialFuse.clear();
        labels.clear();
        trackedExplosives.clear();
        nameBuffer.clear();
        dividerWidth = -1.0F;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        trackedExplosives.clear();
        if (mc.world == null || mc.player == null) {
            deactivate();
            return;
        }
        double reach = maxDistance.getValue();
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        mc.world.collectEntitiesByType(TNT, new Box(
                px - reach, py - reach, pz - reach,
                px + reach, py + reach, pz + reach), ANY, trackedExplosives);
        initialFuse.keySet().removeIf(id -> !(mc.world.getEntityById(id) instanceof TntEntity));
        labels.keySet().removeIf(id -> !(mc.world.getEntityById(id) instanceof TntEntity));
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (mc.world == null || mc.player == null || trackedExplosives.isEmpty()) return;
        int revision = Fonts.MEDIUM.revision();
        if (dividerWidth < 0.0F || fontRevision != revision) {
            labels.clear();
            fontRevision = revision;
            dividerWidth = Fonts.MEDIUM.getWidth(DIVIDER, SIZE);
            lineHeight = Fonts.MEDIUM.getHeight(SIZE);
        }
        double maxDist = maxDistance.getValue();
        double maxDistSq = maxDist * maxDist;
        for (int i = 0, n = trackedExplosives.size(); i < n; i++) {
            TntEntity tnt = trackedExplosives.get(i);
            int fuse = Math.max(0, tnt.getFuse());
            if (tnt.squaredDistanceTo(mc.player) > maxDistSq) continue;
            int initial = initialFuse.mergeInt(tnt.getId(), Math.max(fuse, 1), Math::max);
            drawLabel(event.getDrawContext(), tnt, fuse, initial, event.getPartialTicks());
        }
    }

    private void drawLabel(DrawContext context, Entity entity, int fuse, int initial, float tickDelta) {
        double px = MathHelper.lerp(tickDelta, entity.lastX, entity.getX());
        double py = MathHelper.lerp(tickDelta, entity.lastY, entity.getY()) + entity.getHeight() + 0.35;
        double pz = MathHelper.lerp(tickDelta, entity.lastZ, entity.getZ());
        Vec3d screen = Projection.worldSpaceToScreenSpace(new Vec3d(px, py, pz));
        if (screen.z <= 0.0 || screen.z >= 1.0) return;

        float seconds = Math.max(0.0F, (fuse - tickDelta) / 20.0F);
        int color = fuseColor(MathHelper.clamp(fuse / (float) Math.max(initial, 1), 0.0F, 1.0F));
        Label label = label(entity);
        int hundredths = Math.round(seconds * 100.0F);
        if (hundredths != label.hundredths) {
            label.hundredths = hundredths;
            int frac = hundredths % 100;
            label.timer = (hundredths / 100) + "." + (frac < 10 ? "0" : "") + frac + "с";
            label.timerWidth = Fonts.MEDIUM.getWidth(label.timer, SIZE);
        }

        float totalWidth = label.titleWidth + dividerWidth + label.timerWidth;
        float x = (float) screen.x - totalWidth / 2.0F;
        float y = (float) screen.y - lineHeight / 2.0F;
        float cardH = lineHeight + 2.5F;
        Render2D.rect(x - 4.0F, y - 1.25F, totalWidth + 8.0F, cardH, 0xD00A0A0C, 2.0F);
        Render2D.outline(x - 4.0F, y - 1.25F, totalWidth + 8.0F, cardH, 0.5F, 0x15FFFFFF, 2.0F);
        Fonts.MEDIUM.draw(label.title, x, y, SIZE, 0xFFE0E0E0);
        Fonts.MEDIUM.draw(DIVIDER, x + label.titleWidth, y, SIZE, 0x55FFFFFF);
        Fonts.MEDIUM.draw(label.timer, x + label.titleWidth + dividerWidth, y, SIZE, color);
    }

    private Label label(Entity entity) {
        Label label = labels.get(entity.getId());
        if (label == null) {
            label = new Label();
            label.title = resolveName(entity);
            label.titleWidth = Fonts.MEDIUM.getWidth(label.title, SIZE);
            labels.put(entity.getId(), label);
        }
        return label;
    }

    private int fuseColor(float ratio) {
        float danger = 1.0F - MathHelper.clamp(ratio, 0.0F, 1.0F);
        return ColorUtil.lerpColor(safeColor.getColor(), dangerColor.getColor(), danger * danger);
    }

    private String resolveName(Entity entity) {
        if (entity.hasCustomName() && entity.getCustomName() != null) return entity.getCustomName().getString();
        if (mc.world != null) {
            nameBuffer.clear();
            mc.world.collectEntitiesByType(NAMED, entity.getBoundingBox().expand(2.0), NAMED_TAG, nameBuffer);
            Entity nearest = null;
            double nearestDistance = 4.0;
            for (int i = 0, n = nameBuffer.size(); i < n; i++) {
                Entity candidate = nameBuffer.get(i);
                if (candidate == entity) continue;
                double distance = candidate.squaredDistanceTo(entity);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = candidate;
                }
            }
            nameBuffer.clear();
            if (nearest != null && nearest.getCustomName() != null) return nearest.getCustomName().getString();
        }
        if (entity instanceof TntEntity tnt && !tnt.getBlockState().isOf(Blocks.TNT)) {
            return tnt.getBlockState().getBlock().getName().getString();
        }
        return "TNT";
    }

    private static final class Label {
        String title;
        float titleWidth;
        String timer = "";
        float timerWidth;
        int hundredths = -1;
    }
}
