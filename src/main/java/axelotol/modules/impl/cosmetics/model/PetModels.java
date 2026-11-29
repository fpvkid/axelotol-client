package axelotol.modules.impl.cosmetics.model;

import java.util.ArrayList;
import java.util.List;

final class PetModels {
    private static final int INK = 0x283047, CREAM = 0xF5E6CA;

    static List<Look> all() {
        return List.of(fox(), cat(), dragon(), owl(), axolotl(), bee(), panda(), mushroom(), slime(), ray());
    }

    private static void eyes(Mesh.Builder mesh, float spacing, float top, float front, int color) {
        for (int side : new int[]{-1, 1}) {
            mesh.box(side * spacing - 0.55f, top, front, 1.1f, 1.4f, 0.35f, color)
                    .box(side * spacing - 0.35f, top + 0.15f, front - 0.12f, 0.35f, 0.4f, 0.2f, 0xFFFFFF);
        }
    }

    private static List<Look.Part> parts(Mesh.Builder body, Mesh.Builder head, float neckY, float neckZ) {
        List<Look.Part> parts = new ArrayList<>();
        parts.add(new Look.Part(Look.Bone.BODY, body.build()));
        parts.add(new Look.Part(Look.Bone.HEAD, new Mesh.Builder().add(head.build(), 0, -neckY, -neckZ).build(),
                0, neckY, neckZ, Look.Motion.LOOK));
        return parts;
    }

    private static void leg(List<Look.Part> parts, float side, float top, float depth, float width, float length, int color, int paw, boolean opposite) {
        Mesh.Builder mesh = new Mesh.Builder().softBox(-width / 2, 0, -width / 2, width, length, width, color)
                .box(-width / 2 - 0.1f, length - 0.65f, -width / 2 - 0.5f, width + 0.2f, 0.8f, width + 0.5f, paw);
        for (int toe = 0; toe < 2; toe++) mesh.box(-width * 0.3f + toe * width * 0.45f, length - 0.25f,
                -width / 2 - 0.55f, 0.2f, 0.25f, 0.12f, CREAM);
        parts.add(new Look.Part(Look.Bone.BODY, mesh.build(), side, top, depth, opposite ? Look.Motion.COUNTER_STEP : Look.Motion.STEP));
    }

    private static Look fox() {
        Mesh.Builder body = new Mesh.Builder().softBox(-2.8f, -0.7f, -1, 5.6f, 4.7f, 6.5f, 0xD57C49)
                .box(-1.8f, -0.4f, -1.4f, 3.6f, 2.8f, 0.7f, CREAM)
                .box(-2.9f, 0, -1.1f, 5.8f, 0.7f, 2, 0x567F83).gem(0, 1, -1.7f, 0.55f, 1.2f, 0xEBC478);
        Mesh.Builder head = new Mesh.Builder().softBox(-3.5f, -5.4f, -4.8f, 7, 5.2f, 6, 0xE58D53)
                .box(-3.6f, -2.5f, -5, 7.2f, 2.2f, 1.2f, CREAM)
                .box(-1.8f, -1.9f, -6, 3.6f, 1.9f, 2.2f, CREAM).box(-0.7f, -2.1f, -6.3f, 1.4f, 0.9f, 0.8f, INK);
        eyes(head, 2, -3.9f, -5.05f, INK);
        for (int side : new int[]{-1, 1}) head.tilt(side * 2.7f - 1, -8.5f, -3.7f, 2, 3.5f, 2.4f, side * 12, 0x9C553F)
                .tilt(side * 2.7f - 0.6f, -7.8f, -3.9f, 1.2f, 2.3f, 0.5f, side * 12, CREAM)
                .tilt(side * 3.3f - 0.6f, -2.7f, -4.8f, 1.2f, 2, 2, side * -25, CREAM);
        List<Look.Part> parts = parts(body, head, -0.5f, -1.5f);
        for (int side : new int[]{-1, 1}) {
            leg(parts, side * 1.9f, 3.2f, 0.1f, 1.5f, 2.1f, 0xA05B40, 0x644843, side < 0);
            leg(parts, side * 1.9f, 3.2f, 4.5f, 1.5f, 2.1f, 0xA05B40, 0x644843, side > 0);
        }
        Mesh tail = new Mesh.Builder().beam(0, 0, 0, 0, -2, 5.5f, 3, 0xD57C49)
                .beam(0, -2, 5.5f, 0, -4.2f, 8.4f, 2.8f, CREAM).gem(0, -4.5f, 8.8f, 1.1f, 2.2f, CREAM).build();
        parts.add(new Look.Part(Look.Bone.BODY, tail, 0, 1.8f, 4.3f, Look.Motion.TAIL));
        return new Look("fox_pet", "Лисёнок", parts);
    }

