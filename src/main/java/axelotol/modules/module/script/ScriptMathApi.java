package axelotol.modules.module.script;

import net.minecraft.util.math.MathHelper;
import axelotol.util.animations.Easings;
import axelotol.util.ui.Ease;
import org.mozilla.javascript.NativeArray;

import java.util.Arrays;
import java.util.Locale;

public final class ScriptMathApi {

    public double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public double lerp(double from, double to, double delta) {
        return from + (to - from) * clamp(delta, 0, 1);
    }

    public double map(double value, double fromMin, double fromMax, double toMin, double toMax) {
        if (fromMax - fromMin == 0) return toMin;
        return toMin + (value - fromMin) / (fromMax - fromMin) * (toMax - toMin);
    }

    public double smooth(double delta) {
        return Ease.smoothStep((float) clamp(delta, 0, 1));
    }

    public double approach(double current, double target, double step) {
        double diff = target - current;
        if (Math.abs(diff) <= step) return target;
        return current + Math.signum(diff) * step;
    }

    public double damp(double current, double target, double delta, double rate) {
        return Ease.damp((float) current, (float) target, (float) delta, (float) rate);
    }

    public double ease(String name, double delta) {
        double t = clamp(delta, 0, 1);
        return easing(name).ease(t);
    }

    public double wrap(double degrees) {
        return MathHelper.wrapDegrees(degrees);
    }

    public double angleDiff(double from, double to) {
        return MathHelper.wrapDegrees(to - from);
    }

    public double rad(double degrees) {
        return Math.toRadians(degrees);
    }

    public double deg(double radians) {
        return Math.toDegrees(radians);
    }

    public double step(double value, double increment) {
        return increment <= 0 ? value : Math.round(value / increment) * increment;
    }

    public double dist(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public double flatDist(double x1, double z1, double x2, double z2) {
        return Math.hypot(x2 - x1, z2 - z1);
    }

    public ScriptVec vec(double x, double y, double z) {
        return new ScriptVec(x, y, z);
    }

    public ScriptVec fromAngle(double yaw, double pitch, double length) {
        double yawRad = Math.toRadians(yaw + 90.0);
        double pitchRad = Math.toRadians(-pitch);
        double flat = Math.cos(pitchRad) * length;
        return new ScriptVec(Math.cos(yawRad) * flat, Math.sin(pitchRad) * length, Math.sin(yawRad) * flat);
    }

    public double rand(double min, double max) {
        return min + Math.random() * (max - min);
    }

    public int randInt(int min, int max) {
        return min + (int) Math.floor(Math.random() * (max - min + 1));
    }

    public boolean chance(double probability) {
        return Math.random() < probability;
    }

    public double gauss(double mean, double deviation) {
        double u = Math.max(1.0E-9, Math.random());
        double v = Math.random();
        return mean + deviation * Math.sqrt(-2.0 * Math.log(u)) * Math.cos(2.0 * Math.PI * v);
    }

    public double noise(double position, double seed) {
        int cell = (int) Math.floor(position);
        double frac = position - cell;
        double left = hash01(cell, seed), right = hash01(cell + 1, seed);
        return left + (right - left) * (frac * frac * (3.0 - 2.0 * frac));
    }

    public double fbm(double position, int octaves, double seed) {
        double sum = 0, amplitude = 0.5, frequency = 1, total = 0;
        for (int i = 0; i < Math.max(1, Math.min(8, octaves)); i++) {
            sum += noise(position * frequency, seed + i) * amplitude;
            total += amplitude;
            amplitude *= 0.5;
            frequency *= 2;
        }
        return total == 0 ? 0 : sum / total;
    }

    public int hash(String text) {
        if (text == null) return 0;
        int value = 0x811C9DC5;
        for (int i = 0; i < text.length(); i++) {
            value = (value ^ text.charAt(i)) * 0x01000193;
        }
        return value;
    }

    public double pulse(double periodMs) {
        return Ease.pulse((long) Math.max(1, periodMs), 0L);
    }

    public double sweep(double periodMs) {
        return Ease.sweep((long) Math.max(1, periodMs), 0L);
    }

    public double wave(double position, double span, double periodMs) {
        return Ease.wave((float) position, (float) span, (long) Math.max(1, periodMs), 0L);
    }

    public double sum(NativeArray values) {
        double total = 0;
        for (double value : numbers(values)) total += value;
        return total;
    }

    public double avg(NativeArray values) {
        double[] data = numbers(values);
        return data.length == 0 ? 0 : sum(values) / data.length;
    }

    public double min(NativeArray values) {
        double[] data = numbers(values);
        double result = Double.MAX_VALUE;
        for (double value : data) result = Math.min(result, value);
        return data.length == 0 ? 0 : result;
    }

    public double max(NativeArray values) {
        double[] data = numbers(values);
        double result = -Double.MAX_VALUE;
        for (double value : data) result = Math.max(result, value);
        return data.length == 0 ? 0 : result;
    }

    public double median(NativeArray values) {
        double[] data = numbers(values);
        if (data.length == 0) return 0;
        Arrays.sort(data);
        int middle = data.length / 2;
        return data.length % 2 == 1 ? data[middle] : (data[middle - 1] + data[middle]) / 2.0;
    }

    public double stdev(NativeArray values) {
        double[] data = numbers(values);
        if (data.length < 2) return 0;
        double mean = 0;
        for (double value : data) mean += value;
        mean /= data.length;
        double variance = 0;
        for (double value : data) variance += (value - mean) * (value - mean);
        return Math.sqrt(variance / (data.length - 1));
    }

    private static double[] numbers(NativeArray array) {
        if (array == null) return new double[0];
        int length = (int) array.getLength();
        double[] data = new double[length];
        int count = 0;
        for (int i = 0; i < length; i++) {
            Object value = array.get(i);
            if (value instanceof Number number) data[count++] = number.doubleValue();
            else if (value != null) {
                try {
                    data[count++] = Double.parseDouble(value.toString());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return count == length ? data : Arrays.copyOf(data, count);
    }

    private static double hash01(int cell, double seed) {
        long value = cell * 0x9E3779B97F4A7C15L ^ (long) (seed * 1319.0) * 0xC2B2AE3D27D4EB4FL;
        value ^= value >>> 33;
        value *= 0xFF51AFD7ED558CCDL;
        value ^= value >>> 33;
        return ((value >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
    }

    private static axelotol.util.animations.Easing easing(String name) {
        if (name == null) return Easings.LINEAR;
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "quadout", "quad" -> Easings.QUAD_OUT;
            case "cubicout", "cubic" -> Easings.CUBIC_OUT;
            case "expoin" -> Easings.EXPO_IN;
            case "expoout", "expo" -> Easings.EXPO_OUT;
            case "expoinout" -> Easings.EXPO_IN_OUT;
            case "sineout", "sine" -> Easings.SINE_OUT;
            case "backout", "back" -> Easings.BACK_OUT;
            default -> Easings.LINEAR;
        };
    }
}
