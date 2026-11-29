package axelotol.modules.impl.render;

import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.AbstractWindChargeEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.thrown.EggEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.lang.LangDict;
import axelotol.util.lang.Language;
import axelotol.util.math.Projection;
import axelotol.util.render.GlowSprites;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Fonts;
import axelotol.util.repository.friend.FriendUtils;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "TrajectoryPredict", category = ModuleCategory.RENDER, description = "Предсказывает путь пёрл, стрел, трезубцев и летящих предметов")
public class TrajectoryPredictor extends ModuleStructure {
    final MultiSelectSetting entities = new MultiSelectSetting("Объекты", "Для каких сущностей строить путь")
            .value("Пёрлы", "Стрелы", "Трезубцы", "Заряд ветра", "Зелья", "Снежки", "Предметы")
            .selected("Пёрлы", "Стрелы", "Трезубцы", "Заряд ветра", "Зелья", "Снежки", "Предметы");
    final BooleanSetting aimPrediction = new BooleanSetting("Прицеливание", "Показывать траекторию при замахе или натяжении")
            .setValue(true);
    final MultiSelectSetting aimTargets = new MultiSelectSetting("Игроки", "Для кого строить траекторию прицеливания")
            .value("Свои", "Друзья", "Чужие")
            .selected("Свои", "Друзья", "Чужие")
            .visible(aimPrediction::isValue);
    final ColorSetting startColor = new ColorSetting("Начало", "Цвет траектории рядом с объектом")
            .value(0xFF74E5FF);
    final ColorSetting endColor = new ColorSetting("Конец", "Цвет предполагаемого места падения")
            .value(0xFFFF6DAA);
    final BooleanSetting showOwner = new BooleanSetting("Владелец", "Показывать, кто бросил снаряд")
            .setValue(false);

    final Int2LongMap spawnTimes = new Int2LongOpenHashMap();
    final Int2ObjectMap<Tag> tags = new Int2ObjectOpenHashMap<>();
    final List<Vec3d> path = new ArrayList<>();
    final List<Entity> candidates = new ArrayList<>();
    final List<Entity> itemCandidates = new ArrayList<>();
    final Int2ObjectMap<Prediction> predictions = new Int2ObjectOpenHashMap<>();
    final Prediction aimPath = new Prediction();
    ClientWorld cachedWorld;
    PlayerEntity cachedPlayer;
    int cachedAge = -1;
    boolean cachedItems;

    static final int PREDICTION_TICKS = 200;
    static final float DEG_TO_RAD = 0.017453292F;
    static final float[] MULTISHOT_YAW_OFFSETS = {-10.0F, 0.0F, 10.0F};
    static final float[] SINGLE_YAW_OFFSET = {0.0F};

    static final String DIVIDER = " | ";
    static final float TAG_SIZE = 5.5F;
    float dividerWidth = -1.0F;
    float lineHeight;
    float ownerHeight;
    long lastPurge;

    static final Physics PEARL = new Physics(0.03, 0.99, 0.8, false);
    static final Physics TRIDENT = new Physics(0.05, 0.99, 0.99, false);
    static final Physics ARROW = new Physics(0.05, 0.99, 0.6, false);
    static final Physics WIND_CHARGE = new Physics(0.0, 1.0, 0.8, false);
    static final Physics FIREWORK = new Physics(0.0, 1.0, 1.0, false);
    static final Physics POTION = new Physics(0.05, 0.99, 0.8, false);
    static final Physics SNOWBALL = new Physics(0.03, 0.99, 0.8, false);
    static final Physics ITEM = new Physics(0.04, 0.98, 0.99, true);

    static final Vector3f AXIS = new Vector3f();

    double[] rel = new double[0];
    double[] mainSide = new double[0];
    double[] glowSide = new double[0];
    double[] travelled = new double[0];
    int[] tints = new int[0];

    int frameStart, frameEnd;
    int entitiesRevision = -1;
    boolean pearlsOn, arrowsOn, tridentsOn, windChargesOn, potionsOn, snowballsOn, itemsOn;

    @SuppressWarnings("unused")
    public static TrajectoryPredictor getInstance() {
        return Instance.get(TrajectoryPredictor.class);
    }

    public TrajectoryPredictor() {
        super();
        GroupSetting simulation = new GroupSetting("Симуляция", "Объекты и траектории игроков")
                .setValue(true)
                .settings(entities, aimPrediction, aimTargets);
        GroupSetting appearance = new GroupSetting("Вид", "Цвета следа и подписи")
                .setValue(true)
                .settings(startColor, endColor, showOwner);
        settings(simulation, appearance);
    }

