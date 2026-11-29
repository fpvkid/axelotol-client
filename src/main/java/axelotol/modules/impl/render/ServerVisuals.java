package axelotol.modules.impl.render;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.lang.LangDict;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.render.font.Fonts;
import axelotol.util.repository.friend.FriendUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "ServerVisuals", category = ModuleCategory.RENDER, description = "Продвинутые таймеры и зоны предметов FunTime и HolyWorld")
public class ServerVisuals extends ModuleStructure {
    final MultiSelectSetting elements = new MultiSelectSetting("Элементы", "Части визуализации серверных предметов")
            .value("Таймеры", "Радиусы", "Области трапок", "Направление")
            .selected("Таймеры", "Радиусы", "Области трапок", "Направление");

    final SelectSetting animation = new SelectSetting("Анимация", "Стиль движения границы зоны")
            .value("Импульс", "Сканер", "Спокойная")
            .selected("Сканер");

    final BooleanSetting autoDetect = new BooleanSetting("Автоопределение", "Распознаёт брошенные и именованные серверные сущности")
            .setValue(true);

    final BooleanSetting enemyReaction = new BooleanSetting("Реакция на цель", "Меняет цвет зоны, когда противник вошёл внутрь")
            .setValue(true);

    final ColorSetting trapColor = new ColorSetting("Цвет трапок", "Цвет области установленной трапки")
            .value(0xFFFF657A);

    final ColorSetting effectColor = new ColorSetting("Цвет эффектов", "Цвет дезориентации и радиусных предметов")
            .value(0xFF8B7CFF);

    final ColorSetting activeColor = new ColorSetting("Цвет активации", "Цвет зоны при попадании противника")
            .value(0xFF62F2A2);

    final SliderSettings trapDuration = new SliderSettings("Время трапки", "Длительность таймера трапки в секундах")
            .range(3.0F, 30.0F)
            .setValue(15.0F);

    final SliderSettings effectDuration = new SliderSettings("Время эффектов", "Длительность радиусных эффектов в секундах")
            .range(2.0F, 20.0F)
            .setValue(8.0F);

    final SliderSettings maxDistance = new SliderSettings("Дальность", "Максимальная дальность серверных визуалов")
            .range(16, 160)
            .setValue(96);

    final GroupSetting detectionGroup = new GroupSetting("Распознавание", "Автоматическое обнаружение FunTime и HolyWorld предметов")
            .setValue(true)
            .settings(autoDetect, maxDistance);

    final GroupSetting displayGroup = new GroupSetting("Отображение", "Состав и анимация серверных зон")
            .setValue(true)
            .settings(elements, animation, enemyReaction);

    final GroupSetting timingGroup = new GroupSetting("Тайминги", "Ручная длительность серверных эффектов")
            .setValue(true)
            .settings(trapDuration, effectDuration);

    final GroupSetting colorGroup = new GroupSetting("Палитра", "Цвета зон и состояния активации")
            .setValue(true)
            .settings(trapColor, effectColor, activeColor);

    final List<Marker> markers = new ArrayList<>();
    final IntSet trackedEntities = new IntOpenHashSet();
    int scanTicker;
    int tick;

    int elementsRevision = -1;
    boolean timersOn, radiusOn, trapAreaOn, directionOn;

    String animationKey;
    boolean pulseAnim, scanAnim, calmAnim;

    static final BlockPos.Mutable SCAN = new BlockPos.Mutable();

    public static ServerVisuals getInstance() {
        return Instance.get(ServerVisuals.class);
    }

