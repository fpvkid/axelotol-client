package axelotol.modules.impl.render;

import net.minecraft.block.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.impl.render.opt.CullEngine;
import axelotol.modules.impl.render.opt.OptConfig;
import axelotol.modules.impl.render.opt.ParticleBudget;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.Instance;
import axelotol.util.config.impl.client.ClientConfig;

@FunctionRegister(name = "Optimizer", category = ModuleCategory.RENDER, description = "Движковая оптимизация рендера, окклюзии и тиков")
public class Optimizer extends ModuleStructure {
    public static volatile boolean removeVegetation;
    public static volatile boolean removeDamage;
    public static volatile boolean removeArmorStands;
    private static final byte[] VEG_CACHE = new byte[4096];

    public final SelectSetting mode = new SelectSetting("Режим", "Агрессивность движковой оптимизации")
            .value("Баланс", "Максимум", "Киберспорт")
            .selected("Баланс");
    public final MultiSelectSetting engine = new MultiSelectSetting("Движок", "Глубокие оптимизации рендера и тиков")
            .value("Окклюзия стен", "Умная листва", "LOD сущностей", "Бюджет частиц", "Тики и атласы", "Фон 15 FPS")
            .selected("Окклюзия стен", "Умная листва", "LOD сущностей", "Бюджет частиц", "Тики и атласы", "Фон 15 FPS");
    public final MultiSelectSetting remove = new MultiSelectSetting("Убрать", "Дополнительное отключение геометрии")
            .value("Растительность", "Стойки для брони", "Ломание блоков");
    public final BooleanSetting guiBlur = new BooleanSetting("Размытие в меню", "Матовое стекло под окном GUI и главным меню");
    public final BooleanSetting hudBlur = new BooleanSetting("Размытие HUD", "Стекло под плашками HUD. Выключи для прироста FPS");
    public final BooleanSetting shadows = new BooleanSetting("Мягкие тени", "Тени под окнами, плашками и клавишами");
    public final BooleanSetting reducedMotion = new BooleanSetting("Меньше движения", "Спокойные переходы и неподвижный фон меню");

    public Optimizer() {
        super();
        ClientConfig cfg = ClientConfig.getInstance();
        guiBlur.setValue(cfg.isGuiBlur()).onChange(() -> {
            if (cfg.isGuiBlur() != guiBlur.isValue()) cfg.setGuiBlur(guiBlur.isValue());
        });
        hudBlur.setValue(cfg.isHudBlur()).onChange(() -> {
            if (cfg.isHudBlur() != hudBlur.isValue()) cfg.setHudBlur(hudBlur.isValue());
        });
        shadows.setValue(cfg.isShadows()).onChange(() -> {
            if (cfg.isShadows() != shadows.isValue()) cfg.setShadows(shadows.isValue());
        });
        reducedMotion.setValue(cfg.isReducedMotion()).onChange(() -> {
            if (cfg.isReducedMotion() != reducedMotion.isValue()) cfg.setReducedMotion(reducedMotion.isValue());
        });
        mode.onChange(() -> onTopologyChange());
        engine.onChange(() -> onTopologyChange());
        remove.onChange(() -> onTopologyChange());
        settings(mode, engine, remove, guiBlur, hudBlur, shadows, reducedMotion);
        syncFlags();
    }

    public static Optimizer getInstance() {
        return Instance.get(Optimizer.class);
    }

    private void onTopologyChange() {
        boolean prevVeg = removeVegetation;
        boolean prevLeaves = OptConfig.smartLeaves;
        syncFlags();
        CullEngine.clear();
        if (isState() && (prevVeg != removeVegetation || prevLeaves != OptConfig.smartLeaves)) {
            reloadChunks();
        }
    }

