package axelotol.modules.impl.cosmetics.model;

import java.util.List;

public record Look(String id, String name, List<Part> parts) {
    public enum Bone { HEAD, BODY }
    public enum Motion { STILL, LEFT_WING, RIGHT_WING, TAIL, LEFT_FLAP, RIGHT_FLAP, STEP, COUNTER_STEP, LOOK }
    public record Part(Bone bone, Mesh mesh, float offsetX, float offsetY, float offsetZ, Motion motion) {
        public Part(Bone bone, Mesh mesh) {
            this(bone, mesh, 0, 0, 0, Motion.STILL);
        }
    }

    public Look {
        parts = List.copyOf(parts);
    }

    public Look(String id, String name, Bone bone, Mesh mesh) {
        this(id, name, List.of(new Part(bone, mesh)));
    }

    public Mesh icon() {
        Mesh.Builder builder = new Mesh.Builder();
        for (Part part : parts) builder.add(part.mesh, part.offsetX, part.offsetY, part.offsetZ);
        return builder.build();
    }
}
