package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.Box;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.item.ItemRender;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class HolyTntAlert extends AbstractHudElement {

    private static final float WIDTH = 100f;
    private static final float HEIGHT = 26f;
    private static final double REACH = 128.0;
    private static final TypeFilter<Entity, Entity> ENTITIES = TypeFilter.instanceOf(Entity.class);
    private static final Pattern FORMATTING = Pattern.compile("§[0-9a-fk-or]");
    private final ItemStack icon = new ItemStack(Items.TNT);

    private double distance = 0.0;
    private float fuse = 0.0f;
    private String alertTitle = "Динамит Б";
    private boolean inDanger = false;
    private String distanceText = "0.0 м";
    private String fuseText = "0.0 с";
    private final List<Entity> entityBuffer = new ArrayList<>();
    private final List<Entity> nameBuffer = new ArrayList<>();

    public HolyTntAlert() {
        super("HolyTnt", Anchor.TOP_RIGHT, 16, 48, (int) WIDTH, (int) HEIGHT, true);
        stopAnimation();
    }

    @Override
    public boolean visible() {
        return shouldShow();
    }

    @Override
    public void tick() {
        if (mc.world == null || mc.player == null) {
            inDanger = false;
            updateVisibility(isChat(mc.currentScreen));
            return;
        }

        Hud hud = Hud.getInstance();
        if (hud == null || !hud.isState() || !hud.holyTntAlert.isValue()) {
            inDanger = false;
            updateVisibility(false);
            return;
        }

        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        entityBuffer.clear();
        mc.world.collectEntitiesByType(ENTITIES,
                new Box(px - REACH, py - REACH, pz - REACH, px + REACH, py + REACH, pz + REACH),
                e -> e != mc.player, entityBuffer);

        double closestDist = Double.MAX_VALUE;
        Entity closest = null;
        for (int i = 0, n = entityBuffer.size(); i < n; i++) {
            Entity entity = entityBuffer.get(i);
            double dist = entity.squaredDistanceTo(mc.player);
            if (!(dist <= REACH * REACH && dist < closestDist)) continue;
            if (!(entity instanceof TntEntity) && !isDynamiteB(entity.getCustomName() == null ? null : entity.getCustomName().getString())) continue;
            closestDist = dist;
            closest = entity;
        }
        entityBuffer.clear();
        inDanger = closest != null;
        if (closest != null) {
            boolean isB = isDynamiteB(closest.getCustomName() == null ? null : closest.getCustomName().getString());
            if (!isB && closest instanceof TntEntity) {
                Entity target = closest;
                mc.world.collectEntitiesByType(ENTITIES, closest.getBoundingBox().expand(2.0),
                        candidate -> candidate != target && candidate.hasCustomName() && candidate.getCustomName() != null, nameBuffer);
                for (int i = 0; i < nameBuffer.size(); i++) {
                    if (isDynamiteB(nameBuffer.get(i).getCustomName().getString())) {
                        isB = true;
                        break;
                    }
                }
                nameBuffer.clear();
            }
            double nextDistance = Math.sqrt(closestDist);
            float nextFuse = closest instanceof TntEntity tnt ? Math.max(0, tnt.getFuse()) / 20.0f : 0f;
            if (nextDistance != distance) distanceText = detail(true, nextDistance);
            if (nextFuse != fuse) fuseText = String.format(Locale.ROOT, "%.1f с", nextFuse);
            distance = nextDistance;
            fuse = nextFuse;
            alertTitle = isB ? "Динамит Б" : "Динамит";
        }

        updateVisibility(inDanger || isChat(mc.currentScreen));
    }

    static boolean isDynamiteB(String raw) {
        if (raw == null || raw.isEmpty()) return false;
        String s = FORMATTING.matcher(raw).replaceAll("").toLowerCase(Locale.ROOT).trim();
        boolean hasTnt = s.contains("динамит") || s.contains("tnt") || s.contains("dynamite");
        boolean hasB = s.contains("[б]") || s.contains("(б)") || s.contains(" б") || s.contains("-б")
                || s.contains("[b]") || s.contains("(b)") || s.contains(" b") || s.contains("-b");
        return hasTnt && hasB;
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;
        boolean idle = isChatEditMode() && !inDanger;
        String title = idle ? "Динамит Б" : alertTitle;
        float left = getX(), top = getY();
        size(WIDTH, HEIGHT);
        HudKit.plate(left, top, WIDTH, HEIGHT, alpha);
        ItemRender.drawBlockItem(context, icon, left + 4f, top + 5f, 1f, alpha / 255f);
        float textX = left + 25f;
        HudKit.row(title, textX, top + 3f, 10f, HudKit.TEXT, UiTheme.text(alpha));
        HudKit.row(idle ? detail(false, distance) : distanceText, textX, top + 13f, 10f,
                idle ? HudKit.LABEL : HudKit.META, UiTheme.textFaint(alpha));
        if (!idle && fuse > 0.05f) {
            HudKit.rightRow(fuseText, left + WIDTH - HudKit.PAD,
                    top + 13f, 10f, HudKit.META, fuse <= 2f ? UiTheme.warn(alpha) : UiTheme.textDim(alpha));
        }
    }

    static String detail(boolean active, double distance) {
        return active ? String.format(Locale.ROOT, "%.1f м", distance) : "Нет активного динамита";
    }

    @Override
    public String getDisplayName() {
        return "Динамит Б";
    }
}
