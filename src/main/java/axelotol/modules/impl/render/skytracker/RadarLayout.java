package axelotol.modules.impl.render.skytracker;

final class RadarLayout {
    static final float GAP = 22.5f;
    private final Mark[] marks = new Mark[16];
    int size, overhead;

    RadarLayout() {
        for (int i = 0; i < marks.length; i++) marks[i] = new Mark();
    }

    void clear() {
        size = overhead = 0;
    }

    void add(int index, float angle, boolean above) {
        if (above) {
            overhead++;
            return;
        }
        int nearest = -1;
        float gap = Float.MAX_VALUE;
        for (int i = 0; i < size; i++) {
            float delta = Math.abs(SkyMath.wrap(angle - marks[i].angle));
            if (delta < gap) {
                gap = delta;
                nearest = i;
            }
        }
        if (gap < GAP || size == marks.length) {
            marks[nearest].count++;
            return;
        }
        Mark mark = marks[size++];
        mark.index = index;
        mark.angle = SkyMath.wrap(angle);
        mark.count = 1;
    }

    Mark get(int index) {
        return marks[index];
    }

    static final class Mark {
        int index, count;
        float angle;
    }
}
