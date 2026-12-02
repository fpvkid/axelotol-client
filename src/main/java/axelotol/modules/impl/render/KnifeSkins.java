package axelotol.modules.impl.render;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.KeyEvent;
import axelotol.modules.impl.cosmetics.EvoGeoModel;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.render.Render2D;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@FunctionRegister(
        name = "KnifeSkins",
        category = ModuleCategory.KNIVES,
        description = "3D-модели и анимации ножей из CS2 вместо меча в руке"
)
public class KnifeSkins extends ModuleStructure {
    private record KnifeEntry(String geo, String tex) {}

    private static final Map<String, KnifeEntry> KNIVES = new LinkedHashMap<>();
    public static final Set<String> SKIP_HAND_BONES = Set.of(
            "lefthand", "righthand", "lefthand_pos", "righthand_pos",
            "leftArm", "rightArm", "camera", "view", "idle_view", "refit_view", "iron_view"
    );

    static {
        KNIVES.put("Karambit", new KnifeEntry("karambit", "karambit"));
        KNIVES.put("Karambit Obsidian", new KnifeEntry("karambit", "karobsidian"));
        KNIVES.put("Butterfly", new KnifeEntry("butterfly", "butterfly"));
        KNIVES.put("Butterfly Emerald", new KnifeEntry("butterfly", "buemerald"));
        KNIVES.put("Butterfly Snowfall", new KnifeEntry("butterfly", "busnowfall"));
        KNIVES.put("M9 Bayonet", new KnifeEntry("m9", "m9"));
        KNIVES.put("M9 Amethyst", new KnifeEntry("m9", "m9amethyst"));
        KNIVES.put("M9 Autotronic", new KnifeEntry("m9", "m9auto"));
        KNIVES.put("M9 Emerald", new KnifeEntry("m9", "m9emerald"));
        KNIVES.put("M9 Holy", new KnifeEntry("m9", "m9holy"));
        KNIVES.put("M9 Sapphire", new KnifeEntry("m9", "m9sapphire"));
        KNIVES.put("Bayonet", new KnifeEntry("bayonet", "bayonet"));
        KNIVES.put("Bayonet Autotronic", new KnifeEntry("bayonet", "bayoauto"));
        KNIVES.put("Stiletto", new KnifeEntry("stiletto", "stiletto"));
        KNIVES.put("Stiletto Holy", new KnifeEntry("stiletto", "stilettoholy"));
        KNIVES.put("Stiletto Sapphire", new KnifeEntry("stiletto", "stilettosapphire"));
        KNIVES.put("Stiletto Tiger", new KnifeEntry("stiletto", "stilettott"));
        KNIVES.put("Talon", new KnifeEntry("talon", "talon"));
        KNIVES.put("Skeleton", new KnifeEntry("skeleton", "skeleton"));
        KNIVES.put("Tactical", new KnifeEntry("tactical", "tactical"));
        KNIVES.put("Classic", new KnifeEntry("css", "css"));
        KNIVES.put("Shadow Daggers", new KnifeEntry("push", "push"));
        KNIVES.put("Annihilator", new KnifeEntry("annihil", "annihil"));
        KNIVES.put("Null Annihilator", new KnifeEntry("null_annihil", "null_annihil"));
        KNIVES.put("Cobra Vanguard", new KnifeEntry("cobra_vanguard", "cobra_vanguard"));
        KNIVES.put("Executor", new KnifeEntry("executor", "executor"));
        KNIVES.put("Mercy", new KnifeEntry("mercy", "mercy"));
        KNIVES.put("Polaris", new KnifeEntry("polaris", "polaris"));
        KNIVES.put("Quenching", new KnifeEntry("quenching", "quenching"));
        KNIVES.put("Shadow Killer", new KnifeEntry("shadowkiller", "shadowkiller"));
        KNIVES.put("Silence FD", new KnifeEntry("silencefd", "silencefd"));
        KNIVES.put("Thief of Sea", new KnifeEntry("thieve_sea", "thieve_sea"));
        KNIVES.put("Treasure Knife", new KnifeEntry("treasure_kn", "treasure_kn"));
    }

    private final SelectSetting knife = new SelectSetting("Нож", "Модель и скин ножа CS2")
            .value(buildKnifeOptions())
            .selected("Karambit");

    private final BooleanSetting onlySwords = new BooleanSetting("Только мечи", "Заменяет только мечи (иначе любой предмет в правой руке)")
            .setValue(true);

