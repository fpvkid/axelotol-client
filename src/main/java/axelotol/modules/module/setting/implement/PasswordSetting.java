package axelotol.modules.module.setting.implement;

import axelotol.util.auth.PasswordStore;

public final class PasswordSetting extends TextSetting {
    private final PasswordStore store;

    public PasswordSetting(String name, String description, PasswordStore store) {
        super(name, description);
        this.store = store;
    }

    @Override
    public String getText() { return store.get(""); }
    public long revision() { return store.revision(); }

    @Override
    public PasswordSetting setText(String text) {
        store.put("", text == null ? "" : text);
        markDirty();
        return this;
    }

    public void importLegacy(String text) {
        if (getText().isEmpty() && text != null && !text.isEmpty()) setText(text);
    }

    public static String mask(String text) {
        return "•".repeat(text.codePointCount(0, text.length()));
    }

    @Override
    public void captureDefault() {}

    @Override
    public void reset() {}

    @Override
    public boolean isModified() { return false; }
}
