package axelotol.util.config.impl;

import axelotol.util.config.storage.AxelotolPaths;

import java.nio.file.Path;

public final class ConfigPath {

    private ConfigPath() {
    }

    public static void init() {
        AxelotolPaths.init();
    }

    public static Path getRootDirectory() {
        return AxelotolPaths.root();
    }

    public static Path getConfigDirectory() {
        return AxelotolPaths.configs();
    }

    public static Path getProfileDirectory() {
        return AxelotolPaths.profiles();
    }

    public static Path getDataDirectory() {
        return AxelotolPaths.data();
    }

    public static Path getConfigFile() {
        return AxelotolPaths.activeConfig();
    }
}
