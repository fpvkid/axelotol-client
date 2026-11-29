package axelotol.util.timer;

public class TimerManager {
    private static float value = 1.0f;

    public static void setTimer(float factor) {
        value = factor;
    }

    public static float getTimer() {
        return value;
    }

    public static void reset() {
        value = 1.0f;
    }
}
