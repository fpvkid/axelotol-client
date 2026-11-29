package axelotol.modules.impl.render;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.AutoCrystal;
import axelotol.modules.impl.combat.TriggerBot;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.render.killeffect.KillBurst;
import axelotol.modules.impl.render.killeffect.KillTracker;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.render.GlowSprites;
import axelotol.util.render.clientpipeline.ClientPipelines;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

@FunctionRegister(name = "KillEffect", category = ModuleCategory.RENDER, description = "Анимации убийства: волны, шлейфы и частицы")
public class KillEffect extends ModuleStructure {
    private static final int MAX_EFFECTS = 8;
    private static final double MAX_DISTANCE_SQ = 64 * 64;

    public final SelectSetting mode = new SelectSetting("Режим", "Композиция эффекта убийства")
            .value("Растворение", "Взлёт", "Имплозия", "Молния", "Осколки", "Пепел")
            .selected("Растворение");
    public final ColorSetting color = new ColorSetting("Основной цвет", "Цвет волн и основных частиц")
            .value(0xFF86CEFF).setColorMode(ColorSetting.CLIENT_MODE);
    public final ColorSetting secondaryColor = new ColorSetting("Второй цвет", "Оттенок шлейфов и осколков")
            .value(0xFFB9A6FF);
    public final SliderSettings duration = new SliderSettings("Длительность", "Время анимации в секундах")
            .range(0.6f, 3.0f).setValue(1.5f);
    public final SliderSettings scale = new SliderSettings("Масштаб", "Размер всей композиции")
            .range(0.5f, 2.5f).setValue(1.0f);
    public final SliderSettings density = new SliderSettings("Частицы", "Плотность частиц и осколков")
            .range(0.5f, 1.5f).setValue(1.0f);
    public final SliderSettings brightness = new SliderSettings("Яркость", "Интенсивность эффекта")
            .range(0.25f, 1.0f).setValue(0.7f);
    public final BooleanSetting playSound = new BooleanSetting("Звук", "Звук выбранного эффекта")
            .setValue(true);
    public final SliderSettings volume = new SliderSettings("Громкость", "Громкость звука убийства")
            .range(0f, 1f).setValue(0.35f).visible(playSound::isValue);
    public final BooleanSetting hideCorpse = new BooleanSetting("Скрывать труп", "Скрывать модель убитой цели")
            .setValue(true);
    public final MultiSelectSetting targets = new MultiSelectSetting("Цели", "Для каких целей показывать эффект")
            .value("Игроки", "Мобы").selected("Игроки", "Мобы");
    public final BooleanSetting preview = new BooleanSetting("Тест", "Один раз показать выбранный эффект перед собой")
            .setValue(false);

    public static final Set<LivingEntityRenderState> hiddenStates = Collections.newSetFromMap(new WeakHashMap<>());

    private final GroupSetting animGroup = new GroupSetting("Анимация", "Режим, размер и плотность эффекта")
            .setValue(true).settings(mode, scale, duration, density, targets);
    private final GroupSetting styleGroup = new GroupSetting("Стиль", "Палитра, яркость и предпросмотр")
            .setValue(true).settings(color, secondaryColor, brightness, playSound, volume, hideCorpse, preview);
    private final List<KillBurst> bursts = new ArrayList<>();
    private final KillTracker<LivingEntity> tracker = new KillTracker<>(64, 3200L);
    private volatile int epoch;

    public static KillEffect getInstance() {
        return Instance.get(KillEffect.class);
    }

    public KillEffect() {
        settings(animGroup, styleGroup);
    }

    @Override
    public void activate() {
        clear();
    }

    @Override
    public void deactivate() {
        clear();
    }

    public boolean shouldHide(int id) {
        if (!isState() || !hideCorpse.isValue() || mc.world == null) return false;
        var hit = tracker.get(id);
        return hit != null && hit.confirmed && mc.world.getEntityById(id) == hit.entity;
    }

    public boolean shouldHide(LivingEntityRenderState state) {
        return isState() && hideCorpse.isValue() && hiddenStates.contains(state);
    }

