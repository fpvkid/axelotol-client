package axelotol.util.auth;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AuthFlow {
    private static final Pattern COMMAND = Pattern.compile("(?<![\\w/])/(?:[a-z0-9_]+:)?(login|log|l|signin|register|reg|signup|confirm)(?=$|\\s|[<\\[])");
    private static final Pattern ARGUMENT = Pattern.compile("<[^>]+>|\\[[^]]+]");
    private static final Pattern PLAYER = Pattern.compile("^(?:\\[[^]]+]\\s*){0,3}([a-z0-9_]{1,16})\\s*(?:»|:|>)\\s+.+");
    private static final Pattern WAIT = Pattern.compile("(\\d{1,2})\\s*(?:сек|sec|second|с\\b|s\\b)");
    public enum Signal { NONE, DONE, WRONG, FORMAT, CHALLENGE, LIMIT }
    public record Request(String command, boolean register, boolean twice) {
        public String withPassword(String password) {
            if (!validPassword(password)) throw new IllegalArgumentException("Недопустимый пароль");
            return command + " " + password + (twice ? " " + password : "");
        }
    }

    private Request pending, last;
    private long sendAt, lastSend, blockedUntil;
    private int attempts;
    private boolean done, paused, challenge, limited, registered;

    public void reset() {
        pending = last = null;
        sendAt = lastSend = blockedUntil = 0;
        attempts = 0;
        done = paused = challenge = limited = registered = false;
    }

    public boolean done() { return done; }
    public boolean registered() { return registered; }
    public boolean watching() { return !done || registered; }
    public boolean paused() { return paused; }
    public int attempts() { return attempts; }
    public void pause() { paused = true; pending = null; }

    public Signal accept(String raw, long now) {
        String text = normalize(raw);
        if (text.isEmpty() || playerMessage(text)) return Signal.NONE;
        if (done) {
            Request next = registered ? parse(text, null) : null;
            if (next == null || next.register) return Signal.NONE;
            done = registered = false;
            attempts = 0;
            lastSend = 0;
        }
        boolean registration = contains(text, "успешно зарегистр", "регистрация успешна", "successfully registered", "registration successful");
        if (registration || contains(text, "успешно вош", "успешно авториз", "авторизация успешна",
                "вход выполнен", "вы вошли", "уже авторизован", "сессия продолжена",
                "successfully logged", "login successful",
                "already logged in", "already authenticated", "you are now logged in", "erfolgreich angemeldet")) {
            Request next = registration ? parse(text, null) : null;
            if (next != null && !next.register) {
                pending = next;
                attempts = 0;
                lastSend = 0;
                sendAt = now + 450;
                return Signal.NONE;
            }
            done = true;
            registered = registration;
            pending = null;
            return Signal.DONE;
        }
        if (paused) return Signal.NONE;
        if (attempts > 0 && contains(text, "неверный пароль", "неправильный пароль", "ошибка пароля",
                "пароль невер", "пароль не вер", "пароль неправиль", "wrong password", "incorrect password",
                "invalid password", "password is incorrect", "password is wrong", "falsches passwort", "nieprawidłowe hasło")) {
            pending = null;
            paused = true;
            return Signal.WRONG;
        }
        if (attempts > 0 && contains(text, "слишком корот", "слишком длин", "пароли не совпад", "недопустим",
                "password too short", "password too long", "passwords do not match", "passwords don't match",
                "password must", "пароль должен")) {
            pending = null;
            paused = true;
            return Signal.FORMAT;
        }
        if (contains(text, "слишком часто", "подождите", "подожди", "too many attempts", "please wait", "wait before")) {
            Matcher wait = WAIT.matcher(text);
            blockedUntil = Math.max(blockedUntil, now + (wait.find() ? Math.clamp(Integer.parseInt(wait.group(1)), 2, 30) * 1000L : 4000L));
            return Signal.NONE;
        }
        if (contains(text, "captcha", "капч", "2fa", "two-factor", "двухфактор", "authenticator",
                "verification code", "код подтверждения", "код из приложения", "e-mail", "email")) {
            pending = null;
            if (challenge) return Signal.NONE;
            challenge = true;
            return Signal.CHALLENGE;
        }
        Request request = parse(text, last);
        if (request == null && last != null && last.register && contains(text, "already registered", "уже зарегистр")) {
            request = new Request("login", false, false);
        }
        if (request == null) return Signal.NONE;
        challenge = false;
        if (attempts >= 3) {
            pending = null;
            if (limited) return Signal.NONE;
            limited = true;
            return Signal.LIMIT;
        }
        if (!request.equals(pending)) {
            pending = request;
            long delay = attempts == 0 ? 450L : attempts == 1 ? 2200L : 4000L;
            sendAt = Math.max(now + 450L, attempts == 0 ? 0 : lastSend + delay);
        }
        return Signal.NONE;
    }

    public Request take(long now) {
        if (done || paused || pending == null || now < Math.max(sendAt, blockedUntil) || attempts >= 3) return null;
        Request request = pending;
        pending = null;
        last = request;
        lastSend = now;
        attempts++;
        return request;
    }

    public void retry(long now) {
        Request request = last;
        reset();
        if (request == null) return;
        pending = request;
        sendAt = now + 450L;
    }

    static Request parse(String text, Request previous) {
        Matcher command = COMMAND.matcher(text);
        if (command.find()) {
            String name = command.group(1), syntax = text.substring(command.end());
            boolean register = name.equals("register") || name.equals("reg") || name.equals("signup");
            if (name.equals("confirm") && (previous == null || !previous.register || !hasPassword(syntax))) return null;
            int args = 0;
            Matcher argument = ARGUMENT.matcher(syntax);
            while (argument.find()) {
                if (!hasPassword(argument.group()) && !contains(argument.group(), "confirm", "повтор", "подтвер")) return null;
                args++;
            }
            boolean twice = register && (args > 1 || args == 0 && (confirm(syntax) || passwords(syntax) != 1));
            return new Request(command.group().substring(1), register, twice);
        }
        if (previous != null && previous.register && confirm(text) && hasPassword(text)) {
            return new Request(previous.command, true, true);
        }
        if (contains(text, "зарегистрируйтесь", "зарегистрируйся", "придумайте пароль", "придумай пароль", "please register")) {
            return new Request("register", true, true);
        }
        if (contains(text, "авторизуйтесь", "авторизуйся", "введите пароль", "введи пароль", "войдите в аккаунт",
                "please login", "please log in", "enter your password", "not logged in", "nicht eingeloggt")) {
            return new Request("login", false, false);
        }
        return null;
    }

    public static boolean validPassword(String password) {
        return password != null && !password.isEmpty() && password.length() <= 128
                && password.codePoints().noneMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c) || Character.getType(c) == Character.FORMAT);
    }

    private static boolean hasPassword(String text) {
        return contains(text, "парол", "password", "passwd", "pass", "pwd", "passwort", "hasło", "haslo", "senha");
    }

    private static int passwords(String text) {
        Matcher words = Pattern.compile("парол[\\p{L}]*|password|passwd|passwort|pass|pwd|hasło|haslo|senha").matcher(text);
        int count = 0;
        while (words.find()) count++;
        return count;
    }

    private static boolean confirm(String text) {
        return contains(text, "повтор", "подтверд", "подтвержд", "еще раз", "дважды", "confirm", "repeat", "again");
    }

    private static boolean playerMessage(String text) {
        if (text.matches("^<[^>]{1,32}>\\s+.*")) return true;
        Matcher player = PLAYER.matcher(text);
        return player.matches() && !contains(player.group(1), "auth", "login", "register", "system", "server", "usage", "error", "notice", "disconnect", "security");
    }

    private static boolean contains(String text, String... words) {
        for (String word : words) if (text.contains(word)) return true;
        return false;
    }

    private static String normalize(String text) {
        if (text == null) return "";
        return Normalizer.normalize(text, Normalizer.Form.NFKC).replaceAll("§[0-9a-fk-orxA-FK-ORX]", "")
                .replaceAll("[\\p{Cf}]", "").replace('ё', 'е').replaceAll("\\s+", " ").strip().toLowerCase(Locale.ROOT);
    }
}
