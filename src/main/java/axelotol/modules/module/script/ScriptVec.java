package axelotol.modules.module.script;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

public final class ScriptVec {
    public final double x, y, z;

    public ScriptVec(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static ScriptVec of(Vec3d value) {
        return value == null ? new ScriptVec(0, 0, 0) : new ScriptVec(value.x, value.y, value.z);
    }

    public static ScriptVec of(BlockPos pos) {
        return pos == null ? new ScriptVec(0, 0, 0) : new ScriptVec(pos.getX(), pos.getY(), pos.getZ());
    }

    public Vec3d vec() {
        return new Vec3d(x, y, z);
    }

    public BlockPos pos() {
        return BlockPos.ofFloored(x, y, z);
    }

    public ScriptVec add(double dx, double dy, double dz) {
        return new ScriptVec(x + dx, y + dy, z + dz);
    }

    public ScriptVec plus(ScriptVec other) {
        return other == null ? this : new ScriptVec(x + other.x, y + other.y, z + other.z);
    }

    public ScriptVec minus(ScriptVec other) {
        return other == null ? this : new ScriptVec(x - other.x, y - other.y, z - other.z);
    }

    public ScriptVec mul(double factor) {
        return new ScriptVec(x * factor, y * factor, z * factor);
    }

    public ScriptVec withY(double value) {
        return new ScriptVec(x, value, z);
    }

    public ScriptVec floor() {
        return new ScriptVec(Math.floor(x), Math.floor(y), Math.floor(z));
    }

    public double length() {
        return Math.sqrt(x * x + y * y + z * z);
    }

    public double flat() {
        return Math.hypot(x, z);
    }

    public ScriptVec norm() {
        double len = length();
        return len < 1.0E-7 ? new ScriptVec(0, 0, 0) : mul(1.0 / len);
    }

    public double dot(ScriptVec other) {
        return other == null ? 0 : x * other.x + y * other.y + z * other.z;
    }

    public ScriptVec cross(ScriptVec other) {
        if (other == null) return this;
        return new ScriptVec(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x);
    }

    public double dist(ScriptVec other) {
        return other == null ? 0 : minus(other).length();
    }

    public ScriptVec lerp(ScriptVec other, double delta) {
        if (other == null) return this;
        double t = Math.max(0, Math.min(1, delta));
        return new ScriptVec(x + (other.x - x) * t, y + (other.y - y) * t, z + (other.z - z) * t);
    }

    public ScriptVec rotateY(double degrees) {
        double rad = Math.toRadians(degrees);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        return new ScriptVec(x * cos - z * sin, y, x * sin + z * cos);
    }

    public double yaw() {
        return Math.toDegrees(Math.atan2(z, x)) - 90.0;
    }

    public double pitch() {
        return -Math.toDegrees(Math.atan2(y, flat()));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%.2f %.2f %.2f", x, y, z);
    }
}