    private static Look cat() {
        Mesh.Builder body = new Mesh.Builder().softBox(-2.6f, -0.3f, -1, 5.2f, 4.8f, 5.8f, 0x55597A)
                .box(-2.8f, 0.5f, -1.3f, 5.6f, 0.8f, 2, 0xBB6674).gem(0, 1.6f, -1.7f, 0.65f, 1.1f, 0xE4C178);
        Mesh.Builder head = new Mesh.Builder().softBox(-3.5f, -5.4f, -4, 7, 5.5f, 5.8f, 0x737597)
                .box(-1.7f, -1.7f, -4.3f, 3.4f, 1.9f, 1.1f, CREAM).box(-0.45f, -1.9f, -4.6f, 0.9f, 0.7f, 0.5f, 0xDFA2B3);
        eyes(head, 2, -3.8f, -4.25f, 0xB9D582);
        for (int side : new int[]{-1, 1}) {
            head.tilt(side * 2.6f - 1, -8.3f, -3.4f, 2, 3.2f, 2.3f, side * 10, 0x55597A)
                    .tilt(side * 2.6f - 0.6f, -7.7f, -3.6f, 1.2f, 2.2f, 0.4f, side * 10, 0xD49AAF);
            for (int stripe = 0; stripe < 2; stripe++) head.beam(side * 2.7f, -1.7f + stripe * 0.6f, -4.4f,
                    side * 4.5f, -2.1f + stripe, -4.4f, 0.17f, CREAM);
            for (int stripe = 0; stripe < 3; stripe++) body.box(side * 2.6f - 0.1f, 0.1f, 1 + stripe, 0.2f, 2, 0.45f, 0x9295B2);
        }
        List<Look.Part> parts = parts(body, head, -0.2f, -1.3f);
        for (int side : new int[]{-1, 1}) {
            leg(parts, side * 1.7f, 3.7f, -0.4f, 1.4f, 2, 0x737597, CREAM, side < 0);
            leg(parts, side * 1.7f, 3.7f, 3.8f, 1.4f, 2, 0x737597, CREAM, side > 0);
        }
        Mesh tail = new Mesh.Builder().beam(0, 0, 0, 3, -1, 2.3f, 1.2f, 0x55597A)
                .beam(3, -1, 2.3f, 3.7f, -4.2f, 2, 1.1f, 0x737597).box(3.1f, -5.2f, 1.4f, 1.2f, 1.5f, 1.2f, CREAM).build();
        parts.add(new Look.Part(Look.Bone.BODY, tail, 0, 3, 4, Look.Motion.TAIL));
        return new Look("cat_pet", "Котёнок", parts);
    }

