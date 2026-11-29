package axelotol.modules.impl.render.cape;

public final class CapeMotion {
    public final CapeCloth cloth;
    private boolean ready;
    private double time, x, y, z;
    private float yaw;

    public CapeMotion(int id) {
        cloth = new CapeCloth(id);
    }

    public void update(double now, double px, double py, double pz, float angle, float phase, float stride, boolean sneak, boolean water) {
        double dt = now - time, dx = px - x, dy = py - y, dz = pz - z;
        if (ready && dt == 0) return;
        if (!ready || dt < 0 || dt > 0.25 || dx * dx + dy * dy + dz * dz > 16) {
            cloth.reset();
        } else {
            float turn = (angle - yaw) % 360f;
            if (turn > 180f) turn -= 360f;
            if (turn < -180f) turn += 360f;
            double radians = Math.toRadians(angle);
            float sin = (float) Math.sin(radians), cos = (float) Math.cos(radians);
            cloth.update((float) dt, (float) ((-dx * cos - dz * sin) / dt), (float) (-dy / dt),
                    (float) ((dx * sin - dz * cos) / dt), (float) (Math.toRadians(turn) / dt), phase, stride, sneak, water);
        }
        time = now;
        x = px;
        y = py;
        z = pz;
        yaw = angle;
        ready = true;
    }
}
