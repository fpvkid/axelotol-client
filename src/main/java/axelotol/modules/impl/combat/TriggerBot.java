package axelotol.modules.impl.combat;

import lombok.Getter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.attack.Pressing;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikeManager;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikerConstructor;
import axelotol.modules.impl.combat.kkkshkea.impl.LinearConstructor;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.impl.combat.kkkshkea.target.RaycastAngle;
import axelotol.modules.impl.combat.kkkshkea.target.TargetFinder;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.string.PlayerInteractionHelper;

@FunctionRegister(name = "TriggerBot", category = ModuleCategory.COMBAT, description = "Автоматически атакует цель под перекрестием")
public class TriggerBot extends ModuleStructure {
    public LivingEntity target;
    @Getter
    private StrikerConstructor.AttackPerpetratorConfigurable cachedConfig;

    public final SliderSettings attackRange = new SliderSettings("Дистанция удара", "Дальность атаки до цели")
            .range(1.0f, 6.0f)
            .setValue(3.0f);
    private final MultiSelectSetting targetType = new MultiSelectSetting("Цели", "Фильтр атакуемых сущностей")
            .value("Игроки", "Мобы", "Животные", "Друзья", "Стойки для брони", "Голые инвинки", "Инвизки", "Стойки")
            .selected("Игроки", "Мобы", "Животные");
    public final MultiSelectSetting attackSetting = new MultiSelectSetting("Настройки", "Параметры атаки")
            .value("Бить сквозь стены", "Не бить если ешь")
            .selected("Бить сквозь стены", "Не бить если ешь");

    @Getter
    private final BooleanSetting checkCrit = new BooleanSetting("Только криты", "Ждать падения для критического удара")
            .setValue(true);
    @Getter
    private final BooleanSetting smartCrits = new BooleanSetting("Умные криты", "Бить на земле если не прыгаешь, и ждать крит в прыжке")
            .setValue(true)
            .visible(checkCrit::isValue);
    @Getter
    private final SelectSetting resetSprintMode = new SelectSetting("Сброс спринта", "Способ сброса спринта перед критом")
            .value("Легитный", "Funtime", "Пакетный")
            .selected("Легитный");
    @Getter
    private final BooleanSetting stopMovement = new BooleanSetting("Микро-остановка", "Кратковременный отпуск W перед критом")
            .setValue(true)
            .visible(() -> !resetSprintMode.isSelected("Пакетный"));
    @Getter
    private final SelectSetting strikeRandomization = new SelectSetting("Рандомизация", "Вариативность таймингов удара")
            .value("Выключено", "Слабая", "Сильная", "Смешанная")
            .selected("Слабая");

    @Getter
    private final GroupSetting weaponGroup = new GroupSetting("Оружие и щиты", "Авто-свап булавы и пробитие щитов");
    @Getter
    private final BooleanSetting maceAttribute = new BooleanSetting("Атрибут булава", "Мгновенный свап на булаву при смэш-падении")
            .setValue(true);
    @Getter
    private final BooleanSetting shieldBreak = new BooleanSetting("Ломание щита", "Автоматически пробивать щит топором")
            .setValue(true);
    @Getter
    private final BooleanSetting smartShieldBreak = new BooleanSetting("Умное ломание щита", "Добивать булавой или оружием сразу после пробития щита")
            .setValue(true)
            .visible(shieldBreak::isValue);
    @Getter
    private final SelectSetting swapMode = new SelectSetting("Режим свапа", "Способ переключения слота")
            .value("Легитный", "Пакетный")
            .selected("Легитный")
            .visible(() -> maceAttribute.isValue() || shieldBreak.isValue());

    public TriggerBot() {
        super();
        weaponGroup.settings(maceAttribute, shieldBreak, smartShieldBreak, swapMode);
        settings(attackRange, targetType, attackSetting, checkCrit, smartCrits, resetSprintMode, stopMovement, strikeRandomization, weaponGroup);
    }

    public static TriggerBot getInstance() {
        return Instance.get(TriggerBot.class);
    }

