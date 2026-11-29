package axelotol.util.config.impl.blockesp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

public final class BlockESPConfig extends JsonConfigUnit {

    private static BlockESPConfig instance;

    private final Set<String> blocks = new CopyOnWriteArraySet<>();

    private BlockESPConfig() {
        super("blockesp", "Блоки BlockESP", AxelotolPaths.data("blockesp.json"));
    }

    public static synchronized BlockESPConfig getInstance() {
        if (instance == null) {
            instance = new BlockESPConfig();
        }
        return instance;
    }

    public Set<String> getBlocks() {
        return blocks;
    }

    public List<String> getBlockList() {
        return new ArrayList<>(blocks);
    }

    public int size() {
        return blocks.size();
    }

    public boolean hasBlock(String block) {
        return block != null && blocks.contains(block);
    }

    public void addBlock(String block) {
        if (block == null || block.isBlank()) {
            return;
        }
        if (blocks.add(block)) {
            markDirty();
        }
    }

    public void addBlockAndSave(String block) {
        addBlock(block);
        save();
    }

    public boolean removeBlock(String block) {
        if (block == null) {
            return false;
        }
        boolean removed = blocks.remove(block);
        if (removed) {
            markDirty();
        }
        return removed;
    }

    public boolean removeBlockAndSave(String block) {
        boolean removed = removeBlock(block);
        if (removed) {
            save();
        }
        return removed;
    }

    public void clear() {
        if (!blocks.isEmpty()) {
            blocks.clear();
            markDirty();
        }
    }

    public void clearAndSave() {
        clear();
        save();
    }

    @Override
    public JsonElement export() {
        JsonArray array = new JsonArray();
        for (String block : blocks) {
            array.add(block);
        }
        return array;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonArray()) {
            return;
        }
        blocks.clear();
        for (JsonElement entry : element.getAsJsonArray()) {
            if (entry.isJsonPrimitive()) {
                String value = entry.getAsString();
                if (!value.isBlank()) {
                    blocks.add(value);
                }
            }
        }
    }

    @Override
    public void reset() {
        clear();
    }
}
