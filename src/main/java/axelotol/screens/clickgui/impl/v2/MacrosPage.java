package axelotol.screens.clickgui.impl.v2;

import axelotol.modules.impl.misc.Macros;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.menu.MacroCreateScreen;
import axelotol.util.Instance;
import axelotol.util.render.icon.Icon;
import axelotol.util.repository.macro.Macro;
import axelotol.util.repository.macro.MacroRepository;
import axelotol.util.string.KeyHelper;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.MinecraftClient;

import java.util.List;

public final class MacrosPage {
    private float createX, createY, createW, createH;
    private float listStartX, listStartY, listWidth;
    private float cardH, cardGap;

    public float render(float x, float y, float w, float h, float scroll, float mouseX, float mouseY,
                        float reveal, int alpha, GuiLayout g) {
        this.listStartX = x;
        this.listStartY = y - scroll;
        this.listWidth = w;
        this.cardH = g.scaled(26f);
        this.cardGap = g.scaled(4f);

        float headerH = g.scaled(16f);
        this.createW = Math.min(g.scaled(86f), w * 0.55f);
        this.createH = g.scaled(14f);
        this.createX = x;
        this.createY = this.listStartY;

        boolean createHover = Ui.hit(mouseX, mouseY, createX, createY, createW, createH);
        int createBg = createHover ? UiTheme.accent(alpha) : UiTheme.accentWash(alpha, 0.28f);
        int createText = createHover ? UiTheme.onAccent(alpha) : UiTheme.accentLift(alpha);
        Ui.fill(createX, createY, createW, createH, g.radiusCard, createBg);
        Ui.hairline(createX, createY, createW, createH, g.radiusCard, UiTheme.accent((int) (alpha * 0.65f)));
        Ui.boldCenteredRow("+ Создать макрос", createX, createY, createW, createH, g.scaled(6.0f), createText);

        List<Macro> macros = MacroRepository.getInstance().getMacroList();
        String countLabel = "Макросов: " + macros.size();
        Ui.textRow(countLabel, createX + createW + g.scaled(6f), createY, createH,
                g.metaSize, UiTheme.textFaint(alpha));

        float curY = this.listStartY + headerH + g.scaled(4f);
        if (macros.isEmpty()) {
            float emptyY = curY + Math.min(h * 0.25f, g.scaled(42f));
            Icon.EDIT.drawCentered(x + w * 0.5f, emptyY - g.scaled(10f), g.iconLg, UiTheme.icon(alpha));
            Ui.titleCentered("Макросов пока нет", x + w * 0.5f, emptyY, g.tabSize, UiTheme.text(alpha));
            Ui.textCentered("Нажми «+ Создать макрос» выше, чтобы добавить команду", x + w * 0.5f,
                    emptyY + g.scaled(12f), g.metaSize, UiTheme.textFaint(alpha));
            return headerH + g.scaled(60f);
        }

        float btnSz = g.scaled(11f);
        for (int i = 0; i < macros.size(); i++) {
            Macro macro = macros.get(i);
            boolean hovered = Ui.hit(mouseX, mouseY, x, curY, w, cardH);
            int bg = hovered ? UiTheme.raisedHi(alpha) : UiTheme.raised(alpha);
            Ui.fill(x, curY, w, cardH, g.radiusCard, bg);
            Ui.hairline(x, curY, w, cardH, g.radiusCard,
                    hovered ? UiTheme.accent((int) (alpha * 0.5f)) : UiTheme.line(alpha));

            float padX = g.scaled(6f);
            float delX = x + w - padX - btnSz;
            float editX = delX - g.scaled(3f) - btnSz;
            float btnY = curY + (cardH - btnSz) * 0.5f;

            boolean editHover = Ui.hit(mouseX, mouseY, editX, btnY, btnSz, btnSz);
            boolean delHover = Ui.hit(mouseX, mouseY, delX, btnY, btnSz, btnSz);

            Ui.fill(editX, btnY, btnSz, btnSz, g.scaled(3f),
                    editHover ? UiTheme.accentWash(alpha, 0.3f) : UiTheme.sink((int) (alpha * 0.45f)));
            Icon.EDIT.drawCentered(editX + btnSz * 0.5f, btnY + btnSz * 0.5f, g.scaled(6.5f),
                    editHover ? UiTheme.accentLift(alpha) : UiTheme.icon(alpha));

            Ui.fill(delX, btnY, btnSz, btnSz, g.scaled(3f),
                    delHover ? 0x66FF4D4D : UiTheme.sink((int) (alpha * 0.45f)));
            Icon.CLOSE.drawCentered(delX + btnSz * 0.5f, btnY + btnSz * 0.5f, g.scaled(6.5f),
                    delHover ? 0xFFFF6B6B : UiTheme.textFaint(alpha));

            String keyName = KeyHelper.getKeyName(macro.key());
            String mode = macro.letterByLetter() ? (macro.speed() != null ? macro.speed() : "Средне") : "Мгновенно";
            String badge = "[" + keyName + " · " + mode + "]";

            float textMaxW = Math.max(g.scaled(24f), editX - (x + padX) - g.scaled(6f));
            Ui.boldClipRow(macro.name(), x + padX, curY + g.scaled(2f), g.scaled(10f), textMaxW,
                    g.scaled(6.6f), UiTheme.text(alpha));
            Ui.textClipRow(badge + "  " + macro.message(), x + padX, curY + g.scaled(12.5f), g.scaled(10f),
                    textMaxW, g.metaSize, UiTheme.textDim(alpha));

            curY += cardH + cardGap;
        }
        return headerH + g.scaled(4f) + macros.size() * (cardH + cardGap);
    }

    public boolean click(float mouseX, float mouseY, int button, GuiLayout g) {
        if (button != 0) return false;
        if (Ui.hit(mouseX, mouseY, createX, createY, createW, createH)) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null) {
                mc.setScreen(new MacroCreateScreen(ClickGui.INSTANCE, () -> {
                    Macros m = Instance.get(Macros.class);
                    if (m != null) m.refreshMacroList(false);
                }));
            }
            return true;
        }

        List<Macro> macros = MacroRepository.getInstance().getMacroList();
        float curY = this.listStartY + g.scaled(16f) + g.scaled(4f);
        float padX = g.scaled(6f);
        float btnSz = g.scaled(11f);
        for (int i = 0; i < macros.size(); i++) {
            Macro macro = macros.get(i);
            float delX = listStartX + listWidth - padX - btnSz;
            float editX = delX - g.scaled(3f) - btnSz;
            float btnY = curY + (cardH - btnSz) * 0.5f;

            if (Ui.hit(mouseX, mouseY, delX, btnY, btnSz, btnSz)) {
                MacroRepository.getInstance().deleteMacroAndSave(macro.name());
                Macros m = Instance.get(Macros.class);
                if (m != null) m.refreshMacroList(false);
                return true;
            }
            if (Ui.hit(mouseX, mouseY, editX, btnY, btnSz, btnSz)
                    || Ui.hit(mouseX, mouseY, listStartX, curY, listWidth, cardH)) {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc != null) {
                    mc.setScreen(new MacroCreateScreen(ClickGui.INSTANCE, macro, () -> {
                        Macros m = Instance.get(Macros.class);
                        if (m != null) m.refreshMacroList(false);
                    }));
                }
                return true;
            }
            curY += cardH + cardGap;
        }
        return false;
    }
}