    public float getCritCooldownProgressMin() {
        return checkCrit.isValue() ? Pressing.CRIT_CHARGE_FLOOR : 0f;
    }

    @Override
    public void deactivate() {
        resetState();
        super.deactivate();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        resetState();
    }

    private void resetState() {
        target = null;
        cachedConfig = null;
    }

    private boolean isAuraControlling() {
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive();
    }

    public float effectiveReach() {
        float reach = attackRange.getValue();
        if (mc.player != null) reach = Math.min(reach, (float) mc.player.getEntityInteractionRange());
        return reach;
    }
    private LivingEntity updateTarget() {
        if (mc.world == null || mc.player == null) return null;
        TargetFinder.EntityFilter filter = new TargetFinder.EntityFilter(targetType.getSelected());
        float range = effectiveReach();
        boolean throughWalls = attackSetting.isSelected("Бить сквозь стены");

        return findCameraAlignedTarget(range, filter, throughWalls);
    }

    private LivingEntity findCameraAlignedTarget(float range, TargetFinder.EntityFilter filter, boolean throughWalls) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = AngleConnection.INSTANCE.getRotation().toVector();
        Vec3d rayEnd = eye.add(look.multiply(range));
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        Box search = mc.player.getBoundingBox().expand(range + 0.5);