    public ServerVisuals() {
        super();
        settings(detectionGroup, displayGroup, timingGroup, colorGroup);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        markers.clear();
        trackedEntities.clear();
        scanTicker = 0;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() || mc.player == null || mc.world == null) return;
        if (!(event.getPacket() instanceof PlayerInteractItemC2SPacket packet)) return;
        ItemStack stack = mc.player.getStackInHand(packet.getHand());
        MarkerType type = classify(stack);
        if (type == null) return;
        addMarker(type, predictedPosition(type), null, searchableName(stack), false);
    }

    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!autoDetect.isValue() || event.getEntity() == null) return;
        detectEntity(event.getEntity());
    }

    @EventHandler
    public void onTick(TickEvent event) {
        tick++;
        if (!autoDetect.isValue() || mc.world == null || ++scanTicker < 10) return;
        scanTicker = 0;
        for (Entity entity : mc.world.getEntities()) {
            if (!trackedEntities.contains(entity.getId())) detectEntity(entity);
        }
        if (trackedEntities.size() > 1024) trackedEntities.clear();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null || markers.isEmpty()) return;
        refreshElements();
        refreshAnimation();
        long now = System.currentTimeMillis();
        Vec3d self = mc.player.getEntityPos();
        double maxDist = maxDistance.getValue();
        double maxDistSq = maxDist * maxDist;

        int write = 0;
        for (int i = 0, n = markers.size(); i < n; i++) {
            Marker marker = markers.get(i);
            marker.updateSource(now);
            float progress = (now - marker.startedAt) / (float) marker.durationMs;
            if (progress >= 1.0F) continue;
            markers.set(write++, marker);
            if (marker.center.squaredDistanceTo(self) > maxDistSq) continue;
            renderMarker(marker, MathHelper.clamp(progress, 0.0F, 1.0F));
        }
        for (int i = markers.size() - 1; i >= write; i--) markers.remove(i);
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (markers.isEmpty() || mc.player == null) return;
        refreshElements();
        if (!timersOn) return;
        long now = System.currentTimeMillis();
        Vec3d self = mc.player.getEntityPos();
        double maxDist = maxDistance.getValue();
        double maxDistSq = maxDist * maxDist;
        for (int i = 0, n = markers.size(); i < n; i++) {
            Marker marker = markers.get(i);
            if (marker.center.squaredDistanceTo(self) > maxDistSq) continue;
            float remaining = Math.max(0.0F, (marker.durationMs - (now - marker.startedAt)) / 1000.0F);
            drawTimer(event.getDrawContext(), marker, remaining);
        }
    }

    private void refreshElements() {
        int revision = elements.getRevision();
        if (revision == elementsRevision) return;
        elementsRevision = revision;
        timersOn = elements.isSelected("Таймеры");
        radiusOn = elements.isSelected("Радиусы");
        trapAreaOn = elements.isSelected("Области трапок");
        directionOn = elements.isSelected("Направление");
    }

    private void refreshAnimation() {
        String selected = animation.getSelected();
        if (selected == animationKey) return;
        animationKey = selected;
        pulseAnim = animation.isSelected("Импульс");
        scanAnim = animation.isSelected("Сканер");
        calmAnim = animation.isSelected("Спокойная");
    }

    public void trackServerItem(String key, Vec3d position) {
        MarkerType type = switch (key) {
            case "trap", "trap_holy" -> MarkerType.TRAP;
            case "dtrap" -> MarkerType.EXPLOSIVE_TRAP;
            case "disorientation" -> MarkerType.DISORIENTATION;
            case "fireSwirl" -> MarkerType.FIRE_SWIRL;
            case "sugar" -> MarkerType.DUST;
            case "snow" -> MarkerType.FROST;
            case "bojaura" -> MarkerType.AURA;
            case "plast" -> MarkerType.WALL;
            default -> null;
        };
        if (type != null) addMarker(type, type.trap ? position : predictedPosition(type), null, type.label, false);
    }

    private void detectEntity(Entity entity) {
        if (entity == mc.player || trackedEntities.contains(entity.getId())) return;
        MarkerType type = null;
        String detectedName = null;
        boolean projectile = entity instanceof ThrownItemEntity;
        if (entity instanceof ThrownItemEntity thrown) {
            type = classify(thrown.getStack());
            detectedName = searchableName(thrown.getStack());
        }
        if (type == null && entity.hasCustomName() && entity.getCustomName() != null) {
            type = classifyText(entity.getCustomName().getString().toLowerCase(Locale.ROOT), ItemStack.EMPTY);
        }
        if (type == null) return;
        if (detectedName == null) detectedName = entity.getDisplayName().getString();
        trackedEntities.add(entity.getId());
        addMarker(type, entity.getEntityPos(), entity, detectedName, projectile);
    }

    private void addMarker(MarkerType type, Vec3d position, Entity source, String detectedName, boolean waitForLanding) {
        long now = System.currentTimeMillis();
        Vec3d center = normalize(position);
        for (int i = 0, n = markers.size(); i < n; i++) {
            Marker marker = markers.get(i);
            if (marker.type != type) continue;
            if (source != null && marker.source != null && marker.source.getId() == source.getId()) return;
            if (marker.center.squaredDistanceTo(center) < 10.0 && now - marker.startedAt < 1100L) {
                if (source != null) {
                    marker.source = source;
                    marker.waitForLanding = waitForLanding;
                    marker.rename(cleanLabel(detectedName, type.label));
                }
                return;
            }
        }
        long duration = (long) ((type.trap ? trapDuration.getValue() : effectDuration.getValue()) * 1000.0F);
        markers.add(new Marker(type, center, now, duration, source, cleanLabel(detectedName, type.label), waitForLanding));
        while (markers.size() > 32) markers.remove(0);
    }

    private Vec3d predictedPosition(MarkerType type) {
        if (mc.player == null || mc.world == null || type.trap) return mc.player != null ? mc.player.getEntityPos() : Vec3d.ZERO;
        Vec3d start = mc.player.getEyePos();
        Vec3d end = start.add(mc.player.getRotationVec(1.0F).multiply(Math.min(10.0F, Math.max(5.0F, type.radius * 0.72F))));
        BlockHitResult hit = mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getPos();
    }

    private Vec3d normalize(Vec3d position) {
        return new Vec3d(Math.floor(position.x) + 0.5, position.y + 0.03, Math.floor(position.z) + 0.5);
    }

    private void renderMarker(Marker marker, float progress) {
        int base = marker.type.trap ? trapColor.getColor() : effectColor.getColor();
        if (enemyReaction.isValue()) {
            if (marker.enemyTick != tick) {
                marker.enemyTick = tick;
                marker.enemyInside = hasEnemyInside(marker);
            }
            if (marker.enemyInside) base = ColorUtil.lerpColor(base, activeColor.getColor(), 0.74F);
        }
        float fade = progress < 0.8F ? 1.0F : 1.0F - (progress - 0.8F) / 0.2F;
        float pulse = animationPulse(progress);

        if (radiusOn) drawRadius(marker.center, marker.type.radius, base, fade, progress, pulse);
        if (marker.type.trap && trapAreaOn) drawTrapVolume(marker, base, fade, pulse);
        if (directionOn) drawDirection(marker, base, fade);
    }

    private void drawTrapVolume(Marker marker, int color, float fade, float pulse) {
        if (marker.volume == null || tick - marker.volumeTick >= 4 || !marker.center.equals(marker.volumeCenter)) {
            scanVolume(marker);
        }

        Box box = marker.volume;
        int fill = ColorUtil.withAlpha(color, (int) (fade * (18.0F + pulse * 16.0F)));
        int line = ColorUtil.withAlpha(color, (int) (fade * (155.0F + pulse * 72.0F)));
        Render3D.drawBox(box, fill, 1.25F, false, true, false);
        Render3D.drawBox(box, line, 1.35F, true, false, false);

        int webColor = ColorUtil.withAlpha(0xFFFFCC00, (int) (fade * 35.0F));
        for (int i = 0, n = marker.webs.size(); i < n; i++) {
            Render3D.drawBox(marker.webs.get(i), webColor, 1.0F, true, true, false);
        }

        if (scanAnim) {
            double heightVal = marker.volumeFound ? (box.maxY - box.minY) : marker.type.height;
            double minYVal = marker.volumeFound ? box.minY : marker.center.y;
            double scanY = minYVal + heightVal * ((System.currentTimeMillis() % 1800L) / 1800.0);
            Box scan = new Box(box.minX, scanY, box.minZ, box.maxX, scanY + 0.025, box.maxZ);
            Render3D.drawBox(scan, ColorUtil.withAlpha(color, (int) (fade * 42.0F)), 1.0F, false, true, false);
            Render3D.drawBox(scan, ColorUtil.withAlpha(color, (int) (fade * 190.0F)), 1.0F, true, false, false);
        }
    }

    private void scanVolume(Marker marker) {
        marker.volumeTick = tick;
        marker.volumeCenter = marker.center;
        marker.webs.clear();

        int cx = MathHelper.floor(marker.center.x);
        int cy = MathHelper.floor(marker.center.y);
        int cz = MathHelper.floor(marker.center.z);
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        boolean found = false;

        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -2; dy <= 5; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    int x = cx + dx, y = cy + dy, z = cz + dz;
                    Block block = mc.world.getBlockState(SCAN.set(x, y, z)).getBlock();
                    if (block != Blocks.OBSIDIAN && block != Blocks.CRYING_OBSIDIAN
                            && block != Blocks.NETHERITE_BLOCK && block != Blocks.COBWEB
                            && block != Blocks.RESPAWN_ANCHOR) continue;
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (z < minZ) minZ = z;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                    if (z > maxZ) maxZ = z;
                    found = true;
                    if (block == Blocks.COBWEB) marker.webs.add(new Box(SCAN));
                }
            }
        }

        marker.volumeFound = found;
        if (found) {
            marker.volume = new Box(minX, minY, minZ, maxX + 1.0, maxY + 1.0, maxZ + 1.0);
        } else {
            double half = marker.type.radius;
            marker.volume = new Box(marker.center.x - half, marker.center.y, marker.center.z - half,
                    marker.center.x + half, marker.center.y + marker.type.height, marker.center.z + half);
        }
    }

    private void drawRadius(Vec3d center, float radius, int color, float fade, float progress, float pulse) {
        int segments = 80;
        float phase = calmAnim ? 0.0F : progress * MathHelper.TAU * 1.5F;
        float animatedRadius = radius * (pulseAnim ? 0.96F + pulse * 0.04F : 1.0F);
        double y = center.y + 0.02;
        double prevX = center.x + Math.cos(phase) * animatedRadius;
        double prevZ = center.z + Math.sin(phase) * animatedRadius;
        int glow = ColorUtil.withAlpha(color, (int) (fade * (22.0F + pulse * 15.0F)));
        float flat = pulse * 0.45F;
        float scanPhase = phase * 2.4F;
        float step = MathHelper.TAU / segments;

        for (int index = 1; index <= segments; index++) {
            float angle = phase + index * step;
            double currX = center.x + Math.cos(angle) * animatedRadius;
            double currZ = center.z + Math.sin(angle) * animatedRadius;
            float highlight = scanAnim
                    ? (float) Math.pow(Math.max(0.0F, Math.cos(angle - scanPhase)), 12.0)
                    : flat;
            int core = ColorUtil.withAlpha(color, (int) (fade * (145.0F + highlight * 105.0F)));
            Render3D.drawLine(prevX, y, prevZ, currX, y, currZ, glow, glow, 4.4F, false);
            Render3D.drawLine(prevX, y, prevZ, currX, y, currZ, core, core, 1.2F, false);
            prevX = currX;
            prevZ = currZ;
        }
    }

    private void drawDirection(Marker marker, int color, float fade) {
        Vec3d start = mc.player.getEntityPos().add(0.0, 0.08, 0.0);
        Vec3d end = marker.center.add(0.0, 0.08, 0.0);
        if (start.squaredDistanceTo(end) < 9.0) return;
        Render3D.drawLineGradient(start, end, ColorUtil.withAlpha(color, 28), ColorUtil.withAlpha(color, 18), 3.0F, false);
        Render3D.drawLineGradient(start, end, ColorUtil.withAlpha(color, (int) (fade * 105.0F)),
                ColorUtil.withAlpha(color, (int) (fade * 42.0F)), 0.75F, false);
    }

    private void drawTimer(DrawContext context, Marker marker, float remaining) {
        Vec3d screen = Projection.worldSpaceToScreenSpace(marker.center.add(0.0, marker.type.height + 0.35, 0.0));
        if (screen.z <= 0.0 || screen.z >= 1.0) return;
        int tenths = Math.round(remaining * 10.0F);
        if (tenths != marker.timerTenths) {
            marker.timerTenths = tenths;
            marker.timerText = (tenths / 10) + "." + (tenths % 10) + " " + LangDict.tr("сек");
            marker.timeWidth = Fonts.MEDIUM.getWidth(marker.timerText, 5.1F);
        }
        String time = marker.timerText;
        String title = LangDict.tr(marker.detectedName);
        float titleWidth = Fonts.BOLD.getWidth(title, 5.6F);
        float timeWidth = marker.timeWidth;
        float width = Math.max(titleWidth, timeWidth) + 12.0F;
        float x = (float) screen.x - width / 2.0F;
        float y = (float) screen.y - 9.0F;
        int color = marker.type.trap ? trapColor.getColor() : effectColor.getColor();
        Render2D.rect(x, y, width, 18.0F, 0xDD090A0F, 3.0F);
        Render2D.outline(x, y, width, 18.0F, 0.6F, ColorUtil.withAlpha(color, 145), 3.0F);
        Fonts.BOLD.draw(title, x + (width - titleWidth) / 2.0F, y + 2.8F, 5.6F, 0xFFFFFFFF);
        Fonts.MEDIUM.draw(time, x + (width - timeWidth) / 2.0F, y + 10.2F, 5.1F, color);
        float ratio = MathHelper.clamp(remaining * 1000.0F / marker.durationMs, 0.0F, 1.0F);
        Render2D.rect(x + 4.0F, y + 16.0F, width - 8.0F, 1.1F, 0x30FFFFFF, 0.55F);
        Render2D.rect(x + 4.0F, y + 16.0F, (width - 8.0F) * ratio, 1.1F, color, 0.55F);
    }

    private boolean hasEnemyInside(Marker marker) {
        if (mc.world == null) return false;
        double radiusSquared = marker.type.radius * marker.type.radius;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || FriendUtils.isFriend(player)) continue;
            double dx = player.getX() - marker.center.x;
            double dz = player.getZ() - marker.center.z;
            if (dx * dx + dz * dz <= radiusSquared) return true;
        }
        return false;
    }

    private MarkerType classify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        return classifyText(searchableText(stack), stack);
    }

    private MarkerType classifyText(String text, ItemStack stack) {
        if (text.contains("дезориентац") || text.contains("disorient")) return MarkerType.DISORIENTATION;
        if (text.contains("огненный смерч") || text.contains("fire swirl")) return MarkerType.FIRE_SWIRL;
        if (text.contains("явная пыль") || text.contains("радиус: 10")) return MarkerType.DUST;
        if (text.contains("снежок заморозк") || text.contains("ледяная сфера") || text.contains("заморозк")) return MarkerType.FROST;
        if (text.contains("божья аура") || text.contains("божественная аура")) return MarkerType.AURA;
        if (text.contains("пласт") || text.contains("нерушимая стена") || text.contains("стена") || text.contains("барьер") || text.contains("barrier") || text.contains("щит") || text.contains("shield wall")) return MarkerType.WALL;
        if (text.contains("ледяная трапк") || text.contains("ice trap") || text.contains("ледяная ловушк")) return MarkerType.ICE_TRAP;
        if (text.contains("огненная трапк") || text.contains("fire trap") || text.contains("огненная ловушк")) return MarkerType.FIRE_TRAP;
        if (text.contains("взрывная трап") || text.contains("explosive trap") || text.contains("динамитн") || text.contains("dynamite") || text.contains("бомба") || text.contains("bomb trap")) return MarkerType.EXPLOSIVE_TRAP;
        if (text.contains("трапк") || text.contains("нерушимая клетка") || text.contains("trap") || text.contains("ловушк") || text.contains("клетк") || text.contains("cage") || text.contains("капкан") || text.contains("сеть") || text.contains("net") || text.contains("западн") || text.contains("network trap") || text.contains("нерушимая ловушк") || text.contains("святая клетк") || text.contains("holy cage") || text.contains("holy trap") || text.contains("святая трапк") || text.contains("тюрьм") || text.contains("prison")) {
            return !stack.isEmpty() && stack.isOf(Items.PRISMARINE_SHARD) ? MarkerType.EXPLOSIVE_TRAP : MarkerType.TRAP;
        }
        return null;
    }

    private String searchableText(ItemStack stack) {
        StringBuilder builder = new StringBuilder(stack.getName().getString().toLowerCase(Locale.ROOT));
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) builder.append(' ').append(line.getString().toLowerCase(Locale.ROOT));
        }
        return builder.toString();
    }

    private String searchableName(ItemStack stack) {
        return stack == null || stack.isEmpty() ? "Серверный эффект" : stack.getName().getString();
    }

    private String cleanLabel(String value, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        String clean = value.replace('§', ' ').trim();
        if (clean.length() > 28) clean = clean.substring(0, 27) + "…";
        return clean.isBlank() ? fallback : clean;
    }

    private float animationPulse(float progress) {
        if (calmAnim) return 0.5F;
        float speed = scanAnim ? 5.0F : 8.0F;
        return 0.5F + 0.5F * (float) Math.sin(progress * speed * MathHelper.TAU);
    }

    private enum MarkerType {
        TRAP("Трапка", 2.5F, 4.5F, true),
        EXPLOSIVE_TRAP("Взрывная трапка", 5.0F, 8.0F, true),
        ICE_TRAP("Ледяная трапка", 3.0F, 5.0F, true),
        FIRE_TRAP("Огненная трапка", 3.5F, 6.0F, true),
        DISORIENTATION("Дезориентация", 10.0F, 0.1F, false),
        FIRE_SWIRL("Огненный смерч", 10.0F, 0.1F, false),
        DUST("Явная пыль", 10.0F, 0.1F, false),
        FROST("Заморозка", 7.0F, 0.1F, false),
        AURA("Божья аура", 2.0F, 0.1F, false),
        WALL("Пласт", 2.5F, 5.0F, true);

        final String label;
        final float radius;
        final float height;
        final boolean trap;

        MarkerType(String label, float radius, float height, boolean trap) {
            this.label = label;
            this.radius = radius;
            this.height = height;
            this.trap = trap;
        }
    }

    private static final class Marker {
        final MarkerType type;
        Vec3d center;
        long startedAt;
        final long durationMs;
        Entity source;
        String detectedName;
        boolean waitForLanding;

        final List<Box> webs = new ArrayList<>();
        Box volume;
        Vec3d volumeCenter;
        int volumeTick = Integer.MIN_VALUE;
        boolean volumeFound;

        int enemyTick = Integer.MIN_VALUE;
        boolean enemyInside;

        int timerTenths = -1;
        String timerText = "";
        float timeWidth;
        float titleWidth = -1.0F;

        Marker(MarkerType type, Vec3d center, long startedAt, long durationMs, Entity source,
               String detectedName, boolean waitForLanding) {
            this.type = type;
            this.center = center;
            this.startedAt = startedAt;
            this.durationMs = durationMs;
            this.source = source;
            this.detectedName = detectedName;
            this.waitForLanding = waitForLanding;
        }

        void rename(String name) {
            if (name.equals(detectedName)) return;
            detectedName = name;
            titleWidth = -1.0F;
        }

        void updateSource(long now) {
            if (source == null) return;
            center = source.getEntityPos();
            if (waitForLanding && !source.isRemoved() && source.isAlive()) {
                startedAt = now;
            } else if (source.isRemoved() || !source.isAlive()) {
                center = new Vec3d(Math.floor(center.x) + 0.5, center.y + 0.03, Math.floor(center.z) + 0.5);
                source = null;
                startedAt = now;
            }
        }
    }
}
