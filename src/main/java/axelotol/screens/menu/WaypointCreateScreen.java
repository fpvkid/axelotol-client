package axelotol.screens.menu;

import axelotol.util.repository.waypoint.Waypoint;
import axelotol.util.repository.waypoint.WaypointRepository;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class WaypointCreateScreen extends Screen {
    private static final int[] PALETTE = {
            0xFF60CDFF, 0xFFFF5252, 0xFF69F0AE, 0xFFFFD740, 0xFFCE93D8, 0xFFFF8A65
    };

    private final Screen parent;
    private final Waypoint editing;
    private TextFieldWidget nameField;
    private TextFieldWidget xField;
    private TextFieldWidget yField;
    private TextFieldWidget zField;
    private int colorIndex;
    private boolean temporary;

    public WaypointCreateScreen(Screen parent, Waypoint editing) {
        super(Text.literal(editing == null ? "Новый вейпоинт" : "Редактировать вейпоинт"));
        this.parent = parent;
        this.editing = editing;
        if (editing != null) {
            this.temporary = editing.temporary();
            for (int i = 0; i < PALETTE.length; i++) {
                if ((PALETTE[i] & 0xFFFFFF) == (editing.color() & 0xFFFFFF)) {
                    this.colorIndex = i;
                    break;
                }
            }
        }
    }

    @Override
    protected void init() {
        MinecraftClient mc = MinecraftClient.getInstance();
        int cx = this.width / 2;
        int cy = this.height / 2 - 70;
        int w = 220;

        String defName = editing != null ? editing.name() : "База";
        double px = editing != null ? editing.x() : (mc.player != null ? Math.round(mc.player.getX() * 10.0) / 10.0 : 0);
        double py = editing != null ? editing.y() : (mc.player != null ? Math.round(mc.player.getY() * 10.0) / 10.0 : 64);
        double pz = editing != null ? editing.z() : (mc.player != null ? Math.round(mc.player.getZ() * 10.0) / 10.0 : 0);

        nameField = new TextFieldWidget(this.textRenderer, cx - w / 2, cy, w, 20, Text.literal("Название"));
        nameField.setText(defName);
        addDrawableChild(nameField);

        int third = (w - 8) / 3;
        xField = new TextFieldWidget(this.textRenderer, cx - w / 2, cy + 28, third, 20, Text.literal("X"));
        xField.setText(String.valueOf((int) Math.round(px)));
        addDrawableChild(xField);

        yField = new TextFieldWidget(this.textRenderer, cx - w / 2 + third + 4, cy + 28, third, 20, Text.literal("Y"));
        yField.setText(String.valueOf((int) Math.round(py)));
        addDrawableChild(yField);

        zField = new TextFieldWidget(this.textRenderer, cx - w / 2 + (third + 4) * 2, cy + 28, third, 20, Text.literal("Z"));
        zField.setText(String.valueOf((int) Math.round(pz)));
        addDrawableChild(zField);

        addDrawableChild(ButtonWidget.builder(Text.literal("Цвет"), btn -> colorIndex = (colorIndex + 1) % PALETTE.length)
                .dimensions(cx - w / 2, cy + 56, 106, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(temporary ? "Временная: ДА" : "Временная: НЕТ"), btn -> {
            temporary = !temporary;
            btn.setMessage(Text.literal(temporary ? "Временная: ДА" : "Временная: НЕТ"));
        }).dimensions(cx - w / 2 + 114, cy + 56, 106, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить"), btn -> saveAndClose())
                .dimensions(cx - w / 2, cy + 84, 106, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"), btn -> close())
                .dimensions(cx - w / 2 + 114, cy + 84, 106, 20).build());
    }

    private void saveAndClose() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) name = "Точка";
        double x = parseDouble(xField.getText(), 0);
        double y = parseDouble(yField.getText(), 64);
        double z = parseDouble(zField.getText(), 0);
        if (editing != null && !editing.name().equalsIgnoreCase(name)) {
            WaypointRepository.getInstance().remove(editing.name());
        }
        String dim = editing != null ? editing.dimension() : WaypointRepository.currentDimension();
        WaypointRepository.getInstance().addOrReplace(new Waypoint(
                name, x, y, z, dim, PALETTE[colorIndex], true, temporary, System.currentTimeMillis()
        ));
        close();
    }

    private static double parseDouble(String raw, double fallback) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int cx = this.width / 2;
        int cy = this.height / 2 - 70;
        Ui.fill(cx - 122f, cy - 26f, 244f, 142f, 8f, UiTheme.bg(235));
        Ui.hairline(cx - 122f, cy - 26f, 244f, 142f, 8f, UiTheme.line(255));
        Ui.fill(cx - 12f, cy + 62f, 12f, 8f, 2f, PALETTE[colorIndex]);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }
}