        for (Entity entity : mc.world.getOtherEntities(mc.player, search,
                e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator() && living.canHit() && filter.isValid(living))) {
            LivingEntity living = (LivingEntity) entity;
            Box box = living.getBoundingBox();
            Vec3d hitPos = box.contains(eye) ? eye : box.raycast(eye, rayEnd).orElse(null);
            if (hitPos == null || !throughWalls && !canSeePoint(hitPos)) continue;
            double score = eye.squaredDistanceTo(hitPos);
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    public boolean canHit(LivingEntity entity) {
        if (mc.player == null || mc.world == null || entity == null || !entity.isAlive()
                || mc.world.getEntityById(entity.getId()) != entity) return false;
        Vec3d eye = mc.player.getEyePos();
        float range = effectiveReach();
        Angle angle = AngleConnection.INSTANCE.getCurrentAngle();
        if (angle == null) angle = MathAngle.cameraAngle();
        Box box = entity.getBoundingBox();
        Vec3d hit = box.contains(eye) ? eye : box.raycast(eye, eye.add(angle.toVector().multiply(range))).orElse(null);
        return hit != null && (attackSetting.isSelected("Бить сквозь стены") || canSeePoint(hit));
    }

    private boolean canSeePoint(Vec3d targetPoint) {
        BlockHitResult blockHit = RaycastAngle.raycastBlocking(mc.player.getEyePos(), targetPoint, mc.player);
        return blockHit == null || blockHit.getType() == HitResult.Type.MISS;
    }

    private double eyeDistanceToEntity(LivingEntity entity) {
        return boxDistance(entity.getBoundingBox(), mc.player.getEyePos());
    }

    private static double boxDistance(Box box, Vec3d point) {
        double dx = Math.max(0.0, Math.max(box.minX - point.x, point.x - box.maxX));
        double dy = Math.max(0.0, Math.max(box.minY - point.y, point.y - box.maxY));
        double dz = Math.max(0.0, Math.max(box.minZ - point.z, point.z - box.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
    public void pulse() {
        if (!isState() || PlayerInteractionHelper.nullCheck() || mc.currentScreen != null
                || isAuraControlling() || CombatLock.shouldPauseMelee()) {
            target = null;
            cachedConfig = null;
            return;
        }
        if (attackSetting.isSelected("Не бить если ешь") && InventoryUtils.eating()) {
            target = null;
            cachedConfig = null;
            return;
        }
        target = updateTarget();
        if (target == null || !target.isAlive()) {
            cachedConfig = null;
            return;
        }
        cachedConfig = buildConfig(target);
        AxelotolClient.getInstance().getCore().getAttackPerpetrator().performTriggerAttack(cachedConfig, this);
    }
    public StrikerConstructor.AttackPerpetratorConfigurable getConfig() {
        if (cachedConfig != null && cachedConfig.getTarget() == target && target != null) {
            return cachedConfig;
        }
        return buildConfig(target);
    }

    private StrikerConstructor.AttackPerpetratorConfigurable buildConfig(LivingEntity currentTarget) {
        float baseRange = effectiveReach();
        Angle camAngle = AngleConnection.INSTANCE.getRotation();
        if (currentTarget == null || mc.player == null) {
            return new StrikerConstructor.AttackPerpetratorConfigurable(
                    null, camAngle, baseRange, attackSetting.getSelected(), null, null);
        }

        return new StrikerConstructor.AttackPerpetratorConfigurable(
                currentTarget,
                camAngle,
                baseRange,
                attackSetting.getSelected(),
                null,
                currentTarget.getBoundingBox()
        );
    }

    public RotateConstructor getSmoothMode() {
        return LinearConstructor.INSTANCE;
    }
    public boolean isOnlyCrits() {
        return checkCrit.isValue();
    }

    public boolean isSmartCrits() {
        return checkCrit.isValue() && smartCrits.isValue();
    }

    public String getStrikeRandomizationMode() {
        return strikeRandomization.getSelected();
    }

    private LivingEntity findApproachTarget(float range, TargetFinder.EntityFilter filter, boolean throughWalls) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = MathAngle.cameraAngle().toVector();
        if (target != null && target.isAlive() && filter.isValid(target) && eyeDistanceToEntity(target) <= range + 0.6f) {
            Vec3d toCenter = target.getBoundingBox().getCenter().subtract(eye);
            if (toCenter.lengthSquared() < 1.0E-6 || look.dotProduct(toCenter.normalize()) > 0.65) return target;
        }
        LivingEntity best = null;
        double bestDot = 0.65;
        Box search = mc.player.getBoundingBox().expand(range + 0.8);
        for (Entity entity : mc.world.getOtherEntities(mc.player, search,
                e -> e instanceof LivingEntity living && living.isAlive() && filter.isValid(living))) {
            LivingEntity living = (LivingEntity) entity;
            if (eyeDistanceToEntity(living) > range + 0.5f) continue;
            Vec3d toCenter = living.getBoundingBox().getCenter().subtract(eye);
            if (toCenter.lengthSquared() < 1.0E-6) return living;
            double dot = look.dotProduct(toCenter.normalize());
            if (dot > bestDot && (throughWalls || canSeePoint(living.getBoundingBox().getCenter()))) {
                bestDot = dot;
                best = living;
            }
        }
        return best;
    }

    @EventHandler(Priority.LOW)
    public void onInput(InputEvent event) {
        if (mc.player == null || mc.world == null || !isState() || mc.currentScreen != null || isAuraControlling()) return;
        StrikeManager attackHandler = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        if (attackSetting.isSelected("Не бить если ешь") && InventoryUtils.eating()) {
            if (attackHandler.shouldBlockSprintInput()) {
                attackHandler.handleSprintPreparationInput(event, false, false);
            }
            return;
        }

        LivingEntity t = updateTarget();
        if (t == null) {
            TargetFinder.EntityFilter filter = new TargetFinder.EntityFilter(targetType.getSelected());
            t = findApproachTarget(effectiveReach(), filter, attackSetting.isSelected("Бить сквозь стены"));
        }
        if (t == null || !t.isAlive()) {
            if (attackHandler.shouldBlockSprintInput()) {
                attackHandler.handleSprintPreparationInput(event, false, false);
            }
            return;
        }

        StrikerConstructor.AttackPerpetratorConfigurable inputConfig = (cachedConfig != null && cachedConfig.getTarget() == t)
                ? cachedConfig
                : buildConfig(t);
        boolean shouldReset = attackHandler.shouldResetSprintingForTrigger(inputConfig, this);
        attackHandler.handleSprintPreparationInput(event, shouldReset, stopMovement.isValue());
    }
}
