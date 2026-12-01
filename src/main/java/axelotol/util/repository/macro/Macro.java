package axelotol.util.repository.macro;

public record Macro(String name, String message, int key, boolean letterByLetter, String speed) {
    public Macro(String name, String message, int key) {
        this(name, message, key, true, "Средне");
    }
}
