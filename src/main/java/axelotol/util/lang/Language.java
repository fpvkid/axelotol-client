package axelotol.util.lang;

public enum Language {
    RU("Ru"),
    UA("Ua"),
    EN("En"),
    PL("Pl");

    public static final String[] NAMES = {"Ru", "Ua", "En", "Pl"};

    private static Language active = RU;

    private final String label;

    Language(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Language active() {
        return active;
    }

    public static void select(String label) {
        for (Language value : values()) {
            if (value.label.equalsIgnoreCase(label)) {
                active = value;
                return;
            }
        }
        active = RU;
    }
}
