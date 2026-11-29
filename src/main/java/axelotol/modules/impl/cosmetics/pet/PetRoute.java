package axelotol.modules.impl.cosmetics.pet;

import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

final class PetRoute {
    static final double GRAVITY = 0.055, JUMP = 0.43, FALL = 1.2;
    private static final double FALL_TIME = (JUMP + FALL) / GRAVITY;
    private static final double GRID = 0.75;
    record Step(Vec3d pos, boolean jump) {}
    record Path(List<Step> steps, boolean complete) {}
    private record Cell(int east, int south, int height) {}
    private record Node(Cell cell, Vec3d pos, Node parent, boolean jump, double cost, double score) {}

    private PetRoute() {}

    static Path find(Vec3d start, Vec3d goal, PetMotion.Terrain terrain) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        Map<Cell, Double> costs = new HashMap<>();
        Node first = new Node(new Cell(0, 0, (int) Math.round(start.y * 16)), start, null, false, 0, distance(start, goal));
        Node best = first;
        open.add(first);
        costs.put(first.cell, 0.0);
        boolean complete = false;
        for (int visited = 0; visited < 192 && !open.isEmpty(); visited++) {
            Node node = open.remove();
            if (node.cost > costs.get(node.cell) + 0.001) continue;
            if (distance(node.pos, goal) < distance(best.pos, goal)) best = node;
            if (node.pos.subtract(goal).horizontalLength() < 0.7 && Math.abs(node.pos.y - goal.y) < 0.26) {
                best = node;
                complete = true;
                break;
            }
            for (int east = -1; east <= 1; east++) for (int south = -1; south <= 1; south++) {
                if (east == 0 && south == 0) continue;
                int cellX = node.cell.east + east, cellZ = node.cell.south + south;
                if (Math.abs(cellX) > 8 || Math.abs(cellZ) > 8) continue;
                Vec3d probe = new Vec3d(start.x + cellX * GRID, node.pos.y, start.z + cellZ * GRID);
                double floor = terrain.floor(probe, 1.15, 1.25);
                if (!Double.isFinite(floor)) continue;
                Vec3d point = new Vec3d(probe.x, floor, probe.z);
                boolean jump = floor > node.pos.y + 0.25;
                if (jump ? !arc(node.pos, point, terrain) : !walk(node.pos, point, terrain)) continue;
                Cell cell = new Cell(cellX, cellZ, (int) Math.round(floor * 16));
                double cost = node.cost + node.pos.subtract(point).horizontalLength() + Math.abs(floor - node.pos.y) * 0.4 + (jump ? 0.8 : 0);
                if (cost >= costs.getOrDefault(cell, Double.POSITIVE_INFINITY)) continue;
                costs.put(cell, cost);
                open.add(new Node(cell, point, node, jump, cost, cost + distance(point, goal)));
            }
        }
        List<Step> steps = new ArrayList<>();
        for (Node node = best; node.parent != null; node = node.parent) steps.add(new Step(node.pos, node.jump));
        Collections.reverse(steps);
        return new Path(steps, complete);
    }

    static Step leap(Vec3d start, Vec3d goal, PetMotion.Terrain terrain) {
        double heading = Math.atan2(goal.z - start.z, goal.x - start.x);
        Step best = null;
        double score = Double.POSITIVE_INFINITY;
        double depth = Math.clamp(start.y - goal.y + 3, 2, 96);
        for (int turn : new int[]{0, 25, -25, 50, -50, 80, -80}) {
            double angle = heading + Math.toRadians(turn);
            for (double reach = 0.75; reach <= 3.75; reach += 0.75) {
                Vec3d probe = start.add(Math.cos(angle) * reach, 0, Math.sin(angle) * reach);
                double floor = terrain.floor(probe, 1.15, depth);
                if (!Double.isFinite(floor) || Math.abs(floor - start.y) < 0.3 && walk(start, new Vec3d(probe.x, floor, probe.z), terrain)) continue;
                if (floor < start.y - 1.25 && goal.y > start.y - 1) continue;
                Vec3d landing = new Vec3d(probe.x, floor, probe.z);
                double value = distance(landing, goal) + reach * 0.15;
                if (value >= distance(start, goal) - 0.2 || value >= score || !arc(start, landing, terrain)) continue;
                best = new Step(landing, true);
                score = value;
            }
        }
        return best;
    }

    static double flight(Vec3d start, Vec3d end) {
        double delta = end.y - start.y;
        double terminalHeight = height(FALL_TIME);
        if (delta < terminalHeight) return FALL_TIME + (terminalHeight - delta) / FALL;
        double discriminant = JUMP * JUMP - 2 * GRAVITY * delta;
        return discriminant < 0 ? Double.NaN : (JUMP + Math.sqrt(discriminant)) / GRAVITY;
    }

    private static double height(double time) {
        double accelerating = Math.min(time, FALL_TIME);
        return JUMP * accelerating - GRAVITY * accelerating * accelerating / 2 - FALL * (time - accelerating);
    }

    static boolean arc(Vec3d start, Vec3d end, PetMotion.Terrain terrain) {
        double duration = flight(start, end);
        if (!Double.isFinite(duration) || end.subtract(start).horizontalLength() / duration > 0.3) return false;
        int count = (int) Math.ceil(duration * 4);
        for (int sample = 1; sample <= count; sample++) {
            double time = duration * sample / count;
            Vec3d point = start.lerp(end, time / duration);
            point = new Vec3d(point.x, start.y + height(time), point.z);
            if (!terrain.clear(point)) return false;
        }
        return true;
    }

    static boolean walk(Vec3d from, Vec3d to, PetMotion.Terrain terrain) {
        int steps = Math.max(1, (int) Math.ceil(from.subtract(to).horizontalLength() / 0.12));
        double level = from.y;
        for (int step = 1; step <= steps; step++) {
            Vec3d point = from.lerp(to, step / (double) steps);
            double floor = terrain.floor(new Vec3d(point.x, level, point.z), 0.25, 1.25);
            if (!Double.isFinite(floor)) return false;
            double top = Math.max(level, floor);
            if (!terrain.clear(new Vec3d(point.x, top, point.z))) return false;
            level = floor;
        }
        return Math.abs(level - to.y) < 0.26;
    }

    private static double distance(Vec3d from, Vec3d to) {
        return from.subtract(to).horizontalLength() + Math.abs(from.y - to.y) * 0.8;
    }
}
