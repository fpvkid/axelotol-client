package axelotol.util.session;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.SocialInteractionsManager;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.session.Session;
import net.minecraft.client.session.report.AbuseReportContext;
import net.minecraft.client.session.report.ReporterEnvironment;
import net.minecraft.client.session.telemetry.TelemetryManager;
import net.minecraft.util.ApiServices;
import net.minecraft.util.Util;
import net.minecraft.util.Uuids;
import axelotol.mixin.SessionAccessor;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

public final class SessionChanger {
    private static CompletableFuture<Void> pending;

    private SessionChanger() {}

    public static boolean available(MinecraftClient mc) {
        return mc.world == null && mc.getNetworkHandler() == null && !mc.isIntegratedServerRunning()
                && !(mc.currentScreen instanceof ConnectScreen);
    }

    public static void cancel() {
        if (pending != null) pending.cancel(false);
        pending = null;
    }

    public static CompletableFuture<Void> change(Session next, boolean online, BooleanSupplier active) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!mc.isOnThread()) throw new IllegalStateException("Session changes require the client thread");
        if (!available(mc) || !active.getAsBoolean()) return CompletableFuture.failedFuture(new IllegalStateException("Session is in use"));
        cancel();
        Session previous = mc.getSession();
        var screen = mc.currentScreen;
        CompletableFuture<Void> result = new CompletableFuture<>();
        pending = result;
        CompletableFuture.delayedExecutor(30, TimeUnit.SECONDS).execute(() -> mc.execute(() -> {
            if (!result.isDone()) result.completeExceptionally(new java.util.concurrent.TimeoutException());
        }));
        Runnable prepare = () -> {
            if (result.isDone()) return;
            try {
                var auth = online ? new YggdrasilAuthenticationService(mc.getNetworkProxy())
                        : YggdrasilAuthenticationService.createOffline(mc.getNetworkProxy());
                ApiServices services = ApiServices.create(auth, mc.runDirectory);
                ProfileResult profile = online ? services.sessionService().fetchProfile(next.getUuidOrNull(), true) : null;
                UserApiService api = online ? auth.createUserApiService(next.getAccessToken()) : UserApiService.OFFLINE;
                UserApiService.UserProperties properties = api.fetchProperties();
                mc.execute(() -> {
                    if (result.isDone()) return;
                    if (!available(mc) || mc.getSession() != previous || mc.currentScreen != screen || !active.getAsBoolean()) {
                        result.cancel(false);
                        return;
                    }
                    try {
                        var social = new SocialInteractionsManager(mc, api);
                        var keys = ProfileKeys.create(api, next, mc.runDirectory.toPath());
                        var reports = AbuseReportContext.create(ReporterEnvironment.ofIntegratedServer(), api);
                        var telemetry = new TelemetryManager(mc, api, next);
                        var oldTelemetry = mc.getTelemetryManager();
                        SessionAccessor access = (SessionAccessor) mc;
                        access.axelotol$services(services);
                        access.axelotol$profile(CompletableFuture.completedFuture(profile));
                        access.axelotol$userApi(api);
                        access.axelotol$properties(CompletableFuture.completedFuture(properties));
                        access.axelotol$social(social);
                        access.axelotol$keys(keys);
                        access.axelotol$reports(reports);
                        access.axelotol$telemetry(telemetry);
                        access.axelotol$session(next);
                        oldTelemetry.close();
                        mc.updateWindowTitle();
                        result.complete(null);
                    } catch (Exception error) {
                        result.completeExceptionally(error);
                    }
                });
            } catch (Exception error) {
                result.completeExceptionally(error);
            }
        };
        if (online) Util.getIoWorkerExecutor().execute(prepare);
        else prepare.run();
        return result;
    }

    public static void changeUsername(String name) {
        if (name == null || !name.matches("[A-Za-z0-9_]{1,16}")) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        mc.execute(() -> change(new Session(name, Uuids.getOfflinePlayerUuid(name), "", Optional.empty(), Optional.empty()), false, () -> true));
    }

    public static String getCurrentUsername() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc == null || mc.getSession() == null ? "" : mc.getSession().getUsername();
    }
}
