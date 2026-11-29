package axelotol.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.command.CommandSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.cmd.CommandManager;

import java.util.concurrent.CompletableFuture;

@Mixin(ChatInputSuggestor.class)
public abstract class ChatInputSuggestorMixin {

    @Shadow
    @Final
    TextFieldWidget textField;

    @Shadow
    private ParseResults<?> parse;

    @Shadow
    private CompletableFuture<Suggestions> pendingSuggestions;

    @Shadow
    private ChatInputSuggestor.SuggestionWindow window;

    @Shadow
    boolean completingSuggestions;

    @Invoker("showCommandSuggestions")
    protected abstract void callShowCommandSuggestions();

    @Inject(
            method = "refresh",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/brigadier/StringReader;canRead()Z",
                    remap = false,
                    ordinal = 0
            ),
            cancellable = true
    )
    private void axelotol$clientCommandsRefresh(CallbackInfo ci, @Local StringReader reader) {
        if (axelotol.util.panic.SelfDestructGuard.isActive() || axelotol.util.panic.SelfDestructGuard.shouldSuppressChat()) {
            return;
        }
        CommandManager cm = CommandManager.getInstance();
        if (cm == null) {
            return;
        }
        String pfx = cm.getPrefix();
        if (pfx == null || pfx.isEmpty()) {
            return;
        }

        int plen = pfx.length();
        if (!reader.canRead(plen) || !reader.getString().startsWith(pfx, reader.getCursor())) {
            return;
        }

        reader.setCursor(reader.getCursor() + plen);

        ParseResults<CommandSource> pr = cm.getDispatcher().parse(reader, cm.getSource());
        this.parse = (ParseResults<?>) (Object) pr;

        int cursor = this.textField.getCursor();
        if (cursor >= plen && (this.window == null || !this.completingSuggestions)) {
            this.pendingSuggestions = cm.getDispatcher().getCompletionSuggestions(pr, cursor);
            this.pendingSuggestions.thenRun(() -> {
                if (this.pendingSuggestions.isDone()) {
                    this.callShowCommandSuggestions();
                }
            });
        }

        ci.cancel();
    }
}
