package axelotol.screens.menu.account;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import ru.vidtu.ias.account.Account;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static ru.vidtu.ias.config.IASStorage.ACCOUNTS;

public final class Profiles {
    private static final Map<UUID, Entry> SKINS = new ConcurrentHashMap<>();
    private static final SkinStore STORE = new SkinStore(() -> axelotol.util.config.storage.AxelotolPaths.accounts().resolve("skins"));

    private Profiles() {}

    private static final class Network {
        static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    }

    private static final class Entry {
        volatile SkinTextures skin;
        CompletableFuture<SkinTextures> pending;
        long retry;
    }

    private static UUID key(UUID id, String name) {
        return id != null && id.version() == 4 ? id : Uuids.getOfflinePlayerUuid(name.toLowerCase(Locale.ROOT));
    }

    static SkinTextures cached(UUID id, String name) {
        Entry entry = SKINS.get(key(id, name));
        return entry == null ? null : entry.skin;
    }

    static CompletableFuture<SkinTextures> load(UUID id, String name) {
        UUID key = key(id, name);
        Entry entry = SKINS.computeIfAbsent(key, ignored -> new Entry());
        synchronized (entry) {
            if (entry.pending != null && (!entry.pending.isDone() || System.currentTimeMillis() < entry.retry)) return entry.pending;
            entry.retry = Long.MAX_VALUE;
            entry.pending = CompletableFuture.supplyAsync(() -> STORE.read(key)).thenCompose(saved -> {
                if (saved == null) return fetch(id, name, key, entry);
                return textures(saved.profile()).thenCompose(skin -> {
                    entry.skin = skin;
                    if (skin == null) return fetch(id, name, key, entry);
                    if (System.currentTimeMillis() - saved.time() > TimeUnit.HOURS.toMillis(12)) {
                        fetch(id, name, key, entry).exceptionally(error -> null);
                    }
                    return CompletableFuture.completedFuture(skin);
                });
            }).whenComplete((skin, error) -> {
                synchronized (entry) {
                    if (error != null) entry.retry = System.currentTimeMillis() + 15000L;
                    else if (skin == null) entry.retry = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(5);
                }
            });
            return entry.pending;
        }
    }

    private static CompletableFuture<SkinTextures> textures(GameProfile profile) {
        return MinecraftClient.getInstance().getSkinProvider().fetchSkinTextures(profile).thenApply(found -> found.orElse(null));
    }

    private static CompletableFuture<SkinTextures> fetch(UUID id, String name, UUID key, Entry entry) {
        CompletableFuture<UUID> uuid;
        if (id != null && id.version() == 4) uuid = CompletableFuture.completedFuture(id);
        else if (!name.matches("[A-Za-z0-9_]{1,16}")) return CompletableFuture.completedFuture(null);
        else {
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
                    .timeout(Duration.ofSeconds(4)).build();
            uuid = Network.HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
                if (response.statusCode() == 404 || response.statusCode() == 204) return null;
                if (response.statusCode() != 200) throw new IllegalStateException("Skin lookup failed: " + response.statusCode());
                String value = JsonParser.parseString(response.body()).getAsJsonObject().get("id").getAsString();
                return UUID.fromString(value.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));
            });
        }
        return uuid.thenCompose(value -> {
            if (value == null) return CompletableFuture.completedFuture(null);
            return CompletableFuture.supplyAsync(() -> MinecraftClient.getInstance().getApiServices().sessionService().fetchProfile(value, false))
                    .thenCompose(found -> {
                        if (found == null) return CompletableFuture.completedFuture(null);
                        GameProfile profile = found.profile();
                        return textures(profile).thenApplyAsync(skin -> {
                            if (skin != null) {
                                entry.skin = skin;
                                STORE.write(key, profile);
                            }
                            return skin;
                        });
                    });
        }).orTimeout(10, TimeUnit.SECONDS);
    }

    public static boolean licensed(Session session) {
        UUID id = session.getUuidOrNull();
        String token = session.getAccessToken();
        return id != null && id.version() == 4 && token != null && token.length() > 32;
    }

    public static Identifier face(UUID id, String name) {
        return skin(id, name).body().texturePath();
    }

    public static SkinTextures skin(UUID id, String name) {
        load(id, name);
        SkinTextures skin = cached(id, name);
        return skin == null ? DefaultSkinHelper.getSkinTextures(id == null ? Uuids.getOfflinePlayerUuid(name) : id) : skin;
    }

    public static Identifier activeFace() {
        return activeSkin().body().texturePath();
    }

    public static SkinTextures activeSkin() {
        MinecraftClient client = MinecraftClient.getInstance();
        Session session = client.getSession();
        UUID id = session.getUuidOrNull();
        String name = session.getUsername();
        if (FabricLoader.getInstance().isModLoaded("ias")) {
            if (id != null) {
                for (Account account : ACCOUNTS) if (id.equals(account.uuid())) return skin(account.skin(), account.name());
            }
            for (Account account : ACCOUNTS) if (account.name().equalsIgnoreCase(name)) return skin(account.skin(), account.name());
        }
        return skin(licensed(session) ? id : null, name);
    }
}