    private final BooleanSetting playAnims = new BooleanSetting("Анимации CS2", "Анимации доставания, удара и осмотра")
            .setValue(true);

    private final BooleanSetting sounds = new BooleanSetting("Звуки", "Оригинальные звуки доставания, удара и осмотра")
            .setValue(true);

    private final BindSetting inspectKey = new BindSetting("Клавиша осмотра", "Клавиша для анимации осмотра ножа");

    private final ButtonSetting inspectBtn = new ButtonSetting("Осмотреть нож", "Запускает анимацию осмотра")
            .setButtonName("Осмотр")
            .setRunnable(this::triggerInspect);

    private final SliderSettings scale = new SliderSettings("Размер", "Масштаб модели ножа")
            .range(0.5F, 1.8F)
            .setValue(1.0F);

    private final SliderSettings posX = new SliderSettings("Сдвиг X", "Смещение по горизонтали")
            .range(-0.5F, 0.5F)
            .setValue(0.0F);

    private final SliderSettings posY = new SliderSettings("Сдвиг Y", "Смещение по вертикали")
            .range(-0.5F, 0.5F)
            .setValue(0.0F);

    private final SliderSettings posZ = new SliderSettings("Сдвиг Z", "Смещение вперёд/назад")
            .range(-0.5F, 0.5F)
            .setValue(0.0F);

    private final Map<String, EvoGeoModel> cache = new HashMap<>();

    private String activeAnim = "static_idle";
    private long animStartMs;
    private int soundIndex;
    private String soundAnimKey = "";
    private long soundAnimStartMs;
    private long lastSoundPlayMs;
    private float prevSwing;
    private int meleeVariant;
    private int lastHotbarSlot = -1;

    public KnifeSkins() {
        for (Map.Entry<String, KnifeEntry> e : KNIVES.entrySet()) {
            Identifier slotTex = Identifier.of("axelotol", "textures/evocosmetic/melee/slot/" + e.getValue().tex() + ".png");
            knife.art(e.getKey(), (x, y, w, h, a) -> {
                float sz = Math.min(w, h);
                Render2D.texture(slotTex, x + (w - sz) * 0.5f, y + (h - sz) * 0.5f, sz, sz, UiTheme.sheen(a));
            });
        }
        settings(knife, onlySwords, playAnims, sounds, inspectKey, inspectBtn, scale, posX, posY, posZ);
    }

    private static String[] buildKnifeOptions() {
        String[] opts = new String[KNIVES.size() + 1];
        opts[0] = "Нет";
        int i = 1;
        for (String name : KNIVES.keySet()) {
            opts[i++] = name;
        }
        return opts;
    }

    public static KnifeSkins getInstance() {
        return Instance.get(KnifeSkins.class);
    }

    public void triggerInspect() {
        activeAnim = "inspect";
        animStartMs = System.currentTimeMillis();
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (mc.player == null || mc.currentScreen != null) return;
        if (event.action() == 1 && inspectKey.getKey() > 0 && event.key() == inspectKey.getKey()) {
            triggerInspect();
        }
    }

    public boolean shouldReplace(Hand hand, ItemStack stack) {
        if (!isState() || stack == null || stack.isEmpty() || "Нет".equals(knife.getSelected())) {
            if (hand == Hand.MAIN_HAND) {
                lastHotbarSlot = mc != null && mc.player != null ? mc.player.getInventory().getSelectedSlot() : -1;
                activeAnim = "static_idle";
                soundAnimKey = "";
            }
            return false;
        }
        boolean ok = !onlySwords.isValue() || stack.isIn(ItemTags.SWORDS);
        if (!ok && hand == Hand.MAIN_HAND) {
            lastHotbarSlot = mc != null && mc.player != null ? mc.player.getInventory().getSelectedSlot() : -1;
            activeAnim = "static_idle";
            soundAnimKey = "";
        }
        return ok;
    }

