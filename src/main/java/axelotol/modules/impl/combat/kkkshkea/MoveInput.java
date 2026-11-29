package axelotol.modules.impl.combat.kkkshkea;

public record MoveInput(int forward, int sideways) {
    public static MoveInput rotate(int forward, int sideways, float cameraYaw, float moveYaw) {
        if (forward == 0 && sideways == 0) return new MoveInput(0, 0);
        double direction = Math.atan2(sideways, forward) - Math.toRadians(cameraYaw - moveYaw);
        double snapped = Math.round(direction / (Math.PI / 4)) * (Math.PI / 4);
        return new MoveInput((int) Math.round(Math.cos(snapped)), (int) Math.round(Math.sin(snapped)));
    }
}
