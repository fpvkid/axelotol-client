package axelotol.modules.impl.cosmetics.model;

import java.util.List;
import java.util.stream.Stream;

public final class Models {
    public static final List<Look> HEADS = HeadModels.all();
    public static final List<Look> PETS = PetModels.all();

    private Models() {}

    public static Look find(List<Look> models, String name) {
        for (Look model : models) if (model.name().equals(name)) return model;
        return null;
    }

    public static Stream<Look> all() {
        return Stream.of(HEADS, PETS).flatMap(List::stream);
    }
}