    private static Look dragon() {
        Mesh.Builder body = new Mesh.Builder().softBox(-2.6f, -1, -0.5f, 5.2f, 5.5f, 6.2f, 0x4D8F88)
                .box(-1.6f, 0, -1, 3.2f, 4, 0.7f, 0xE8D7A2);
        Mesh.Builder head = new Mesh.Builder().softBox(-3.3f, -5.8f, -4, 6.6f, 5.2f, 6, 0x65AEA1)
                .box(-2.2f, -2.7f, -6, 4.4f, 2.3f, 3, 0x8BC6B0);
        eyes(head, 2.05f, -4.3f, -4.3f, 0xEDC36C);
        for (int side : new int[]{-1, 1}) head.beam(side * 2.3f, -5.4f, 0, side * 3.4f, -8.4f, 1, 0.8f, CREAM)
                .box(side * 1.4f - 0.25f, -2.9f, -6.1f, 0.5f, 0.4f, 0.3f, INK);
        for (int spike = 0; spike < 3; spike++) body.gem(0, -1.7f, 2 + spike * 1.6f, 0.7f, 2.2f, 0xA5C6C0)
                .box(-1.5f, 0.6f + spike, -1.1f, 3, 0.18f, 0.2f, 0xC9B981);
        List<Look.Part> parts = parts(body, head, -0.5f, -1.4f);
        for (int side : new int[]{-1, 1}) {
            leg(parts, side * 2, 3.5f, 0, 1.7f, 1.7f, 0x438279, CREAM, side < 0);
            Mesh.Builder wing = new Mesh.Builder().beam(0, 0, 0, side * 7.5f, -4, 0.4f, 0.65f, 0x386F75);
            Mesh.Point previous = new Mesh.Point(0, 0, 0);
            for (int rib = 0; rib < 4; rib++) {
                float endX = side * (2 + rib * 1.7f), endY = 4 - rib * 1.6f;
                Mesh.Point tip = new Mesh.Point(endX, endY, 1.2f);
                wing.triangle(previous, new Mesh.Point(side * 7.5f, -4, 0.4f), tip, rib % 2 == 0 ? 0x7F89B3 : 0xADB0D4)
                        .beam(side * 7.5f, -4, 0.4f, endX, endY, 1.2f, 0.35f, 0x386F75);
                previous = tip;
            }
            parts.add(new Look.Part(Look.Bone.BODY, wing.build(), side * 2, 0, 2.8f, side < 0 ? Look.Motion.LEFT_FLAP : Look.Motion.RIGHT_FLAP));
        }
        parts.add(new Look.Part(Look.Bone.BODY, new Mesh.Builder().beam(0, 0, 0, 0, -0.8f, 6, 1.7f, 0x4D8F88)
                .gem(0, -1.4f, 5.4f, 1, 2.4f, 0xA5C6C0).build(), 0, 2.3f, 4.8f, Look.Motion.TAIL));
        return new Look("dragon_pet", "Дракончик", parts);
    }

    private static Look owl() {
        Mesh.Builder body = new Mesh.Builder().softBox(-3.4f, -1.8f, -2.3f, 6.8f, 6.2f, 5.5f, 0x96745B)
                .box(-2.5f, -1, -2.8f, 5, 4.9f, 0.8f, CREAM);
        Mesh.Builder head = new Mesh.Builder().softBox(-3.8f, -6.3f, -2.9f, 7.6f, 5, 5.7f, 0xAE8C69).gem(0, -3, -4, 0.65f, 1.9f, 0xD7A65E);
        for (int side : new int[]{-1, 1}) head.box(side * 1.8f - 1.5f, -5.6f, -3.4f, 3, 3.1f, 0.7f, CREAM)
                .box(side * 1.8f - 1, -5.15f, -3.8f, 2, 2.2f, 0.4f, 0xC9A65A)
                .box(side * 1.8f - 0.45f, -4.9f, -4, 0.9f, 1.7f, 0.3f, INK)
                .box(side * 1.8f - 0.25f, -4.8f, -4.15f, 0.3f, 0.4f, 0.2f, CREAM)
                .tilt(side * 2.9f - 0.75f, -8, -1.4f, 1.5f, 2, 1.8f, side * 25, 0x856958);
        for (int row = 0; row < 3; row++) for (int side : new int[]{-1, 1}) body.gem(side * 1.1f, 0.3f + row * 1.15f, -3, 0.4f, 0.8f, 0xB49977);
        List<Look.Part> parts = parts(body, head, -1.5f, 0);
        for (int side : new int[]{-1, 1}) {
            leg(parts, side * 1.6f, 3.9f, -0.5f, 1.6f, 1, 0xB79151, 0xD7A65E, side < 0);
            Mesh.Builder wing = new Mesh.Builder();
            for (int feather = 0; feather < 4; feather++) wing.tilt(side * (feather * 0.65f + 0.6f) - 0.6f, feather * 0.4f, -0.8f + feather * 0.5f,
                    1.3f, 4.5f - feather * 0.35f, 1.2f, side * -25, feather % 2 == 0 ? 0x6F5760 : 0xB19072);
            parts.add(new Look.Part(Look.Bone.BODY, wing.build(), side * 3, -1.5f, 0, side < 0 ? Look.Motion.LEFT_FLAP : Look.Motion.RIGHT_FLAP));
        }
        return new Look("owl_pet", "Сова", parts);
    }

