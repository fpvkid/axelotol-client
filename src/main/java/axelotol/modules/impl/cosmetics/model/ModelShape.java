package axelotol.modules.impl.cosmetics.model;

public record ModelShape(float reach, float foot, float height) {
    public static ModelShape of(Look look) {
        float reach = 0, top = 0, bottom = 0;
        for (Look.Part part : look.parts()) {
            float offset = length(part.offsetX(), part.offsetY(), part.offsetZ());
            for (Mesh.Face face : part.mesh().faces()) {
                for (Mesh.Point point : new Mesh.Point[]{face.first(), face.second(), face.third(), face.fourth()}) {
                    reach = Math.max(reach, offset + length(point.px(), point.py(), point.pz()));
                    top = Math.min(top, point.py() + part.offsetY());
                    bottom = Math.max(bottom, point.py() + part.offsetY());
                }
            }
        }
        return new ModelShape(reach / 16, bottom / 16, (bottom - top) / 16);
    }

    private static float length(float horizontal, float vertical, float depth) {
        return (float) Math.sqrt(horizontal * horizontal + vertical * vertical + depth * depth);
    }
}
