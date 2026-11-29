package axelotol.util.config.unit;

import com.google.gson.JsonElement;

import java.nio.file.Path;

public interface ConfigUnit {

    String id();

    String title();

    Path file();

    void load();

    boolean save();

    JsonElement export();

    void apply(JsonElement element);

    default void reset() {
    }

    default boolean partOfProfile() {
        return true;
    }

    default boolean isLoading() {
        return false;
    }
}