    private static Look axolotl() {
        Mesh.Builder body = new Mesh.Builder().softBox(-2.4f, -0.5f, -0.5f, 4.8f, 3.3f, 7.5f, 0xEBAAB8);
        Mesh.Builder head = new Mesh.Builder().softBox(-4, -3.7f, -4.3f, 8, 4.3f, 5.6f, 0xF4BFC8)
                .box(-2.7f, -0.3f, -4.5f, 5.4f, 0.4f, 0.3f, 0xC57491);
        eyes(head, 2.8f, -2.3f, -4.5f, INK);
        for (int side : new int[]{-1, 1}) for (int gill = 0; gill < 3; gill++) {
            head.beam(side * 3.8f, -2.6f + gill, -1.2f, side * 6.1f, -4.5f + gill * 2, -1.4f, 0.55f, 0xCE739B)
                    .box(side * 6.1f - 0.35f, -5 + gill * 2, -1.8f, 0.7f, 1.2f, 0.8f, 0xE796B6);
        }
        for (int spot = 0; spot < 4; spot++) body.box(0.4f, -0.6f, 1 + spot * 1.3f, 0.65f, 0.2f, 0.7f, 0xCC809F);
        List<Look.Part> parts = parts(body, head, 0, -1.2f);
        for (int side : new int[]{-1, 1}) {
            leg(parts, side * 2.7f, 2, 0.8f, 1.1f, 1.1f, 0xEBAAB8, 0xCE739B, side < 0);
            leg(parts, side * 2.7f, 2, 5.7f, 1.1f, 1.1f, 0xEBAAB8, 0xCE739B, side > 0);
        }
        Mesh tail = new Mesh.Builder().softBox(-1.2f, -0.4f, 0, 2.4f, 1.8f, 4, 0xEBAAB8)
                .box(-0.35f, -1.5f, 0.3f, 0.7f, 4, 5.3f, 0xD580A6).build();
        parts.add(new Look.Part(Look.Bone.BODY, tail, 0, 0.3f, 6.5f, Look.Motion.TAIL));
        return new Look("axolotl_pet", "Аксолотль", parts);
    }

    private static Look bee() {
        Mesh.Builder body = new Mesh.Builder().softBox(-3.4f, -3, -3.7f, 6.8f, 5.5f, 7.4f, 0xD9AC59)
                .box(-3.5f, -3.1f, -0.2f, 7, 5.7f, 1.2f, INK).box(-3.5f, -3.1f, 2, 7, 5.7f, 1.2f, INK)
                .box(-2.8f, -2.3f, -4, 5.6f, 2.7f, 0.6f, 0x526B7C).gem(0, 0, 4, 0.6f, 1.5f, 0xA5C4C9);
        eyes(body, 1.7f, -1.9f, -4.35f, 0x8BE1DB);
        for (int side : new int[]{-1, 1}) {
            body.beam(side * 1.8f, -3, -2.8f, side * 2.7f, -5.7f, -3, 0.4f, INK).gem(side * 2.7f, -5.9f, -3, 0.6f, 1.1f, 0x8BE1DB);
            for (int rivet = 0; rivet < 3; rivet++) body.box(side * 3.4f - 0.1f, -1, -2 + rivet * 2, 0.2f, 0.4f, 0.4f, CREAM);
        }
        List<Look.Part> parts = new ArrayList<>();
        parts.add(new Look.Part(Look.Bone.BODY, body.build()));
        for (int side : new int[]{-1, 1}) {
            for (int depth = 0; depth < 2; depth++) leg(parts, side * 2.7f, 2.1f, -1 + depth * 3, 0.55f, 1.5f, INK, 0xACB9B7, (side < 0) == (depth == 0));
            Mesh.Builder wing = new Mesh.Builder().softBox(side < 0 ? -6 : 0, -0.2f, -2.5f, 6, 0.4f, 4.5f, 0xC1E8E2)
                    .beam(0, 0, 0, side * 6, 0, 0, 0.25f, 0x83BABB);
            for (int vein = 0; vein < 3; vein++) wing.beam(side * (1 + vein * 1.5f), -0.3f, -2.4f, side * (2.5f + vein), -0.3f, 1.8f, 0.16f, 0x83BABB);
            parts.add(new Look.Part(Look.Bone.BODY, wing.build(), side * 2, -3, 0.6f, side < 0 ? Look.Motion.LEFT_FLAP : Look.Motion.RIGHT_FLAP));
        }
        return new Look("robo_bee", "Робопчела", parts);
    }

