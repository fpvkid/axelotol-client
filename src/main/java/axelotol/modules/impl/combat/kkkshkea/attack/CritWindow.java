package axelotol.modules.impl.combat.kkkshkea.attack;

public final class CritWindow {
    private int positionAge = -1;
    private int movementAge = -1;

    public void sentPosition(int age, boolean falling) {
        positionAge = falling ? age : -1;
    }

    public void afterMove(int age, boolean falling) {
        movementAge = falling && positionAge == age ? age : -1;
        positionAge = -1;
    }

    public boolean ready(int age, boolean currentTickOnly, boolean falling, boolean sprinting, float charge) {
        long elapsed = (long) age - movementAge;
        return movementAge >= 0 && elapsed >= 0 && elapsed <= (currentTickOnly ? 0 : 1)
                && falling && !sprinting && charge >= 1.0f;
    }

    public void reset() {
        positionAge = -1;
        movementAge = -1;
    }
}