    @SuppressWarnings("unused")
    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (event == null) return;
        clear();
    }

    @Override
    public void deactivate() {
        clear();
    }

    private void clear() {
        spawnTimes.clear();
        tags.clear();
        candidates.clear();
        itemCandidates.clear();
        predictions.clear();
        path.clear();
        aimPath.reset(Vec3d.ZERO, Vec3d.ZERO, null, null, null);
        cachedWorld = null;
        cachedPlayer = null;
        cachedAge = -1;
    }

    @SuppressWarnings("unused")
    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) return;
        VertexConsumerProvider.Immediate provider = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer consumer = GlowSprites.consumer(provider);
        var camera = mc.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        Quaternionf camRot = camera.getRotation();
        frameStart = startColor.getColor();
        frameEnd = endColor.getColor();
        refreshEntities();
        Matrix4f matrix = event.getStack().peek().getPositionMatrix();
        float tickDelta = event.getPartialTicks();
        int rendered = 0;

        collect(itemsOn);
        for (Entity entity : candidates) {
            Physics physics = physics(entity);
            if (physics == null || entity.isRemoved() || isStill(entity)) continue;
            renderEntityPrediction(matrix, consumer, cam, camRot, entity, physics, tickDelta);
            if (++rendered >= 48) break;
        }

        if (aimPrediction.isValue()) {
            boolean allowSelf = aimTargets.isSelected("Свои");
            boolean allowFriends = aimTargets.isSelected("Друзья");
            boolean allowOthers = aimTargets.isSelected("Чужие");

            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == null || !player.isAlive()) continue;
                boolean isSelf = (player == mc.player);
                boolean isFriend = !isSelf && FriendUtils.isFriend(player);
                if (isSelf && !allowSelf) continue;
                if (isFriend && !allowFriends) continue;
                if (!isSelf && !isFriend && !allowOthers) continue;

                int shots = renderPlayerAim(matrix, consumer, cam, camRot, player, tickDelta);
                if (shots > 0) {
                    rendered += shots;
                    if (rendered >= 48) break;
                }
            }
        }

        if (rendered > 0) provider.draw();
    }

    @SuppressWarnings("unused")
    @EventHandler
    public void onDraw(DrawEvent event) {
        ClientWorld world = mc.world;
        if (world == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        frameStart = startColor.getColor();
        frameEnd = endColor.getColor();
        refreshEntities();
        if (now - lastPurge >= 2000L) {
            lastPurge = now;
            if (!spawnTimes.isEmpty()) {
                spawnTimes.int2LongEntrySet().removeIf(entry -> (now - entry.getLongValue()) > 30000L
                        || world.getEntityById(entry.getIntKey()) == null);
            }
            if (!tags.isEmpty()) tags.keySet().removeIf(id -> world.getEntityById(id) == null);
        }
        if (dividerWidth < 0.0F) {
            dividerWidth = Fonts.MEDIUM.getWidth(DIVIDER, TAG_SIZE);
            lineHeight = Fonts.MEDIUM.getHeight(TAG_SIZE);
            ownerHeight = Fonts.MEDIUM.getHeight(TAG_SIZE * 0.92F);
        }
        collect(itemsOn);
        float tickDelta = event.getPartialTicks();
        for (Entity entity : candidates) {
            if (entity instanceof ItemEntity || entity.isRemoved() || physics(entity) == null || isStill(entity)) continue;
            long spawned = spawnTimes.putIfAbsent(entity.getId(), now);
            float elapsed = (now - (spawned == spawnTimes.defaultReturnValue() ? now : spawned)) / 1000.0F;
            drawProjectileTag(entity, elapsed, tickDelta);
        }
    }

    private boolean isStill(Entity entity) {
        Vec3d velocity = entity.getVelocity();
        if (entity instanceof ItemEntity item) {
            double horizSq = velocity.x * velocity.x + velocity.z * velocity.z;
            return item.isOnGround() || horizSq < 0.002 || velocity.lengthSquared() < 0.02;
        }
        if (entity.isOnGround() || velocity.lengthSquared() < 0.0012) return true;
        return entity.age > 1 && entity.squaredDistanceTo(entity.lastX, entity.lastY, entity.lastZ) <= 1.0E-5;
    }

    private void collect(boolean items) {
        ClientWorld world = mc.world;
        PlayerEntity player = mc.player;
        if (world == null || player == null) return;
        if (cachedWorld == world && cachedPlayer == player && cachedAge == player.age && cachedItems == items) return;
        if (cachedWorld != world || cachedPlayer != player) clear();
        cachedWorld = world;
        cachedPlayer = player;
        cachedAge = player.age;
        cachedItems = items;
        candidates.clear();
        itemCandidates.clear();
        predictions.clear();
        double px = player.getX(), py = player.getY(), pz = player.getZ();
        double reach = 512.0;
        Box box = new Box(px - reach, py - reach, pz - reach, px + reach, py + reach, pz + reach);
        for (Entity entity : world.getEntities()) {
            if (!(entity instanceof ProjectileEntity) && !(items && entity instanceof ItemEntity)) continue;
            if (entity.isRemoved() || !box.intersects(entity.getBoundingBox())) continue;
            if (entity instanceof ItemEntity) itemCandidates.add(entity);
            else candidates.add(entity);
        }
        candidates.addAll(itemCandidates);
        itemCandidates.clear();
    }

    private void drawProjectileTag(Entity entity, float elapsed, float tickDelta) {
        Vec3d screen = Projection.worldSpaceToScreenSpace(lerpPos(entity, tickDelta, entity.getHeight() * 0.5));
        if (screen.z <= 0.0 || screen.z >= 1.0) return;

        Language currentLang = Language.active();
        Tag label = tags.get(entity.getId());
        if (label == null || label.language != currentLang) {
            if (label == null) label = new Tag();
            label.language = currentLang;
            label.name = projectileName(entity);
            label.nameWidth = Fonts.MEDIUM.getWidth(label.name, TAG_SIZE);
            label.tenths = -1;
            label.owner = null;
            tags.put(entity.getId(), label);
        }
        int tenths = Math.round(elapsed * 10.0F);
        if (tenths != label.tenths) {
            label.tenths = tenths;
            label.time = (tenths / 10) + "." + (tenths % 10) + LangDict.tr("с");
            label.timeWidth = Fonts.MEDIUM.getWidth(label.time, TAG_SIZE);
        }

        float totalWidth = label.nameWidth + dividerWidth + label.timeWidth;
        float x = (float) screen.x - (totalWidth * 0.5F);
        float y = (float) screen.y - (lineHeight * 0.5F);
        float progress = Math.min(1.0F, elapsed / 5.0F);
        int color = ColorUtil.lerpColor(frameStart, frameEnd, progress);
        Render2D.rect(x - 4.0F, y - 1.25F, totalWidth + 8.0F, lineHeight + 2.5F, 0xD00A0A0C, 2.0F);
        Render2D.outline(x - 4.0F, y - 1.25F, totalWidth + 8.0F, lineHeight + 2.5F, 0.5F, 0x15FFFFFF, 2.0F);
        Fonts.MEDIUM.draw(label.name, x, y, TAG_SIZE, 0xFFE0E0E0);
        Fonts.MEDIUM.draw(DIVIDER, x + label.nameWidth, y, TAG_SIZE, 0x55FFFFFF);
        Fonts.MEDIUM.draw(label.time, x + label.nameWidth + dividerWidth, y, TAG_SIZE, color);

        if (!showOwner.isValue()) return;
        if (label.owner == null) {
            label.owner = resolveOwner(entity);
            if (label.owner == null) return;
            label.ownerWidth = Fonts.MEDIUM.getWidth(label.owner, TAG_SIZE * 0.92F);
        }
        float ownerX = (float) screen.x - (label.ownerWidth * 0.5F);
        float ownerY = y - ownerHeight - 3.5F;
        Render2D.rect(ownerX - 3.0F, ownerY - 1.0F, label.ownerWidth + 6.0F, ownerHeight + 2.0F, 0xC0080809, 2.0F);
        Render2D.outline(ownerX - 3.0F, ownerY - 1.0F, label.ownerWidth + 6.0F, ownerHeight + 2.0F, 0.5F, 0x14FFFFFF, 2.0F);
        Fonts.MEDIUM.draw(label.owner, ownerX, ownerY, TAG_SIZE * 0.92F, frameStart);
    }

    private static final class Tag {
        Language language;
        String name;
        float nameWidth;
        String time = "";
        float timeWidth;
        int tenths = -1;
        String owner;
        float ownerWidth;
    }

    private String resolveOwner(Entity entity) {
        if (!(entity instanceof ProjectileEntity projectile)) return null;
        Entity owner = projectile.getOwner();
        if (owner == null) return null;
        if (owner == mc.player) return LangDict.tr("Твой");
        return owner.getName().getString();
    }

    private String projectileName(Entity entity) {
        if (entity instanceof EnderPearlEntity) return LangDict.tr("Эндер-пёрл");
        if (entity instanceof TridentEntity) return LangDict.tr("Трезубец");
        if (entity instanceof PersistentProjectileEntity) return LangDict.tr("Стрела");
        if (entity instanceof AbstractWindChargeEntity) return LangDict.tr("Заряд ветра");
        if (entity instanceof PotionEntity) return LangDict.tr("Зелье");
        if (entity instanceof SnowballEntity) return LangDict.tr("Снежок");
        if (entity instanceof EggEntity) return LangDict.tr("Яйцо");
        if (entity instanceof ItemEntity item) return item.getStack().getName().getString();
        return LangDict.tr("Снаряд");
    }

    private void renderEntityPrediction(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                                        Entity entity, Physics physics, float tickDelta) {
        Vec3d visualStart = lerpPos(entity, tickDelta, 0.0);
        Vec3d currentPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
        Entity ignore = entity instanceof ProjectileEntity proj && proj.getOwner() != null ? proj.getOwner() : entity;
        Vec3d velocity = entity.getVelocity();
        Prediction prediction = predictions.get(entity.getId());
        if (prediction == null) {
            prediction = new Prediction();
            predictions.put(entity.getId(), prediction);
        }
        if (!prediction.matches(currentPos, velocity, physics, entity, ignore)) {
            simulate(prediction, currentPos, velocity, physics, entity, ignore);
        }
        drawPrediction(matrix, consumer, cam, camRot, visualStart, prediction);
    }

    private void simulateAndDraw(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                                 Vec3d visualStart, Vec3d position, Vec3d velocity, Physics physics,
                                 Entity contextEntity, Entity ignoreEntity) {
        simulate(aimPath, position, velocity, physics, contextEntity, ignoreEntity);
        drawPrediction(matrix, consumer, cam, camRot, visualStart, aimPath);
    }

    private void drawPrediction(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                                Vec3d visualStart, Prediction prediction) {
        path.clear();
        if (visualStart.squaredDistanceTo(prediction.origin) > 1.0E-6) {
            path.add(visualStart);
            BlockHitResult preHit = mc.world.raycast(new RaycastContext(
                    visualStart, prediction.origin, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, prediction.context));
            if (preHit.getType() != HitResult.Type.MISS) {
                path.add(preHit.getPos());
                drawTrail(matrix, consumer, cam, camRot);
                drawImpact(matrix, consumer, cam, preHit.getPos(), Vec3d.of(preHit.getSide().getVector()));
                return;
            }
        }
        path.addAll(prediction.points);
        drawTrail(matrix, consumer, cam, camRot);
        if (prediction.impact != null) drawImpact(matrix, consumer, cam, prediction.impact, prediction.normal);
    }

    private void simulate(Prediction prediction, Vec3d position, Vec3d velocity, Physics physics,
                          Entity contextEntity, Entity ignoreEntity) {
        ClientWorld world = mc.world;
        prediction.reset(position, velocity, physics, contextEntity, ignoreEntity);
        BlockPos.Mutable blockPos = new BlockPos.Mutable();
        for (int step = 0; step < PREDICTION_TICKS; step++) {
            if (physics.gravityBeforeMove) {
                velocity = velocity.subtract(0.0, physics.gravity, 0.0);
            }
            Vec3d next = position.add(velocity);
            BlockHitResult blockHit = world.raycast(new RaycastContext(
                    position, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, contextEntity
            ));
            boolean collided = blockHit.getType() != HitResult.Type.MISS;
            if (collided) {
                next = blockHit.getPos();
                prediction.normal = Vec3d.of(blockHit.getSide().getVector());
            }

            Hit entityHit = findEntityHit(world, position, next, contextEntity, ignoreEntity);
            if (entityHit != null) {
                next = entityHit.pos;
                prediction.normal = entityHit.normal;
                collided = true;
            }

            prediction.points.add(next);
            position = next;

            if (collided) {
                prediction.impact = next;
                break;
            }

            blockPos.set(position.x, position.y, position.z);
            boolean inWater = world.getFluidState(blockPos).isIn(FluidTags.WATER);
            double drag = inWater ? physics.waterDrag : physics.drag;
            velocity = velocity.multiply(drag);
            if (!physics.gravityBeforeMove) {
                velocity = velocity.subtract(0.0, physics.gravity, 0.0);
            }
            if (velocity.lengthSquared() < 1.0E-7) break;
        }
    }

    static final class Prediction {
        final List<Vec3d> points = new ArrayList<>();
        Vec3d origin;
        Vec3d velocity;
        Physics physics;
        Entity context;
        Entity ignore;
        Vec3d impact;
        Vec3d normal = Vec3d.ZERO;

        void reset(Vec3d position, Vec3d motion, Physics model, Entity source, Entity owner) {
            origin = position;
            velocity = motion;
            physics = model;
            context = source;
            ignore = owner;
            impact = null;
            normal = Vec3d.ZERO;
            points.clear();
            points.add(position);
        }

        boolean matches(Vec3d position, Vec3d motion, Physics model, Entity source, Entity owner) {
            return position.equals(origin) && motion.equals(velocity) && physics == model && context == source && ignore == owner;
        }
    }

    private Hit findEntityHit(ClientWorld world, Vec3d start, Vec3d end, Entity context, Entity ignore) {
        Box searchBox = new Box(start, end).expand(0.5);
        Entity vehicle = ignore != null ? ignore.getRootVehicle() : null;
        List<Entity> others = world.getOtherEntities(context, searchBox, e ->
                e != ignore && e != vehicle && e.isAlive() && !e.isSpectator() && e.canHit());
        if (others.isEmpty()) return null;

        double bestDistSq = start.squaredDistanceTo(end);
        Vec3d bestPos = null;
        Box bestBox = null;

        for (Entity target : others) {
            Box box = target.getBoundingBox().expand(0.3);
            if (box.contains(start)) {
                Vec3d dir = start.subtract(end);
                return new Hit(start, dir.lengthSquared() > 1.0E-6 ? dir.normalize() : new Vec3d(0, 1, 0));
            }
            Optional<Vec3d> clip = box.raycast(start, end);
            if (clip.isEmpty()) continue;
            Vec3d hitPos = clip.get();
            double distSq = start.squaredDistanceTo(hitPos);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                bestPos = hitPos;
                bestBox = box;
            }
        }

        if (bestPos == null) return null;
        return new Hit(bestPos, boxNormal(bestPos, bestBox));
    }

    private Vec3d boxNormal(Vec3d pos, Box box) {
        double dxMin = Math.abs(pos.x - box.minX), dxMax = Math.abs(pos.x - box.maxX);
        double dyMin = Math.abs(pos.y - box.minY), dyMax = Math.abs(pos.y - box.maxY);
        double dzMin = Math.abs(pos.z - box.minZ), dzMax = Math.abs(pos.z - box.maxZ);
        double min = Math.min(Math.min(dxMin, dxMax), Math.min(Math.min(dyMin, dyMax), Math.min(dzMin, dzMax)));
        if (min == dxMin) return new Vec3d(-1, 0, 0);
        if (min == dxMax) return new Vec3d(1, 0, 0);
        if (min == dyMin) return new Vec3d(0, -1, 0);
        if (min == dyMax) return new Vec3d(0, 1, 0);
        if (min == dzMin) return new Vec3d(0, 0, -1);
        return new Vec3d(0, 0, 1);
    }

    private int renderPlayerAim(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                                PlayerEntity player, float tickDelta) {
        boolean self = (player == mc.player);
        if (player.isUsingItem()) {
            ItemStack active = player.getActiveItem();
            if (active.isOf(Items.BOW) && arrowsOn) {
                float useTime = (float) player.getItemUseTime() + (self ? tickDelta : 0.0F);
                float pull = BowItem.getPullProgress((int) useTime);
                if (pull < 0.1F) return 0;
                shootHand(matrix, consumer, cam, camRot, player, tickDelta, pull * 3.0F, 0.0F, 0.10, ARROW);
                return 1;
            }
            if (active.isOf(Items.TRIDENT) && tridentsOn && !hasRiptide(active)) {
                if (player.getItemUseTime() < 10 && !self) return 0;
                shootHand(matrix, consumer, cam, camRot, player, tickDelta, 2.5F, 0.0F, 0.10, TRIDENT);
                return 1;
            }
        }
        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        if (arrowsOn) {
            ItemStack cb = main.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(main) ? main
                    : (off.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(off) ? off : null);
            if (cb != null) {
                return shootCrossbow(matrix, consumer, cam, camRot, player, tickDelta, cb);
            }
        }
        if (self) {
            if (shootThrowable(matrix, consumer, cam, camRot, player, tickDelta, main)) return 1;
            if (main.isEmpty() && shootThrowable(matrix, consumer, cam, camRot, player, tickDelta, off)) return 1;
        } else if (!player.isUsingItem() && shootThrowable(matrix, consumer, cam, camRot, player, tickDelta, main)) {
            return 1;
        }
        return 0;
    }

    private boolean hasRiptide(ItemStack stack) {
        ItemEnchantmentsComponent enchantments = stack.getOrDefault(
                DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
        for (RegistryEntry<Enchantment> entry : enchantments.getEnchantments()) {
            if (entry.matchesKey(Enchantments.RIPTIDE) && enchantments.getLevel(entry) > 0) return true;
        }
        return false;
    }

    private int shootCrossbow(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                              PlayerEntity player, float tickDelta, ItemStack crossbow) {
        ChargedProjectilesComponent charged = crossbow.getOrDefault(
                DataComponentTypes.CHARGED_PROJECTILES, ChargedProjectilesComponent.DEFAULT);
        boolean firework = charged.contains(Items.FIREWORK_ROCKET)
                || (!CrossbowItem.isCharged(crossbow) && player.getOffHandStack().isOf(Items.FIREWORK_ROCKET));
        float speed = firework ? 1.6F : 3.15F;
        double yOffset = firework ? 0.15 : 0.10;
        Physics physics = firework ? FIREWORK : ARROW;
        float baseYaw = player == mc.player ? player.getYaw() : player.getYaw(tickDelta);
        float pitch = player == mc.player ? player.getPitch() : player.getPitch(tickDelta);
        float[] yawOffsets = isMultishot(crossbow, charged) ? MULTISHOT_YAW_OFFSETS : SINGLE_YAW_OFFSET;
        Vec3d origin = eyeOrigin(player, tickDelta, yOffset);
        Vec3d move = playerMovement(player);
        for (float yawOffset : yawOffsets) {
            float yaw = baseYaw + yawOffset;
            float fx = -MathHelper.sin(yaw * DEG_TO_RAD) * MathHelper.cos(pitch * DEG_TO_RAD);
            float fy = -MathHelper.sin(pitch * DEG_TO_RAD);
            float fz = MathHelper.cos(yaw * DEG_TO_RAD) * MathHelper.cos(pitch * DEG_TO_RAD);
            Vec3d vel = new Vec3d(fx, fy, fz).normalize().multiply(speed)
                    .add(move.x, player.isOnGround() ? 0.0 : move.y, move.z);
            simulateAndDraw(matrix, consumer, cam, camRot, origin, origin, vel, physics, player, player);
        }
        return yawOffsets.length;
    }

    private boolean isMultishot(ItemStack crossbow, ChargedProjectilesComponent charged) {
        if (charged.getProjectiles().size() >= 3) return true;
        ItemEnchantmentsComponent enchantments = crossbow.getOrDefault(
                DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
        for (RegistryEntry<Enchantment> entry : enchantments.getEnchantments()) {
            if (entry.matchesKey(Enchantments.MULTISHOT) && enchantments.getLevel(entry) > 0) return true;
        }
        return false;
    }

    private boolean shootThrowable(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                                   PlayerEntity player, float tickDelta, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (pearlsOn && stack.isOf(Items.ENDER_PEARL)) {
            shootHand(matrix, consumer, cam, camRot, player, tickDelta, 1.5F, 0.0F, 0.10, PEARL);
            return true;
        }
        if (windChargesOn && stack.isOf(Items.WIND_CHARGE)) {
            shootHand(matrix, consumer, cam, camRot, player, tickDelta, 1.5F, 0.0F, 0.15, WIND_CHARGE);
            return true;
        }
        if (potionsOn && (stack.isOf(Items.SPLASH_POTION) || stack.isOf(Items.LINGERING_POTION))) {
            shootHand(matrix, consumer, cam, camRot, player, tickDelta, 0.5F, -20.0F, 0.10, POTION);
            return true;
        }
        if (snowballsOn && (stack.isOf(Items.SNOWBALL) || stack.isOf(Items.EGG))) {
            shootHand(matrix, consumer, cam, camRot, player, tickDelta, 1.5F, 0.0F, 0.10, SNOWBALL);
            return true;
        }
        return false;
    }

    private void shootHand(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                           PlayerEntity player, float tickDelta, float speed, float roll,
                           double eyeOffset, Physics physics) {
        Vec3d origin = eyeOrigin(player, tickDelta, eyeOffset);
        float yaw = player == mc.player ? player.getYaw() : player.getYaw(tickDelta);
        float pitch = player == mc.player ? player.getPitch() : player.getPitch(tickDelta);
        float fx = -MathHelper.sin(yaw * DEG_TO_RAD) * MathHelper.cos(pitch * DEG_TO_RAD);
        float fy = -MathHelper.sin((pitch + roll) * DEG_TO_RAD);
        float fz = MathHelper.cos(yaw * DEG_TO_RAD) * MathHelper.cos(pitch * DEG_TO_RAD);
        Vec3d move = playerMovement(player);
        Vec3d vel = new Vec3d(fx, fy, fz).normalize().multiply(speed)
                .add(move.x, player.isOnGround() ? 0.0 : move.y, move.z);
        simulateAndDraw(matrix, consumer, cam, camRot, origin, origin, vel, physics, player, player);
    }

    private Vec3d eyeOrigin(PlayerEntity player, float tickDelta, double yOffset) {
        float eyeHeight = player.getEyeHeight(player.getPose());
        return lerpPos(player, tickDelta, eyeHeight - yOffset);
    }

    private Vec3d lerpPos(Entity entity, float tickDelta, double yOffset) {
        return new Vec3d(
                MathHelper.lerp(tickDelta, entity.lastX, entity.getX()),
                MathHelper.lerp(tickDelta, entity.lastY, entity.getY()) + yOffset,
                MathHelper.lerp(tickDelta, entity.lastZ, entity.getZ())
        );
    }

    private Vec3d playerMovement(PlayerEntity player) {
        if (player == mc.player) return player.getMovement();
        return new Vec3d(player.getX() - player.lastX, player.getY() - player.lastY, player.getZ() - player.lastZ);
    }

    private void drawTrail(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Quaternionf camRot) {
        int n = path.size();
        if (n < 2) return;

        if (travelled.length < n) {
            travelled = new double[n];
            tints = new int[n];
            rel = new double[n * 3];
            mainSide = new double[n * 3];
            glowSide = new double[n * 3];
        }

        double total = 0.0;
        travelled[0] = 0.0;
        for (int i = 1; i < n; i++) {
            total += path.get(i).distanceTo(path.get(i - 1));
            travelled[i] = total;
        }
        if (total < 0.05) return;

        float pulseHead = (System.currentTimeMillis() % 1400L) / 1400F;

        camRot.transform(AXIS.set(0, 0, -1));
        if (AXIS.lengthSquared() < 1.0E-6F) AXIS.set(0, 0, -1);
        else AXIS.normalize();
        double fwdX = AXIS.x, fwdY = AXIS.y, fwdZ = AXIS.z;

        camRot.transform(AXIS.set(1, 0, 0));
        if (AXIS.lengthSquared() < 1.0E-6F) AXIS.set(1, 0, 0);
        else AXIS.normalize();
        double rgtX = AXIS.x, rgtY = AXIS.y, rgtZ = AXIS.z;

        double invTotal = 1.0 / total;

        for (int i = 0; i < n; i++) {
            Vec3d pos = path.get(i);
            double relX = pos.x - cam.x, relY = pos.y - cam.y, relZ = pos.z - cam.z;
            int base = i * 3;
            rel[base] = relX;
            rel[base + 1] = relY;
            rel[base + 2] = relZ;

            double dist = Math.sqrt(relX * relX + relY * relY + relZ * relZ);
            float distScale = (float) Math.max(1.0, 1.0 + Math.sqrt(dist) * 0.10);

            Vec3d from = path.get(i == 0 ? 0 : i - 1);
            Vec3d to = path.get(i == n - 1 ? n - 1 : i + 1);

            double dirX = to.x - from.x, dirY = to.y - from.y, dirZ = to.z - from.z;
            double dirLenSq = dirX * dirX + dirY * dirY + dirZ * dirZ;
            if (dirLenSq < 1.0E-8) {
                dirX = 0; dirY = 1; dirZ = 0;
            } else {
                double inv = 1.0 / Math.sqrt(dirLenSq);
                dirX *= inv; dirY *= inv; dirZ *= inv;
            }

            double sideX = dirY * fwdZ - dirZ * fwdY;
            double sideY = dirZ * fwdX - dirX * fwdZ;
            double sideZ = dirX * fwdY - dirY * fwdX;
            double sideLenSq = sideX * sideX + sideY * sideY + sideZ * sideZ;
            if (sideLenSq < 1.0E-6) {
                sideX = rgtX; sideY = rgtY; sideZ = rgtZ;
            } else {
                double inv = 1.0 / Math.sqrt(sideLenSq);
                sideX *= inv; sideY *= inv; sideZ *= inv;
            }

            float progress = (float) (travelled[i] * invTotal);
            tints[i] = trailColor(progress, pulseHead);

            double width = trailWidth(progress, pulseHead) * distScale;
            mainSide[base] = sideX * width;
            mainSide[base + 1] = sideY * width;
            mainSide[base + 2] = sideZ * width;
            double glowWidth = width * 2.5;
            glowSide[base] = sideX * glowWidth;
            glowSide[base + 1] = sideY * glowWidth;
            glowSide[base + 2] = sideZ * glowWidth;
        }

        for (int i = 0; i < n - 1; i++) {
            int tintA = ColorUtil.withAlpha(tints[i], (int) (alphaOf(tints[i]) * 0.25F));
            int tintB = ColorUtil.withAlpha(tints[i + 1], (int) (alphaOf(tints[i + 1]) * 0.25F));
            if ((tintA >>> 24) <= 2 && (tintB >>> 24) <= 2) continue;
            ribbon(consumer, matrix, i, glowSide, tintA, tintB);
        }

        for (int i = 0; i < n - 1; i++) {
            int tintA = tints[i];
            int tintB = tints[i + 1];
            if ((tintA >>> 24) <= 2 && (tintB >>> 24) <= 2) continue;
            ribbon(consumer, matrix, i, mainSide, tintA, tintB);
        }
    }

    private void ribbon(VertexConsumer consumer, Matrix4f matrix, int i, double[] side, int tintA, int tintB) {
        int a = i * 3, b = a + 3;
        float ax = (float) rel[a], ay = (float) rel[a + 1], az = (float) rel[a + 2];
        float bx = (float) rel[b], by = (float) rel[b + 1], bz = (float) rel[b + 2];
        float sax = (float) side[a], say = (float) side[a + 1], saz = (float) side[a + 2];
        float sbx = (float) side[b], sby = (float) side[b + 1], sbz = (float) side[b + 2];

        consumer.vertex(matrix, ax + sax, ay + say, az + saz).texture(0F, 0.5F).color(tintA);
        consumer.vertex(matrix, ax - sax, ay - say, az - saz).texture(1F, 0.5F).color(tintA);
        consumer.vertex(matrix, bx - sbx, by - sby, bz - sbz).texture(1F, 0.5F).color(tintB);
        consumer.vertex(matrix, bx + sbx, by + sby, bz + sbz).texture(0F, 0.5F).color(tintB);
    }

    private int trailColor(float progress, float pulseHead) {
        int tint = ColorUtil.lerpColor(frameStart, frameEnd, progress);
        float pulse = pulseAt(progress, pulseHead);
        float fade = 1.0F - (progress * 0.4F);
        int alpha = (int) MathHelper.clamp(fade * (185.0F + pulse * 70.0F), 0.0F, 255.0F);
        return ColorUtil.withAlpha(tint, alpha);
    }

    private float trailWidth(float progress, float pulseHead) {
        float base = 0.055F * (1.0F - (progress * 0.25F));
        return base * (1.0F + pulseAt(progress, pulseHead) * 0.70F);
    }

    private float pulseAt(float progress, float pulseHead) {
        float distance = Math.abs(progress - pulseHead);
        return distance < 0.09F ? 1.0F - (distance / 0.09F) : 0.0F;
    }

    private static int alphaOf(int color) {
        return (color >>> 24) & 0xFF;
    }

    private void drawImpact(Matrix4f matrix, VertexConsumer consumer, Vec3d cam, Vec3d point, Vec3d normal) {
        int color = frameEnd;
        float pulse = 0.78F + 0.22F * (float) Math.sin(System.currentTimeMillis() * 0.008);
        Vec3d surface = point.add(normal.multiply(0.02));
        GlowSprites.aligned(matrix, consumer, cam, surface, normal, 0.55F * pulse, ColorUtil.withAlpha(color, 45));
        GlowSprites.aligned(matrix, consumer, cam, surface, normal, 0.28F * pulse, ColorUtil.withAlpha(color, 210));
    }

    private void refreshEntities() {
        int revision = entities.getRevision();
        if (revision == entitiesRevision) return;
        entitiesRevision = revision;
        pearlsOn = entities.isSelected("Пёрлы");
        arrowsOn = entities.isSelected("Стрелы");
        tridentsOn = entities.isSelected("Трезубцы");
        windChargesOn = entities.isSelected("Заряд ветра");
        potionsOn = entities.isSelected("Зелья");
        snowballsOn = entities.isSelected("Снежки");
        itemsOn = entities.isSelected("Предметы");
    }

    private Physics physics(Entity entity) {
        if (entity instanceof EnderPearlEntity) return pearlsOn ? PEARL : null;
        if (entity instanceof TridentEntity) return tridentsOn ? TRIDENT : null;
        if (entity instanceof PersistentProjectileEntity) return arrowsOn ? ARROW : null;
        if (entity instanceof FireworkRocketEntity) return arrowsOn ? FIREWORK : null;
        if (entity instanceof AbstractWindChargeEntity) return windChargesOn ? WIND_CHARGE : null;
        if (entity instanceof PotionEntity) return potionsOn ? POTION : null;
        if (entity instanceof SnowballEntity || entity instanceof EggEntity) return snowballsOn ? SNOWBALL : null;
        if (entity instanceof ItemEntity) return itemsOn ? ITEM : null;
        return null;
    }

    record Physics(double gravity, double drag, double waterDrag, boolean gravityBeforeMove) {
    }

    private record Hit(Vec3d pos, Vec3d normal) {
    }
}
