package axelotol.mixin;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.AxelotolClient;
import axelotol.modules.impl.misc.NameProtect;
import axelotol.screens.hud.Drag;
import axelotol.util.render.Render2D;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {

    @Shadow
    protected boolean draft;

    @org.spongepowered.asm.mixin.Unique
    private boolean animPushed;

    protected ChatScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void animHead(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        animPushed = axelotol.modules.impl.render.ScreenAnimations.begin(context, this);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void animReturn(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        axelotol.modules.impl.render.ScreenAnimations.end(context, animPushed);
        animPushed = false;
    }

    @Inject(method = "format", at = @At("RETURN"), cancellable = true)
    private void protectChatInput(String text, int firstCharacterIndex, CallbackInfoReturnable<OrderedText> cir) {
        String protectedText = NameProtect.replace(text);
        if (protectedText.equals(text)) return;
        Style style = draft ? Style.EMPTY.withColor(Formatting.GRAY).withItalic(true) : Style.EMPTY;
        cir.setReturnValue(OrderedText.styledForwardsVisitedString(protectedText, style));
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) return;
        Click fixedClick = new Click(Render2D.toFixedX(click.x()), Render2D.toFixedY(click.y()), click.buttonInfo());
        if (Drag.popup().isVisible()) {
            Drag.onMouseClick(fixedClick);
            cir.setReturnValue(true);
            return;
        }
        int mouseX = (int) fixedClick.x();
        int mouseY = (int) fixedClick.y();
        int button = fixedClick.button();

        if (AxelotolClient.getInstance() != null && AxelotolClient.getInstance().getCore() != null
                && AxelotolClient.getInstance().getCore().getHudManager() != null) {
            if (AxelotolClient.getInstance().getCore().getHudManager().mouseClicked(mouseX, mouseY, button)) {
                cir.setReturnValue(true);
                return;
            }
        }

        Drag.onMouseClick(fixedClick);
        if (Drag.isDragging() || Drag.popup().isVisible()) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public boolean mouseReleased(Click click) {
        Click fixedClick = new Click(Render2D.toFixedX(click.x()), Render2D.toFixedY(click.y()), click.buttonInfo());
        Drag.onMouseRelease(fixedClick);
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        Click fixedClick = new Click(Render2D.toFixedX(click.x()), Render2D.toFixedY(click.y()), click.buttonInfo());
        Drag.onMouseDragged(fixedClick, Render2D.toFixedX(deltaX), Render2D.toFixedY(deltaY));
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void onMouseScrolled(double mouseX, double mouseY, double horizontal, double vertical,
                                 CallbackInfoReturnable<Boolean> cir) {
        if (Drag.onMouseScrolled(Render2D.toFixedX(mouseX), Render2D.toFixedY(mouseY), horizontal, vertical)) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public void removed() {
        Drag.resetDragging();
        super.removed();
    }

    @Override
    public void close() {
        Drag.resetDragging();
        super.close();
    }
}
