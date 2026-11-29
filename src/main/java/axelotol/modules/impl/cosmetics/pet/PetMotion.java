package axelotol.modules.impl.cosmetics.pet;

import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Deque;

public final class PetMotion {
    public interface Terrain {
        double floor(Vec3d point, double up, double down);
        boolean clear(Vec3d feet);
    }
    public record Frame(Vec3d pos, float yaw, float phase, float stride, float hop, float rise, float impact, float crouch) {}
    private final int seed;
    private final Deque<PetRoute.Step> route = new ArrayDeque<>();
    private Vec3d pos, previous, lastGoal, routeGoal, velocity = Vec3d.ZERO;
    private PetRoute.Step launch;
    private float yaw, oldYaw, phase, oldPhase, stride, oldStride, hop, oldHop, rise, oldRise, impact, oldImpact, crouch, oldCrouch;
    private int age, idle, stuck, windup, planned = -100;
    private boolean flying, grounded;

    public PetMotion(int seed) {
        this.seed = seed;
    }

    public void tick(Vec3d target, boolean fly, boolean roam, double speed, Terrain terrain) {
        age++;
        idle = lastGoal != null && lastGoal.squaredDistanceTo(target) < 0.0025 ? idle + 1 : 0;
        boolean teleported = lastGoal != null && lastGoal.subtract(target).horizontalLength() > 32;
        lastGoal = target;
        Vec3d goal = target;
        if (roam && idle > 70) {
            double angle = (age + Math.floorMod(seed, 1000)) * 0.018;
            goal = goal.add(Math.cos(angle) * 0.65, 0, Math.sin(angle * 0.8) * 0.65);
        }
        if (pos == null || teleported || pos.subtract(goal).horizontalLength() > 32 || pos.y < goal.y - 96 || grounded && stuck > 200) {
            Vec3d spawn = spawn(goal, fly, terrain);
            if (spawn == null) return;
            previous = pos = spawn;
            velocity = Vec3d.ZERO;
            flying = fly;
            grounded = !fly;
            hop = oldHop = impact = oldImpact = crouch = oldCrouch = rise = oldRise = stride = oldStride = 0;
            resetRoute();
            stuck = 0;
        }
        if (flying != fly) {
            flying = fly;
            grounded = false;
            resetRoute();
        }
        previous = pos;
        oldYaw = yaw;
        oldPhase = phase;
        oldStride = stride;
        oldHop = hop;
        oldRise = rise;
        oldImpact = impact;
        oldCrouch = crouch;
        impact *= 0.65f;
        if (flying) fly(goal, speed, terrain);
        else ground(goal, speed, terrain);
        double moved = pos.subtract(previous).horizontalLength();
        if (moved > 0.002) {
            float facing = (float) Math.toDegrees(Math.atan2(-(pos.x - previous.x), pos.z - previous.z));
            yaw += Math.clamp(wrap(facing - yaw) * 0.35f, -18, 18);
        }
        stuck = grounded && goal.subtract(pos).horizontalLength() > 0.5 && moved < 0.003 ? stuck + 1 : 0;
        stride += ((float) Math.min(1, moved / 0.23) * (grounded || flying ? 1 : 0) - stride) * 0.3f;
        phase += (float) moved * 10;
        hop += ((!grounded && !flying ? 1 : 0) - hop) * 0.4f;
        rise += ((float) Math.clamp(velocity.y / PetRoute.JUMP, -1, 1) - rise) * 0.4f;
        crouch += ((windup > 0 ? 1 : 0) - crouch) * 0.55f;
    }

    private void ground(Vec3d goal, double speed, Terrain terrain) {
        if (grounded && !Double.isFinite(terrain.floor(pos, 0.05, 0.08))) grounded = false;
        if (grounded) {
            if (windup > 0) {
                velocity = Vec3d.ZERO;
                if (--windup == 0) {
                    if (PetRoute.arc(pos, launch.pos(), terrain)) {
                        double duration = PetRoute.flight(pos, launch.pos());
                        Vec3d delta = launch.pos().subtract(pos);
                        velocity = new Vec3d(delta.x / duration, PetRoute.JUMP, delta.z / duration);
                        grounded = false;
                        route.clear();
                    }
                    launch = null;
                }
            } else {
                PetRoute.Step step = steer(goal, terrain);
                if (step != null && step.jump()) {
                    launch = step;
                    windup = 3;
                    velocity = Vec3d.ZERO;
                } else {
                    Vec3d delta = step == null ? Vec3d.ZERO : step.pos().subtract(pos).multiply(1, 0, 1);
                    double distance = delta.length();
                    double pace = Math.min(Math.max(0, distance - 0.06), (goal.subtract(pos).horizontalLength() > 3 ? 0.26 : 0.13) * speed);
                    Vec3d desired = distance < 0.001 ? Vec3d.ZERO : delta.multiply(pace / distance);
                    velocity = approach(velocity, desired, 0.045 * speed);
                }
            }
        }
        move(terrain);
    }