    private static Look panda() {
        Mesh.Builder body = new Mesh.Builder().softBox(-3.2f, -0.7f, -2, 6.4f, 6.4f, 5.5f, CREAM);
        Mesh.Builder head = new Mesh.Builder().softBox(-3.8f, -6, -3.7f, 7.6f, 5.7f, 6.2f, CREAM)
                .box(-1.7f, -2.5f, -4.2f, 3.4f, 2, 1.3f, 0xE0D4BC).box(-0.65f, -2.7f, -4.5f, 1.3f, 0.9f, 0.6f, INK);
        for (int side : new int[]{-1, 1}) head.box(side * 2.8f - 1.1f, -7.5f, -1.7f, 2.2f, 2.2f, 2.2f, INK)
                .tilt(side * 2.2f - 1.1f, -4.8f, -3.9f, 2.2f, 2.3f, 0.5f, side * 18, INK)
                .box(side * 2.2f - 0.35f, -4.2f, -4.5f, 0.7f, 0.9f, 0.3f, CREAM);
        List<Look.Part> parts = parts(body, head, -0.5f, 0);
        for (int side : new int[]{-1, 1}) {
            leg(parts, side * 2, 4.3f, -0.4f, 2.3f, 1.8f, INK, INK, side < 0);
            Mesh.Builder arm = new Mesh.Builder().softBox(-1.1f, 0, -1.2f, 2.2f, 3.9f, 2.7f, INK);
            if (side > 0) {
                arm.beam(0.3f, 4, -2, 0, -3, -2, 0.7f, 0x87AC76).tilt(-1, -2.6f, -2.2f, 2.7f, 0.7f, 0.8f, -30, 0x629467);
                for (int ring = 0; ring < 3; ring++) arm.box(-0.3f, -2 + ring * 2, -2.4f, 0.8f, 0.25f, 0.8f, 0xC0C585);
            }
            parts.add(new Look.Part(Look.Bone.BODY, arm.build(), side * 3.2f, 0.1f, -0.9f, side < 0 ? Look.Motion.COUNTER_STEP : Look.Motion.STEP));
        }
        return new Look("panda_pet", "Панда", parts);
    }

    private static Look mushroom() {
        Mesh.Builder body = new Mesh.Builder().softBox(-2.3f, -1.5f, -2.1f, 4.6f, 6.4f, 4.5f, 0xE6D8B8);
        Mesh.Builder cap = new Mesh.Builder().softBox(-5, -3.3f, -4.5f, 10, 2, 9, 0xCF6B65)
                .box(-4.2f, -5.5f, -3.8f, 8.4f, 2.4f, 7.6f, 0xE08073).box(-2.7f, -6.8f, -2.4f, 5.4f, 1.5f, 4.8f, 0xE69B80)
                .box(-3.1f, -5.7f, -3.95f, 1.9f, 1.4f, 0.3f, CREAM).box(1.6f, -4.8f, -3.95f, 1.4f, 1, 0.3f, CREAM)
                .box(2.5f, -6, -1.5f, 1.5f, 0.5f, 1.8f, CREAM).box(-1, -7, -1, 2, 0.35f, 1.8f, CREAM);
        eyes(body, 1.1f, 0.7f, -2.35f, INK);
        for (int ridge = 0; ridge < 7; ridge++) cap.box(-3.8f + ridge * 1.2f, -1.5f, -3.3f, 0.25f, 0.25f, 6.6f, 0xA95C5E);
        List<Look.Part> parts = parts(body, cap, -1.5f, 0);
        for (int side : new int[]{-1, 1}) {
            leg(parts, side * 1.3f, 4.5f, -0.8f, 1.4f, 1.1f, 0xCBB78F, 0x80946D, side < 0);
            parts.add(new Look.Part(Look.Bone.BODY, new Mesh.Builder().beam(0, 0, 0, side * 1.7f, 1.1f, -0.5f, 0.8f, 0xCBB78F).build(),
                    side * 2.1f, 1.6f, 0, side < 0 ? Look.Motion.COUNTER_STEP : Look.Motion.STEP));
        }
        return new Look("mushroom_pet", "Грибочек", parts);
    }

