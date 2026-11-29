package axelotol.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.SocialInteractionsManager;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.session.Session;
import net.minecraft.client.session.report.AbuseReportContext;
import net.minecraft.client.session.telemetry.TelemetryManager;
import net.minecraft.util.ApiServices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

@Mixin(MinecraftClient.class)
public interface SessionAccessor {
    @Mutable @Accessor("session")
    void axelotol$session(Session value);

    @Mutable @Accessor("apiServices")
    void axelotol$services(ApiServices value);

    @Mutable @Accessor("gameProfileFuture")
    void axelotol$profile(CompletableFuture<ProfileResult> value);

    @Mutable @Accessor("userApiService")
    void axelotol$userApi(UserApiService value);

    @Mutable @Accessor("userPropertiesFuture")
    void axelotol$properties(CompletableFuture<UserApiService.UserProperties> value);

    @Mutable @Accessor("socialInteractionsManager")
    void axelotol$social(SocialInteractionsManager value);

    @Mutable @Accessor("telemetryManager")
    void axelotol$telemetry(TelemetryManager value);

    @Mutable @Accessor("profileKeys")
    void axelotol$keys(ProfileKeys value);

    @Mutable @Accessor("abuseReportContext")
    void axelotol$reports(AbuseReportContext value);
}
