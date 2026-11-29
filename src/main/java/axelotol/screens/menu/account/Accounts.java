package axelotol.screens.menu.account;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;
import axelotol.util.session.SessionChanger;
import ru.vidtu.ias.account.Account;
import ru.vidtu.ias.account.MicrosoftAccount;

import java.util.Optional;

import static ru.vidtu.ias.config.IASStorage.ACCOUNTS;

public final class Accounts {
    private static boolean started;
    private Accounts() {}

    public static void init() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> started = true);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!started || client.getOverlay() != null || client.currentScreen == null) return;
            started = false;
            restore(client);
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> remember(client.getSession()));
    }

    public static void remember(Session session) {
        Meta.get().remember(session.getUuidOrNull(), session.getUsername(), Profiles.licensed(session));
    }

    static void restore(MinecraftClient client) {
        if (!SessionChanger.available(client)) return;
        Meta meta = Meta.get();
        Meta.Last last = meta.last();
        if (last == null) {
            remember(client.getSession());
            return;
        }
        Session current = client.getSession();
        if (last.id().equals(current.getUuidOrNull()) && last.online() == Profiles.licensed(current)) {
            remember(current);
            return;
        }
        if (!last.online()) {
            Session next = new Session(last.name(), last.id(), "", Optional.empty(), Optional.empty());
            SessionChanger.change(next, false, () -> true).thenRun(() -> remember(next));
            return;
        }
        Account account = ACCOUNTS.stream().filter(value -> value instanceof MicrosoftAccount && value.uuid().equals(last.id())).findFirst().orElse(null);
        client.setScreen(account == null ? new AccountsScreen(client.currentScreen, last.name()) : new AccountsScreen(client.currentScreen, account));
    }
}