    private static Look slime() {
        Mesh.Builder body = new Mesh.Builder().softBox(-4, -3.5f, -3.4f, 8, 6.5f, 6.8f, 0x78BCA1)
                .box(-3.3f, -4.3f, -2.8f, 6.6f, 1, 5.6f, 0xA4D6B5).box(-3.2f, 2.5f, -2.8f, 6.4f, 1, 5.6f, 0x569F8E)
                .box(-2.9f, -2.5f, -3.7f, 1.1f, 1.8f, 0.35f, 0xD1EBC7).box(-1.5f, -2.5f, -3.7f, 0.6f, 0.6f, 0.35f, 0xD1EBC7)
                .box(-1.5f, 0.9f, -3.7f, 3, 0.4f, 0.35f, 0x315B5B).box(-1.6f, -5, -1, 3.2f, 0.6f, 2, 0xDCC275)
                .gem(0, -6, -0.6f, 0.75f, 2.6f, 0xEBDD9C);
        eyes(body, 2, -0.9f, -3.7f, 0x315B5B);
        for (int side : new int[]{-1, 1}) body.box(side * 2.7f - 0.4f, 0.5f, -3.75f, 0.8f, 0.55f, 0.2f, 0xB1D5A3)
                .box(side * 4 - 0.15f, -1.8f, 0.5f, 0.3f, 0.7f, 0.8f, 0xA4D6B5);
        return new Look("slime_pet", "Слизень", Look.Bone.BODY, body.build());
    }

    private static Look ray() {
        Mesh.Builder body = new Mesh.Builder().softBox(-2.2f, -1.8f, -3.2f, 4.4f, 2.7f, 7.5f, 0x697CAB)
                .box(-2.4f, 0.7f, -3.3f, 4.8f, 0.6f, 6.8f, 0xC5D6DB);
        eyes(body, 1.3f, -0.9f, -3.55f, INK);
        for (int star = 0; star < 3; star++) body.gem(0, -1.9f, -1 + star * 1.6f, 0.3f, 0.35f, CREAM);
        List<Look.Part> parts = new ArrayList<>();
        parts.add(new Look.Part(Look.Bone.BODY, body.build()));
        for (int side : new int[]{-1, 1}) {
            Mesh.Builder wing = new Mesh.Builder();
            for (int segment = 0; segment < 5; segment++) wing.box(side < 0 ? -segment * 1.6f - 2 : segment * 1.6f,
                    -1 + segment * 0.3f, -2.5f + segment * 0.45f, 2, 0.7f, 6 - segment * 0.8f, segment % 2 == 0 ? 0x7F90BE : 0xA0B4D0);
            wing.gem(side * 5, -0.1f, 0.3f, 0.55f, 0.7f, 0xE8D6A1);
            parts.add(new Look.Part(Look.Bone.BODY, wing.build(), side * 1.6f, 0, 0, side < 0 ? Look.Motion.LEFT_FLAP : Look.Motion.RIGHT_FLAP));
        }
        parts.add(new Look.Part(Look.Bone.BODY, new Mesh.Builder().beam(0, 0, 0, 0, -0.6f, 8, 0.55f, 0x839BB8)
                .gem(0, -0.6f, 8, 0.8f, 1.4f, 0xE8D6A1).build(), 0, 0, 3.8f, Look.Motion.TAIL));
        return new Look("star_ray", "Звёздный скат", parts);
    }
}