    private PetRoute.Step steer(Vec3d goal, Terrain terrain) {
        while (!route.isEmpty() && pos.subtract(route.peekFirst().pos()).horizontalLength() < 0.17
                && Math.abs(pos.y - route.peekFirst().pos().y) < 0.15) route.removeFirst();
        boolean changed = routeGoal == null || routeGoal.squaredDistanceTo(goal) > 2.25;
        if (changed || age - planned >= 12 && (route.isEmpty() || stuck > 4)) {
            route.clear();
            routeGoal = goal;
            planned = age;
            double floor = terrain.floor(goal, 1.15, 4);
            Vec3d target = Double.isFinite(floor) ? new Vec3d(goal.x, floor, goal.z) : goal;
            if (Math.abs(target.y - pos.y) < 0.26 && PetRoute.walk(pos, target, terrain)) {
                route.add(new PetRoute.Step(target, false));
            } else {
                PetRoute.Path path = PetRoute.find(pos, target, terrain);
                PetRoute.Step leap = path.complete() ? null : PetRoute.leap(pos, target, terrain);
                if (leap != null) route.add(leap);
                else route.addAll(path.steps());
                if (route.isEmpty() && path.complete() && PetRoute.walk(pos, target, terrain)) route.add(new PetRoute.Step(target, false));
            }
        }
        return route.peekFirst();
    }

    private void move(Terrain terrain) {
        for (int part = 0; part < 4; part++) {
            double step = 0.25;
            double vertical = grounded ? 0 : Math.max(-PetRoute.FALL, velocity.y - PetRoute.GRAVITY * step);
            double nextY = grounded ? pos.y : pos.y + (velocity.y + vertical) * step / 2;
            Vec3d next = pos.add(velocity.x * step, 0, velocity.z * step);
            if (grounded) {
                double floor = terrain.floor(next, 0.25, 0.08);
                if (Double.isFinite(floor)) nextY = floor;
                else grounded = false;
            }
            Vec3d horizontal = new Vec3d(next.x, pos.y, next.z);
            if (!terrain.clear(horizontal) && !terrain.clear(new Vec3d(next.x, Math.max(pos.y, nextY), next.z))) {
                next = pos;
                velocity = new Vec3d(0, velocity.y, 0);
                route.clear();
            }
            if (!grounded && vertical <= 0) {
                double floor = terrain.floor(new Vec3d(next.x, pos.y, next.z), 0.02, Math.max(0.08, pos.y - nextY + 0.03));
                if (Double.isFinite(floor) && floor >= nextY - 0.001 && floor <= pos.y + 0.02) {
                    nextY = floor;
                    grounded = true;
                    impact = Math.min(1, (float) Math.abs(vertical) / 0.65f);
                    vertical = 0;
                    velocity = new Vec3d(velocity.x * 0.45, 0, velocity.z * 0.45);
                    resetRoute();
                }
            }
            Vec3d result = new Vec3d(next.x, nextY, next.z);
            if (terrain.clear(result)) pos = result;
            else {
                vertical = 0;
                route.clear();
            }
            velocity = new Vec3d(velocity.x, vertical, velocity.z);
        }
    }

    private void fly(Vec3d goal, double speed, Terrain terrain) {
        Vec3d delta = goal.subtract(pos);
        double distance = delta.length();
        Vec3d desired = distance < 0.12 ? Vec3d.ZERO : delta.multiply(Math.min(distance * 0.15, 0.24 * speed) / distance);
        velocity = approach(velocity, desired, 0.035 * speed);
        for (int step = 0; step < 4; step++) {
            Vec3d next = pos.add(velocity.multiply(0.25));
            if (terrain.clear(next)) pos = next;
            else {
                Vec3d up = pos.add(0, 0.07, 0);
                if (terrain.clear(up)) pos = up;
                velocity = velocity.multiply(0.4);
                break;
            }
        }
    }

    private Vec3d spawn(Vec3d goal, boolean fly, Terrain terrain) {
        for (int attempt = 0; attempt < 13; attempt++) {
            double angle = attempt * Math.PI / 3;
            double radius = attempt == 0 ? 0 : attempt <= 6 ? 0.7 : 1.4;
            Vec3d candidate = goal.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            if (!fly) {
                double floor = terrain.floor(candidate, 1, 4);
                if (!Double.isFinite(floor)) continue;
                candidate = new Vec3d(candidate.x, floor, candidate.z);
            }
            if (terrain.clear(candidate)) return candidate;
        }
        return null;
    }

    private void resetRoute() {
        route.clear();
        routeGoal = null;
        planned = -100;
        windup = 0;
        launch = null;
    }

    private static Vec3d approach(Vec3d from, Vec3d to, double amount) {
        Vec3d delta = to.subtract(from);
        return delta.length() <= amount ? to : from.add(delta.normalize().multiply(amount));
    }

    public Frame frame(float delta) {
        if (pos == null) return null;
        float blend = Math.clamp(delta, 0, 1);
        return new Frame(previous.lerp(pos, blend), oldYaw + wrap(yaw - oldYaw) * blend,
                mix(oldPhase, phase, blend), mix(oldStride, stride, blend), mix(oldHop, hop, blend),
                mix(oldRise, rise, blend), mix(oldImpact, impact, blend), mix(oldCrouch, crouch, blend));
    }

    private static float mix(float from, float to, float blend) {
        return from + (to - from) * blend;
    }

    private static float wrap(float angle) {
        return (angle % 360 + 540) % 360 - 180;
    }
}
