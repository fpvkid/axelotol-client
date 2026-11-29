package axelotol.modules.impl.render.opt;

public final class OptConfig {
    public static volatile boolean active;
    public static volatile int level;
    public static volatile boolean wallCull;
    public static volatile boolean smartLeaves;
    public static volatile boolean entityLod;
    public static volatile boolean particleBudget;
    public static volatile boolean tickThrottle;
    public static volatile boolean bgFpsCap;
    public static volatile boolean stripVeg;
    public static volatile boolean stripArmorStands;
    public static volatile boolean stripDamage;

    public static volatile double itemLodDistSq = 784.0;
    public static volatile double xpLodDistSq = 400.0;
    public static volatile double decorLodDistSq = 784.0;
    public static volatile double beLodDistSq = 1936.0;
    public static volatile double shadowDistSq = 196.0;
    public static volatile double stackMergeDistSq = 64.0;
    public static volatile double particleDistSq = 676.0;
    public static volatile int particleTickCap = 96;
    public static volatile int ambientTickDiv = 4;
    public static volatile int atlasTickDiv = 2;

    private OptConfig() {}

    public static void apply(boolean on, int lvl, boolean wall, boolean leaves, boolean lod,
                             boolean particles, boolean ticks, boolean bgCap,
                             boolean veg, boolean stands, boolean dmg) {
        active = on;
        level = lvl;
        wallCull = on && wall;
        smartLeaves = on && leaves;
        entityLod = on && lod;
        particleBudget = on && particles;
        tickThrottle = on && ticks;
        bgFpsCap = on && bgCap;
        stripVeg = on && (veg || lvl >= 2);
        stripArmorStands = on && (stands || lvl >= 2);
        stripDamage = on && (dmg || lvl >= 2);
        if (lvl == 0) {
            itemLodDistSq = 28.0 * 28.0;
            xpLodDistSq = 20.0 * 20.0;
            decorLodDistSq = 28.0 * 28.0;
            beLodDistSq = 44.0 * 44.0;
            shadowDistSq = 14.0 * 14.0;
            stackMergeDistSq = 8.0 * 8.0;
            particleDistSq = 26.0 * 26.0;
            particleTickCap = 96;
            ambientTickDiv = 4;
            atlasTickDiv = 2;
        } else if (lvl == 1) {
            itemLodDistSq = 20.0 * 20.0;
            xpLodDistSq = 14.0 * 14.0;
            decorLodDistSq = 18.0 * 18.0;
            beLodDistSq = 30.0 * 30.0;
            shadowDistSq = 0.0;
            stackMergeDistSq = 0.0;
            particleDistSq = 18.0 * 18.0;
            particleTickCap = 48;
            ambientTickDiv = 10;
            atlasTickDiv = 4;
        } else {
            itemLodDistSq = 16.0 * 16.0;
            xpLodDistSq = 10.0 * 10.0;
            decorLodDistSq = 12.0 * 12.0;
            beLodDistSq = 22.0 * 22.0;
            shadowDistSq = 0.0;
            stackMergeDistSq = 0.0;
            particleDistSq = 14.0 * 14.0;
            particleTickCap = 24;
            ambientTickDiv = 0;
            atlasTickDiv = 0;
        }
    }
}