    public static void syncFlags() {
        Optimizer mod = getInstance();
        boolean active = mod != null && mod.isState();
        int lvl = 0;
        if (mod != null) {
            lvl = switch (mod.mode.getSelected()) {
                case "Максимум" -> 1;
                case "Киберспорт" -> 2;
                default -> 0;
            };
        }
        boolean wall = mod != null && mod.engine.isSelected("Окклюзия стен");
        boolean leaves = mod != null && mod.engine.isSelected("Умная листва");
        boolean lod = mod != null && mod.engine.isSelected("LOD сущностей");
        boolean particles = mod != null && mod.engine.isSelected("Бюджет частиц");
        boolean ticks = mod != null && mod.engine.isSelected("Тики и атласы");
        boolean bgCap = mod != null && mod.engine.isSelected("Фон 15 FPS");
        boolean veg = mod != null && mod.remove.isSelected("Растительность");
        boolean stands = mod != null && mod.remove.isSelected("Стойки для брони");
        boolean dmg = mod != null && mod.remove.isSelected("Ломание блоков");
        OptConfig.apply(active, lvl, wall, leaves, lod, particles, ticks, bgCap, veg, stands, dmg);
        removeVegetation = OptConfig.stripVeg;
        removeDamage = OptConfig.stripDamage;
        removeArmorStands = OptConfig.stripArmorStands;
    }

    public static boolean on(String element) {
        return switch (element) {
            case "Растительность" -> removeVegetation;
            case "Ломание блоков" -> removeDamage;
            case "Стойки для брони" -> removeArmorStands;
            default -> {
                Optimizer mod = getInstance();
                yield mod != null && mod.isState() && (mod.remove.isSelected(element) || mod.engine.isSelected(element));
            }
        };
    }

    public static boolean isVegetation(BlockState state) {
        if (state == null) return false;
        Block b = state.getBlock();
        int id = Registries.BLOCK.getRawId(b);
        if (id >= 0 && id < VEG_CACHE.length) {
            byte cached = VEG_CACHE[id];
            if (cached != 0) return cached == 1;
            boolean veg = checkVegetation(state, b);
            VEG_CACHE[id] = (byte) (veg ? 1 : 2);
            return veg;
        }
        return checkVegetation(state, b);
    }

    private static boolean checkVegetation(BlockState state, Block b) {
        return b instanceof PlantBlock
                || b instanceof AbstractPlantPartBlock
                || b instanceof LeavesBlock
                || b instanceof VineBlock
                || b instanceof MultifaceGrowthBlock
                || b instanceof SugarCaneBlock
                || b instanceof CactusBlock
                || b instanceof BambooBlock
                || b instanceof BambooShootBlock
                || b instanceof HangingRootsBlock
                || b instanceof BigDripleafBlock
                || b instanceof BigDripleafStemBlock
                || b instanceof SporeBlossomBlock
                || b instanceof HangingMossBlock
                || b instanceof PaleMossCarpetBlock
                || b == Blocks.MOSS_CARPET
                || state.isIn(BlockTags.FLOWERS)
                || state.isIn(BlockTags.CROPS)
                || state.isIn(BlockTags.LEAVES)
                || state.isIn(BlockTags.SAPLINGS);
    }

    private void reloadChunks() {
        if (mc.worldRenderer == null || mc.world == null) return;
        mc.execute(() -> {
            if (mc.worldRenderer != null) mc.worldRenderer.reload();
            try {
                var vk = net.vulkanmod.render.chunk.WorldRenderer.getInstance();
                if (vk != null) vk.allChanged();
            } catch (Throwable ignored) {}
        });
    }

    public void sync() {
        ClientConfig cfg = ClientConfig.getInstance();
        guiBlur.setValue(cfg.isGuiBlur());
        hudBlur.setValue(cfg.isHudBlur());
        shadows.setValue(cfg.isShadows());
        reducedMotion.setValue(cfg.isReducedMotion());
        syncFlags();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        CullEngine.clear();
        ParticleBudget.reset();
    }

    @Override
    public void activate() {
        super.activate();
        boolean needMesh = OptConfig.stripVeg || OptConfig.smartLeaves;
        syncFlags();
        CullEngine.clear();
        if (needMesh || removeVegetation || OptConfig.smartLeaves) reloadChunks();
    }

    @Override
    public void deactivate() {
        boolean needMesh = removeVegetation || OptConfig.smartLeaves;
        super.deactivate();
        syncFlags();
        CullEngine.clear();
        ParticleBudget.reset();
        if (needMesh) reloadChunks();
    }
}