    public void renderFirstPersonKnife(AbstractClientPlayerEntity player, Hand hand, float swingProgress,
                                       float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        EvoGeoModel model = resolveSelectedModel();
        if (model == null) return;

        long now = System.currentTimeMillis();
        if (hand == Hand.MAIN_HAND) {
            int slot = player.getInventory().getSelectedSlot();
            if (slot != lastHotbarSlot) {
                lastHotbarSlot = slot;
                if (model.hasAnimation("draw")) {
                    activeAnim = "draw";
                    animStartMs = now;
                }
            }
        }

        if (swingProgress > 0.01f && (prevSwing <= 0.01f || swingProgress < prevSwing - 0.1f)) {
            meleeVariant = (meleeVariant + 1) % 2;
            String candidate = "melee_" + (meleeVariant + 1);
            activeAnim = model.hasAnimation(candidate) ? candidate : (model.hasAnimation("melee_1") ? "melee_1" : "static_idle");
            animStartMs = now;
        }
        prevSwing = swingProgress;

        String animToPlay = "static_idle";
        float animTimeSec = (now % 100_000L) / 1000.0f;
        if (playAnims.isValue()) {
            if (!"static_idle".equals(activeAnim) && !"idle".equals(activeAnim) && model.hasAnimation(activeAnim)) {
                float speed = activeAnim.startsWith("melee_") ? 1.85f : 1.0f;
                float rawElapsed = (now - animStartMs) / 1000.0f;
                float elapsed = rawElapsed * speed;
                float len = model.getAnimationLength(activeAnim);
                if (elapsed < len) {
                    animToPlay = activeAnim;
                    animTimeSec = elapsed;
                    playAnimSounds(model, activeAnim, animStartMs, rawElapsed);
                } else {
                    activeAnim = model.hasAnimation("static_idle") ? "static_idle" : "idle";
                }
            } else if (model.hasAnimation("static_idle")) {
                animToPlay = "static_idle";
            } else if (model.hasAnimation("idle")) {
                animToPlay = "idle";
            }
        }

        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        matrices.push();
        matrices.translate(0f, equipProgress * -0.6f, 0f);
        if (arm == Arm.LEFT) {
            matrices.scale(-1f, 1f, 1f);
        }
        matrices.translate(posX.getValue(), posY.getValue(), posZ.getValue());
        float sc = scale.getValue();
        if (sc != 1.0f) {
            matrices.scale(sc, sc, sc);
        }
        model.applyFirstPersonCameraAndView(matrices, animToPlay, animTimeSec);

        RenderLayer layer = RenderLayers.entityCutout(model.getTexture());
        final String finalAnim = animToPlay;
        final float finalTime = animTimeSec;
        final boolean mirrorWinding = arm == Arm.LEFT;
        queue.submitCustom(matrices, layer, (entry, consumer) -> {
            MatrixStack local = new MatrixStack();
            local.peek().getPositionMatrix().set(entry.getPositionMatrix());
            local.peek().getNormalMatrix().set(entry.getNormalMatrix());
            model.render(local, consumer, light, finalAnim, finalTime, SKIP_HAND_BONES, mirrorWinding);
        });
        matrices.pop();
    }

    private void playAnimSounds(EvoGeoModel model, String animName, long startMs, float elapsedSec) {
        if (!sounds.isValue() || mc == null) return;
        if (startMs != soundAnimStartMs || !animName.equals(soundAnimKey)) {
            soundAnimStartMs = startMs;
            soundAnimKey = animName;
            soundIndex = 0;
        }
        var triggers = model.getSoundEffects(animName);
        long now = System.currentTimeMillis();
        while (soundIndex < triggers.size() && elapsedSec >= triggers.get(soundIndex).timeSec()) {
            String effect = triggers.get(soundIndex).effect();
            soundIndex++;
            if (effect != null && !effect.isEmpty() && now - lastSoundPlayMs >= 110L) {
                lastSoundPlayMs = now;
                axelotol.util.sounds.SoundManager.playSound(
                        SoundEvent.of(Identifier.of("axelotol", effect)), 0.75f, 1.0f);
            }
        }
    }

    public String getSelectedKnifeName() {
        return knife.getSelected();
    }

    public EvoGeoModel resolveSelectedModel() {
        String key = knife.getSelected();
        if ("Нет".equals(key)) return null;
        KnifeEntry entry = KNIVES.getOrDefault(key, KNIVES.get("Karambit"));
        return cache.computeIfAbsent(key, k -> EvoGeoModel.load(
                "/assets/axelotol/evocosmetic/melee/" + entry.geo() + ".geo.json",
                "/assets/axelotol/evocosmetic/melee/" + entry.geo() + ".anim.json",
                Identifier.of("axelotol", "textures/evocosmetic/melee/" + entry.tex() + ".png")
        ));
    }
}
