package axelotol.util.config.unit;

import com.google.gson.JsonElement;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.storage.StorageLog;

import java.nio.file.Path;

public abstract class JsonConfigUnit implements ConfigUnit {

    private final String id;
    private final String title;
    private final JsonStore store;

    private volatile boolean loading;
    private volatile boolean dirty;

    protected JsonConfigUnit(String id, String title, Path file) {
        this.id = id;
        this.title = title;
        this.store = new JsonStore(file);
        ConfigRegistry.register(this);
    }

    @Override
    public final String id() {
        return id;
    }

    @Override
    public final String title() {
        return title;
    }

    @Override
    public final Path file() {
        return store.file();
    }

    protected final JsonStore store() {
        return store;
    }

    @Override
    public final boolean isLoading() {
        return loading;
    }

    public final boolean isDirty() {
        return dirty;
    }

    public final void markDirty() {
        if (!loading && !axelotol.util.panic.SelfDestructGuard.isActive()) {
            dirty = true;
            axelotol.util.config.ConfigSystem system = axelotol.util.config.ConfigSystem.getInstance();
            if (system != null) {
                system.markDirty();
            }
        }
    }

    @Override
    public void load() {
        JsonElement element = store.read();
        if (element == null) {
            StorageLog.debug(id + ": файл отсутствует, остаюсь на значениях по умолчанию");
            return;
        }
        loading = true;
        try {
            apply(element);
            dirty = false;
            StorageLog.debug(id + ": загружен из " + AxelotolPaths.describe(store.file()));
        } catch (Exception exception) {
            StorageLog.error(id + ": разбор не удался", exception);
        } finally {
            loading = false;
        }
    }

    @Override
    public boolean save() {
        if (loading || axelotol.util.panic.SelfDestructGuard.isActive()) {
            return false;
        }
        JsonElement element;
        try {
            element = export();
        } catch (Exception exception) {
            StorageLog.error(id + ": сериализация не удалась", exception);
            return false;
        }
        if (element == null) {
            return false;
        }
        boolean written = store.write(element);
        if (written) {
            dirty = false;
        }
        return written;
    }

    public final boolean saveIfDirty() {
        return dirty && save();
    }

    protected final void withLoading(Runnable action) {
        loading = true;
        try {
            action.run();
        } finally {
            loading = false;
        }
    }
}
