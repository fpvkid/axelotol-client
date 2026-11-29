package axelotol.modules.impl.pve;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.ChatEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.autobrew.AStarPathfinder;
import axelotol.util.autobrew.BlockInteractionHelper;
import axelotol.util.autobrew.BotMovementController;
import axelotol.util.autobrew.BotMovementController.MoveResult;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.render.Render3D;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Locale;

@FunctionRegister(name = "Baritone", category = ModuleCategory.PVE, description = "Поиск пути, копание и следование как в Meteor (#goto, #mine, #follow, #stop)")
public class Baritone extends ModuleStructure {

    public enum GoalType {
        NONE,
        GOTO,
        MINE,
        FOLLOW
    }

    public final SelectSetting bypass = new SelectSetting("Обход", "Профиль обхода античита")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.FUNTIME.label);

    public final BooleanSetting chatPrefix = new BooleanSetting("Команды #", "Перехватывать #goto, #mine, #follow, #stop в чате")
            .setValue(true);

    public final BooleanSetting smoothRotate = new BooleanSetting("Плавная ротация", "Поворачивать камеру к цели и пути")
            .setValue(true);

    public final BooleanSetting avoidDanger = new BooleanSetting("Обход лавы", "Не подходить к лаве и огню")
            .setValue(true);

    public final BooleanSetting renderPath = new BooleanSetting("Рендер пути", "Рисовать линию маршрута в мире")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();

    private GoalType goal = GoalType.NONE;
    private BlockPos targetPos;
    private Block targetBlock;
    private String followName;
    private BlockPos miningPos;
    private long nextDelayMs = 100L;

    public Baritone() {
        super();
        settings(bypass, chatPrefix, smoothRotate, avoidDanger, renderPath);
    }

    public static Baritone getInstance() {
        return Instance.get(Baritone.class);
    }

    public GoalType getGoal() {
        return goal;
    }

    public BlockPos getTargetPos() {
        return targetPos;
    }

    public String getGoalSummary() {
        return switch (goal) {
            case NONE -> "Нет активной цели";
            case GOTO -> "Goto " + (targetPos != null ? targetPos.toShortString() : "?");
            case MINE -> "Mine " + (targetBlock != null ? Registries.BLOCK.getId(targetBlock).getPath() : "?");
            case FOLLOW -> "Follow " + (followName != null ? followName : "?");
        };
    }

    public void gotoPos(BlockPos pos) {
        if (pos == null) return;
        this.goal = GoalType.GOTO;
        this.targetPos = pos;
        this.targetBlock = null;
        this.followName = null;
        this.miningPos = null;
        if (!isState()) setState(true);
        movement.navigateTo(pos);
        Chat.info("Baritone: иду к " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
    }

    public void mineBlock(Block block) {
        if (block == null || block == Blocks.AIR) return;
        this.goal = GoalType.MINE;
        this.targetBlock = block;
        this.targetPos = null;
        this.followName = null;
        this.miningPos = null;
        if (!isState()) setState(true);
        Chat.info("Baritone: копаю " + Registries.BLOCK.getId(block).getPath());
    }

    public void followPlayer(String name) {
        if (name == null || name.isBlank()) return;
        this.goal = GoalType.FOLLOW;
        this.followName = name.trim();
        this.targetPos = null;
        this.targetBlock = null;
        this.miningPos = null;
        if (!isState()) setState(true);
        Chat.info("Baritone: следую за " + this.followName);
    }

    public void stopGoal() {
        this.goal = GoalType.NONE;
        this.targetPos = null;
        this.targetBlock = null;
        this.followName = null;
        this.miningPos = null;
        movement.halt();
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
        Chat.info("Baritone: остановлен.");
    }

    @Override
    public void deactivate() {
        movement.halt();
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
        goal = GoalType.NONE;
        miningPos = null;
    }

    @EventHandler
    public void onChat(ChatEvent event) {
        if (!chatPrefix.isValue() || event.getMessage() == null) return;
        String msg = event.getMessage().trim();
        if (!msg.startsWith("#")) return;
        event.cancel();
        handleCommand(msg.substring(1).trim());
    }

    public boolean handleCommand(String raw) {
        if (raw == null || raw.isBlank()) return false;
        String[] parts = raw.trim().split("\\s+");
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        switch (cmd) {
            case "stop", "cancel" -> {
                stopGoal();
                return true;
            }
            case "goto" -> {
                if (mc.player == null) return false;
                try {
                    if (parts.length == 3) {
                        int x = Integer.parseInt(parts[1]);
                        int z = Integer.parseInt(parts[2]);
                        gotoPos(new BlockPos(x, mc.player.getBlockY(), z));
                        return true;
                    } else if (parts.length >= 4) {
                        int x = Integer.parseInt(parts[1]);
                        int y = Integer.parseInt(parts[2]);
                        int z = Integer.parseInt(parts[3]);
                        gotoPos(new BlockPos(x, y, z));
                        return true;
                    }
                } catch (NumberFormatException ignored) {
                }
                Chat.err("Использование: #goto <x> <y> <z> или #goto <x> <z>");
                return true;
            }
            case "mine" -> {
                if (parts.length < 2) {
                    Chat.err("Использование: #mine <block_id>");
                    return true;
                }
                String name = parts[1].toLowerCase(Locale.ROOT);
                Identifier id = name.contains(":") ? Identifier.tryParse(name) : Identifier.of("minecraft", name);
                if (id == null || !Registries.BLOCK.containsId(id)) {
                    Chat.err("Блок не найден: " + parts[1]);
                    return true;
                }
                mineBlock(Registries.BLOCK.get(id));
                return true;
            }
            case "follow" -> {
                if (parts.length < 2) {
                    Chat.err("Использование: #follow <ник>");
                    return true;
                }
                followPlayer(parts[1]);
                return true;
            }
            case "status", "path" -> {
                Chat.info("Baritone: " + getGoalSummary());
                return true;
            }
            case "help" -> {
                Chat.info("Baritone команды: #goto <x> [y] <z>, #mine <блок>, #follow <ник>, #status, #stop");
                return true;
            }
            default -> {
                Chat.err("Неизвестная команда Baritone: #" + cmd);
                return true;
            }
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (goal == GoalType.NONE) return;
        BlockPos walkTarget = miningPos != null ? miningPos : targetPos;
        if (walkTarget == null) return;
        if (miningPos != null && mc.player != null) {
            PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
            if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(miningPos)) <= profile.reach * profile.reach) {
                return;
            }
        }
        PveBypass.applyMovementOrWalk(movement, walkTarget, event);
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null || goal == GoalType.NONE) return;
        if (!smoothRotate.isValue()) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (miningPos != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(miningPos);
            PveBypass.rotateTo(spot != null ? spot : Vec3d.ofCenter(miningPos), profile, this);
        } else if (movement.isActive() && !movement.getPath().isEmpty()) {
            List<BlockPos> path = movement.getPath();
            BlockPos next = path.get(Math.min(path.size() - 1, 1));
            PveBypass.rotateTo(Vec3d.ofCenter(next).add(0, 0.5, 0), profile, this);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || goal == GoalType.NONE) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        switch (goal) {
            case GOTO -> tickGoto();
            case FOLLOW -> tickFollow();
            case MINE -> tickMine(profile);
            default -> {}
        }
    }

    private void tickGoto() {
        if (targetPos == null) {
            stopGoal();
            return;
        }
        MoveResult res = movement.tick(1.5);
        if (res == MoveResult.ARRIVED) {
            Chat.info("Baritone: точка достигнута.");
            stopGoal();
        } else if (res == MoveResult.STUCK || res == MoveResult.UNREACHABLE) {
            if (repathTimer.finished(800L)) {
                repathTimer.reset();
                movement.navigateTo(targetPos);
            }
        }
    }

    private void tickFollow() {
        if (followName == null) {
            stopGoal();
            return;
        }
        PlayerEntity found = null;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p != mc.player && p.getName().getString().equalsIgnoreCase(followName)) {
                found = p;
                break;
            }
        }
        if (found == null) return;
        targetPos = found.getBlockPos();
        if (mc.player.squaredDistanceTo(found) <= 6.25) {
            movement.halt();
            return;
        }
        if (!movement.isActive() || repathTimer.finished(650L)) {
            repathTimer.reset();
            movement.navigateTo(targetPos);
        }
        movement.tick(2.2);
    }

    private void tickMine(PveBypass.Profile profile) {
        if (targetBlock == null) {
            stopGoal();
            return;
        }

        if (miningPos != null) {
            BlockState state = mc.world.getBlockState(miningPos);
            if (!state.isOf(targetBlock) || isNearLava(miningPos)) {
                miningPos = null;
                if (mc.interactionManager != null) {
                    mc.interactionManager.cancelBlockBreaking();
                }
            } else {
                double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(miningPos));
                if (distSq <= profile.reach * profile.reach) {
                    movement.halt();
                    PveBypass.selectBestTool(state);
                    if (mc.interactionManager != null) {
                        mc.interactionManager.updateBlockBreakingProgress(miningPos, Direction.UP);
                        mc.player.swingHand(Hand.MAIN_HAND);
                    }
                    return;
                }
            }
        }

        if (miningPos == null || repathTimer.finished(1200L)) {
            repathTimer.reset();
            miningPos = findNearestBlock(targetBlock, 40);
            if (miningPos == null) {
                movement.halt();
                return;
            }
            List<BlockPos> stands = AStarPathfinder.resolveStandPositions(miningPos);
            BlockPos dest = stands.isEmpty() ? miningPos : stands.get(0);
            movement.navigateTo(dest);
        }
        movement.tick(profile.reach - 0.5);
    }

    private BlockPos findNearestBlock(Block block, int radius) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -16; dy <= 16; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!mc.world.getBlockState(pos).isOf(block)) continue;
                    if (avoidDanger.isValue() && isNearLava(pos)) continue;
                    double d = origin.getSquaredDistance(pos);
                    if (d < bestDist) {
                        bestDist = d;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private boolean isNearLava(BlockPos pos) {
        if (!avoidDanger.isValue() || mc.world == null) return false;
        for (Direction dir : Direction.values()) {
            BlockState adj = mc.world.getBlockState(pos.offset(dir));
            if (adj.isOf(Blocks.LAVA) || adj.isOf(Blocks.FIRE)) return true;
        }
        return false;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!renderPath.isValue() || goal == GoalType.NONE) return;
        List<BlockPos> path = movement.getPath();
        int color = ColorUtil.getColor(90, 195, 255, 220);
        for (int i = 0; i < path.size() - 1; i++) {
            Vec3d a = Vec3d.ofCenter(path.get(i));
            Vec3d b = Vec3d.ofCenter(path.get(i + 1));
            Render3D.drawLine(a, b, color, 2.0F, false);
        }
        if (miningPos != null) {
            Render3D.drawBox(new Box(miningPos), ColorUtil.getColor(255, 200, 70, 220), 2.0F, true, false, false);
        } else if (targetPos != null) {
            Render3D.drawBox(new Box(targetPos), color, 2.0F, true, false, false);
        }
    }
}
