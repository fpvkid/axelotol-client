package axelotol.modules.impl.misc;

import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.OverlayMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.McRenderEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.PasswordSetting;
import axelotol.screens.hud.NotificationCenter;
import axelotol.screens.menu.AuthPasswordScreen;
import axelotol.util.auth.AuthFlow;
import axelotol.util.auth.AuthPasswords;
import axelotol.util.auth.PasswordStore;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

@FunctionRegister(name = "AutoAuth", category = ModuleCategory.MISC, description = "Автоматический вход и регистрация на сервере")
public class AutoAuth extends ModuleStructure {
    private final PasswordStore passwords = AuthPasswords.get();
    private final PasswordSetting password = new PasswordSetting("Пароль", "Общий пароль; отдельный пароль сервера имеет приоритет", passwords);
    private final Queue<String> inbox = new ConcurrentLinkedQueue<>();
    private final AuthFlow flow = new AuthFlow();
    private volatile boolean joined;
    private Object connection;
    private String scope = "", server = "", player = "", editorReason;
    private long editorAt, revision, checkedAt;
    private int ticks;
    private boolean storageError;
    private AuthPasswordScreen editor;

    public AutoAuth() {
        super();
        settings(password);
    }

    @Override
    public void activate() { reset(); }

    @Override
    public void deactivate() {
        reset();
        passwords.clearCache();
        if (editor != null && mc.currentScreen == editor) editor.close();
        editor = null;
    }

    private void reset() {
        flow.reset();
        inbox.clear();
        connection = null;
        scope = server = player = "";
        editorReason = null;
        joined = storageError = false;
        revision = passwords.revision();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getType() != PacketEvent.Type.RECEIVE) return;
        if (event.getPacket() instanceof GameJoinS2CPacket) {
            inbox.clear();
            joined = true;
            return;
        }
        String text = switch (event.getPacket()) {
            case GameMessageS2CPacket packet -> packet.content().getString();
            case TitleS2CPacket packet -> packet.text().getString();
            case SubtitleS2CPacket packet -> packet.text().getString();
            case OverlayMessageS2CPacket packet -> packet.text().getString();
            case DisconnectS2CPacket packet -> packet.reason().getString();
            default -> null;
        };
        if (text != null && inbox.size() < 64) inbox.offer(text);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        update();
    }

    @EventHandler
    public void onFrame(McRenderEvent event) {
        if (mc.player == null && System.currentTimeMillis() - checkedAt >= 50) update();
    }

    private void update() {
        long now = System.currentTimeMillis();
        checkedAt = now;
        var network = mc.getNetworkHandler();
        if (network == null && connection != null) {
            connection = null;
            passwords.clearCache();
        }
        if (network != null && (joined || network != connection || scope.isEmpty() && mc.getCurrentServerEntry() != null)) {
            joined = false;
            connection = network;
            flow.reset();
            storageError = false;
            editorReason = null;
            if (editor != null && mc.currentScreen == editor) editor.close();
            var entry = mc.getCurrentServerEntry();
            server = entry == null ? "" : entry.address;
            player = mc.getSession().getUsername();
            scope = server.isEmpty() ? "" : PasswordStore.scope(server, player);
            revision = passwords.revision();
        }
        if (scope.isEmpty()) { inbox.clear(); return; }
        if (revision != passwords.revision()) {
            revision = passwords.revision();
            storageError = false;
            if (flow.paused()) flow.retry(now);
        }
        String text;
        while ((text = inbox.poll()) != null) consume(text, now);
        if (network != null && mc.player != null && flow.watching() && ++ticks % 10 == 0) {
            for (var bar : mc.inGameHud.getBossBarHud().bossBars.values()) consume(bar.getName().getString(), now);
        }
        if (editorReason != null && now >= editorAt && !(mc.currentScreen instanceof AuthPasswordScreen)) {
            openEditor(editorReason);
            editorReason = null;
        }
        if (network == null || mc.player == null || mc.currentScreen instanceof AuthPasswordScreen || storageError) return;
        AuthFlow.Request request = flow.take(now);
        if (request == null) return;
        try {
            String secret = passwords.get(scope);
            if (secret.isEmpty()) secret = passwords.get("");
            if (secret.isEmpty()) { ask("Пароль для входа", now); return; }
            network.sendChatCommand(request.withPassword(secret));
        } catch (IllegalStateException e) {
            flow.pause();
            storageError = true;
            NotificationCenter.get().error("AutoAuth: не удалось открыть пароль");
            ask("Введите пароль заново", now);
        }
    }

    private void consume(String text, long now) {
        switch (flow.accept(text, now)) {
            case WRONG -> ask("Сервер отклонил пароль", now);
            case FORMAT -> ask("Пароль не подходит серверу", now);
            case CHALLENGE -> NotificationCenter.get().info("AutoAuth: пройдите проверку сервера", 3500);
            case LIMIT -> NotificationCenter.get().warn("AutoAuth: вход не подтверждён. Повторы остановлены", 3500);
            case DONE -> {
                editorReason = null;
                if (editor != null && mc.currentScreen == editor) editor.close();
                if (flow.attempts() > 0) NotificationCenter.get().success(flow.registered()
                        ? "AutoAuth: регистрация выполнена" : "AutoAuth: вход выполнен", 2200);
            }
            default -> {}
        }
    }

    private void ask(String reason, long now) {
        flow.pause();
        if (editorReason != null || mc.currentScreen instanceof AuthPasswordScreen) return;
        editorReason = reason;
        editorAt = now + 200;
    }

    private void openEditor(String reason) {
        String target = scope;
        editor = new AuthPasswordScreen(mc.currentScreen, server, player, reason, passwords.persistent(), (serverOnly, value) -> {
            if (serverOnly) passwords.put(target, value);
            else {
                password.setText(value);
                passwords.put(target, "");
            }
            if (target.equals(scope)) {
                revision = passwords.revision();
                storageError = false;
                flow.retry(System.currentTimeMillis());
            }
        });
        mc.setScreen(editor);
    }
}
