package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.text.Text;
import axelotol.modules.impl.misc.ContainerButtonsModule;
import axelotol.util.Instance;
import axelotol.util.inventory.ContainerButtons;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GenericContainerScreen.class)
public abstract class GenericContainerScreenMixin extends HandledScreen<GenericContainerScreenHandler> {

    @Unique
    private static long lastScreenOpenTime = 0;
    @Unique
    private static String lastScreenTitle = "";
    @Unique
    private static final long SCREEN_REOPEN_THRESHOLD = 500;

    @Unique
    private ButtonWidget takeAllButton;
    @Unique
    private ButtonWidget dropAllButton;
    @Unique
    private ButtonWidget storeAllButton;
    @Unique
    private boolean buttonsAdded = false;
    @Unique
    private boolean isQuickReopen = false;

    public GenericContainerScreenMixin(GenericContainerScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void onInit(GenericContainerScreenHandler handler, PlayerInventory inventory, Text title, CallbackInfo ci) {
        long now = System.currentTimeMillis();
        String currentTitle = title.getString();

        if (currentTitle.equals(lastScreenTitle) && (now - lastScreenOpenTime) < SCREEN_REOPEN_THRESHOLD) {
            isQuickReopen = true;
        } else {
            isQuickReopen = false;
        }

        lastScreenOpenTime = now;
        lastScreenTitle = currentTitle;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) return;

        ContainerButtonsModule module = Instance.get(ContainerButtonsModule.class);
        if (module == null || !module.isState()) return;

        MinecraftClient mc = MinecraftClient.getInstance();

        if (!buttonsAdded) {
            addButtons(mc, module);
            buttonsAdded = true;
        }
    }

    @Unique
    private void addButtons(MinecraftClient mc, ContainerButtonsModule module) {
        String position = module.getPosition().getSelected();
        int btnWidth = 80;
        int btnHeight = 20;
        int gap = 2;

        int startX, startY;
        boolean horizontal;

        switch (position) {
            case "Слева" -> {
                startX = (this.width - this.backgroundWidth) / 2 - btnWidth - 4;
                startY = (this.height - this.backgroundHeight) / 2;
                horizontal = false;
            }
            case "Сверху" -> {
                startX = (this.width - this.backgroundWidth) / 2;
                startY = (this.height - this.backgroundHeight) / 2 - (btnHeight + gap) * getButtonCount(module) - 4;
                horizontal = true;
            }
            case "Снизу" -> {
                startX = (this.width - this.backgroundWidth) / 2;
                startY = (this.height + this.backgroundHeight) / 2 + 4;
                horizontal = true;
            }
            default -> {
                startX = (this.width + this.backgroundWidth) / 2 + 4;
                startY = (this.height - this.backgroundHeight) / 2;
                horizontal = false;
            }
        }

        int offset = 0;

        if (module.getShowDropAll().isValue()) {
            int x = horizontal ? startX + offset * (btnWidth + gap) : startX;
            int y = horizontal ? startY : startY + offset * (btnHeight + gap);
            this.dropAllButton = ButtonWidget.builder(
                    Text.literal("Выбросить всё"),
                    button -> ContainerButtons.dropAll(mc)
            ).dimensions(x, y, btnWidth, btnHeight).build();
            this.addDrawableChild(axelotol.util.media.CaptureWidgets.mark(dropAllButton));
            offset++;
        }

        if (module.getShowTakeAll().isValue()) {
            int x = horizontal ? startX + offset * (btnWidth + gap) : startX;
            int y = horizontal ? startY : startY + offset * (btnHeight + gap);
            this.takeAllButton = ButtonWidget.builder(
                    Text.literal("Взять всё"),
                    button -> ContainerButtons.takeAll(mc)
            ).dimensions(x, y, btnWidth, btnHeight).build();
            this.addDrawableChild(axelotol.util.media.CaptureWidgets.mark(takeAllButton));
            offset++;
        }

        if (module.getShowStoreAll().isValue()) {
            int x = horizontal ? startX + offset * (btnWidth + gap) : startX;
            int y = horizontal ? startY : startY + offset * (btnHeight + gap);
            this.storeAllButton = ButtonWidget.builder(
                    Text.literal("Сложить всё"),
                    button -> ContainerButtons.storeAll(mc)
            ).dimensions(x, y, btnWidth, btnHeight).build();
            this.addDrawableChild(axelotol.util.media.CaptureWidgets.mark(storeAllButton));
        }
    }

    @Unique
    private int getButtonCount(ContainerButtonsModule module) {
        int count = 0;
        if (module.getShowDropAll().isValue()) count++;
        if (module.getShowTakeAll().isValue()) count++;
        if (module.getShowStoreAll().isValue()) count++;
        return count;
    }
}