    private void clear() {
        epoch++;
        bursts.clear();
        tracker.clear();
        hiddenStates.clear();
        preview.setValue(false);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        clear();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!isState() || mc.world == null) return;
        if (event.getTarget() instanceof LivingEntity living) remember(living);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isState() || mc.world == null || mc.player == null) return;
        var aura = kkkkk.getInstance();
        var trigger = TriggerBot.getInstance();
        var crystal = AutoCrystal.getInstance();
        if (aura != null && aura.isState()) remember(kkkkk.target);
        if (trigger != null && trigger.isState()) remember(trigger.target);
        if (crystal != null && crystal.isState()) remember(AutoCrystal.target);
        long now = clock();
        tracker.expire(now);
        var it = tracker.entries().iterator();
        while (it.hasNext()) {
            var hit = it.next();
            LivingEntity entity = hit.entity;
            if (!hit.confirmed && (entity.isDead() || entity.getHealth() <= 0f)) checkKill(entity, now);
            if (entity.isRemoved() || mc.world.getEntityById(entity.getId()) != entity) it.remove();
        }
        bursts.removeIf(burst -> burst.progress(now) >= 1f);
        if (preview.isValue()) {
            preview.setValue(false);
            float yaw = mc.player.getYaw() * MathHelper.RADIANS_PER_DEGREE;
            Vec3d pos = mc.player.getEntityPos().add(-MathHelper.sin(yaw) * 3.2, 0, MathHelper.cos(yaw) * 3.2);
            spawn(pos, 0.6f, 1.8f, now);
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend() || event.isCancelled() || !isState()) return;
        if (!(event.getPacket() instanceof EntityStatusS2CPacket packet) || packet.getStatus() != 3) return;
        var world = mc.world;
        int stamp = epoch;
        if (world == null) return;
        mc.execute(() -> {
            if (!isState() || epoch != stamp || mc.world != world || event.isCancelled()) return;
            if (packet.getEntity(world) instanceof LivingEntity living) checkKill(living, clock());
        });
    }

    private void remember(LivingEntity entity) {
        if (entity == null || entity == mc.player || !entity.isAlive() || entity.isRemoved()) return;
        if (mc.world.getEntityById(entity.getId()) != entity || !allowed(entity)) return;
        tracker.track(entity.getId(), entity, clock());
    }

    private boolean allowed(LivingEntity entity) {
        return entity != mc.player && targets.isSelected(entity instanceof PlayerEntity ? "Игроки" : "Мобы");
    }

    private void checkKill(LivingEntity entity, long now) {
        if (!allowed(entity) || !tracker.confirm(entity.getId(), entity, now)) return;
        spawn(entity.getEntityPos(), entity.getWidth(), entity.getHeight(), now);
    }

    private void spawn(Vec3d pos, float width, float height, long now) {
        if (mc.player == null || mc.world == null || mc.player.squaredDistanceTo(pos) > MAX_DISTANCE_SQ) return;
        var hit = mc.world.raycast(new RaycastContext(pos.add(0, 0.4, 0), pos.add(0, -4, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        double ground = hit.getType() == HitResult.Type.BLOCK && !hit.isInsideBlock() && hit.getPos().y <= pos.y + 0.1
                ? hit.getPos().y + 0.025 : Double.NaN;
        if (bursts.size() >= MAX_EFFECTS) bursts.removeFirst();
        bursts.add(new KillBurst(pos, ground, width, height, now, duration.getValue(), scale.getValue(),
                density.getValue(), brightness.getValue(), mode.getSelected(), color.getColor(), secondaryColor.getColor(),
                ThreadLocalRandom.current().nextLong()));
        playKillSound(pos);
    }

    private void playKillSound(Vec3d pos) {
        if (!playSound.isValue() || volume.getValue() <= 0f) return;
        SoundEvent sound = switch (mode.getSelected()) {
            case "Молния" -> SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT;
            case "Осколки" -> SoundEvents.BLOCK_GLASS_BREAK;
            case "Взлёт" -> SoundEvents.BLOCK_BEACON_ACTIVATE;
            case "Имплозия" -> SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value();
            case "Пепел" -> SoundEvents.BLOCK_FIRE_EXTINGUISH;
            default -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
        };
        mc.world.playSoundClient(pos.x, pos.y, pos.z, sound, SoundCategory.PLAYERS, volume.getValue(), 1.15f, false);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (!isState() || mc.world == null || bursts.isEmpty()) return;
        long now = clock();
        bursts.removeIf(burst -> burst.progress(now) >= 1f);
        if (bursts.isEmpty()) return;
        var camera = mc.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        VertexConsumerProvider.Immediate provider = mc.getBufferBuilders().getEntityVertexConsumers();
        var layer = ClientPipelines.WORLD_PARTICLES_GLOW.apply(GlowSprites.GLOW);
        for (var burst : bursts) {
            if (burst.pos.squaredDistanceTo(cam) > MAX_DISTANCE_SQ) continue;
            burst.render(event.getStack().peek().getPositionMatrix(), camera.getRotation(), cam,
                    provider.getBuffer(ClientPipelines.WORLD_PARTICLES_QUADS), burst.progress(now), false);
        }
        provider.draw(ClientPipelines.WORLD_PARTICLES_QUADS);
        for (var burst : bursts) {
            if (burst.pos.squaredDistanceTo(cam) > MAX_DISTANCE_SQ) continue;
            burst.render(event.getStack().peek().getPositionMatrix(), camera.getRotation(), cam,
                    provider.getBuffer(layer), burst.progress(now), true);
        }
        provider.draw(layer);
    }

    private static long clock() {
        return System.nanoTime() / 1_000_000L;
    }
}
