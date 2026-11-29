package axelotol.modules.impl.cosmetics.model;

import java.util.List;

final class HeadModels {
    private static final int INK = 0x253044, GOLD = 0xEDBE63, IVORY = 0xF5E8CD, CYAN = 0x69D9DC;

    static List<Look> all() {
        return List.of(visor(), kitsune(), samurai(), headphones(false), headphones(true));
    }

    private static Look head(String id, String name, Mesh.Builder mesh) {
        return new Look(id, name, Look.Bone.HEAD, mesh.build());
    }

    private static Look visor() {
        Mesh.Builder mesh = new Mesh.Builder().softBox(-4.5f, -6.2f, -4.8f, 9, 2.6f, 1.2f, INK)
                .box(-3.9f, -5.7f, -5.05f, 7.8f, 1.5f, 0.3f, 0x2B4A5E)
                .box(-3.5f, -5.25f, -5.3f, 7, 0.55f, 0.3f, CYAN)
                .box(-3.5f, -4.45f, -5.2f, 7, 0.2f, 0.2f, 0x3E8EA0);
        mesh.box(-4.6f, -6.0f, -4.5f, 0.5f, 2.2f, 8.5f, INK).box(4.1f, -6.0f, -4.5f, 0.5f, 2.2f, 8.5f, INK);
        return head("visor", "Техновизор", mesh);
    }

    private static Look kitsune() {
        Mesh.Builder mesh = new Mesh.Builder().softBox(-3.8f, -7.6f, -4.9f, 7.6f, 6.2f, 1.1f, IVORY)
                .box(-2.6f, -2.2f, -5.1f, 5.2f, 1.3f, 1.0f, IVORY).box(-1.4f, -3.3f, -5.8f, 2.8f, 1.5f, 1.2f, 0xF9F0DE)
                .gem(0, -2.8f, -6.1f, 0.55f, 0.8f, 0xB44550);
        for (int side : new int[]{-1, 1}) {
            mesh.tilt(side * 2.8f - 1, -10.4f, -4.6f, 2, 3.8f, 1.1f, side * 12, IVORY);
            mesh.tilt(side * 2.8f - 0.5f, -9.6f, -4.8f, 1, 2.5f, 0.3f, side * 12, 0xC44B56);
            mesh.tilt(side * 2.1f - 1, -5.4f, -5.1f, 2, 0.6f, 0.25f, side * -12, INK);
            mesh.tilt(side * 2.6f - 0.3f, -4.2f, -5.1f, 0.6f, 1.7f, 0.25f, side * 26, 0xC44B56);
        }
        mesh.gem(0, -6.6f, -5.1f, 0.65f, 1.8f, 0xC44B56);
        return head("kitsune", "Кицунэ", mesh);
    }

    private static Look samurai() {
        Mesh.Builder mesh = new Mesh.Builder().softBox(-4.7f, -8.4f, -4.7f, 9.4f, 2.0f, 9.4f, 0x28374B)
                .softBox(-3.6f, -10.1f, -3.5f, 7.2f, 1.9f, 7.0f, 0x354761)
                .box(-4.9f, -7.0f, -5.0f, 9.8f, 0.8f, 1.0f, 0xAE4A48)
                .box(-4.4f, -7.0f, 3.8f, 8.8f, 2.0f, 1.0f, INK);
        for (int side : new int[]{-1, 1}) {
            mesh.beam(side * 0.7f, -8.6f, -5, side * 3.6f, -12.2f, -4.7f, 0.8f, GOLD);
            mesh.beam(side * 3.6f, -12.2f, -4.7f, side * 4.3f, -13.4f, -4.4f, 0.45f, GOLD);
        }
        mesh.gem(0, -9.2f, -5.1f, 0.9f, 2.3f, GOLD);
        return head("samurai", "Самурай", mesh);
    }

    private static Look headphones(boolean cat) {
        int accent = cat ? 0xDEA1D5 : CYAN;
        Mesh.Builder mesh = new Mesh.Builder().softBox(-4.9f, -9.2f, -1.5f, 9.8f, 1.0f, 3.0f, INK)
                .box(-3.8f, -9.6f, -1.2f, 7.6f, 0.4f, 2.4f, cat ? 0xC68ACC : 0x61B8BA);
        for (int side : new int[]{-1, 1}) {
            mesh.box(side * 4.7f - 0.4f, -8.3f, -1.3f, 0.8f, 4.0f, 2.6f, INK);
            mesh.softBox(side * 5.1f - 0.8f, -5.6f, -2.2f, 1.6f, 3.6f, 4.4f, 0x38495E);
            mesh.box(side * 5.9f - 0.2f, -5.0f, -1.5f, 0.4f, 2.4f, 3.0f, accent);
            if (cat) {
                mesh.tilt(side * 3 - 1.05f, -12.6f, -1.1f, 2.1f, 3.8f, 2.2f, side * 16, INK);
                mesh.tilt(side * 3 - 0.6f, -12, -1.25f, 1.2f, 2.5f, 0.4f, side * 16, accent);
            }
        }
        return head(cat ? "catphones" : "headphones", cat ? "Астрокот" : "Наушники", mesh);
    }
}
