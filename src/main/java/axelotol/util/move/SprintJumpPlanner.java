package axelotol.util.move;

public final class SprintJumpPlanner {
    private SprintJumpPlanner() {}

    public static boolean shouldJump(double forwardVelocity, double sprintSpeed, double slipperiness, double jumpVelocity) {
        if (!Double.isFinite(forwardVelocity) || !Double.isFinite(sprintSpeed)
                || slipperiness <= 0 || jumpVelocity <= 0) return false;
        int flight = flightTicks(jumpVelocity);
        int ticks = flight * 3;
        double acceleration = sprintSpeed * .21600002 / (slipperiness * slipperiness * slipperiness) * .98;
        double friction = slipperiness * .91;
        double running = forwardVelocity, jumping = forwardVelocity;
        double runDistance = 0, jumpDistance = 0;
        for (int tick = 0; tick < ticks; tick++) {
            running += acceleration;
            runDistance += running;
            running *= friction;
            boolean launch = tick % flight == 0;
            if (launch) jumping += .2;
            jumping += launch ? acceleration : .026 * .98;
            jumpDistance += jumping;
            jumping *= launch ? friction : .91;
        }
        return jumpDistance > runDistance * 1.02;
    }

    private static int flightTicks(double velocity) {
        double height = 0;
        for (int tick = 1; tick < 80; tick++) {
            height += velocity;
            if (height <= 0) return tick;
            velocity = (velocity - .08) * .98;
        }
        return 80;
    }
}
