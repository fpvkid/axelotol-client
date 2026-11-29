package axelotol.util.auth;

import axelotol.util.config.storage.AxelotolPaths;

public final class AuthPasswords {
    private static final PasswordStore STORE = new PasswordStore(AxelotolPaths.data().resolve("autoauth"),
            PasswordStore.windows(), System::currentTimeMillis);

    private AuthPasswords() {}
    public static PasswordStore get() { return STORE; }

    public static void migrate() {
        try {
            PasswordMigration.migrate(AxelotolPaths.configs(), STORE);
            PasswordMigration.migrate(AxelotolPaths.backups(), STORE);
        } catch (java.io.IOException | IllegalStateException | IllegalArgumentException e) {
            axelotol.util.config.storage.StorageLog.warn("AutoAuth: не удалось завершить перенос паролей в защищённое хранилище");
        }
    }
}
