package axelotol.screens.clickgui.impl.v2;

import net.minecraft.client.MinecraftClient;
import axelotol.screens.clickgui.ClickGui;
import axelotol.util.lang.Lang;
import axelotol.util.mods.cloud.CloudApi;
import axelotol.util.mods.cloud.CloudExplorer;
import axelotol.util.mods.cloud.CloudSystem;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import axelotol.util.render.icon.Icon;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class CloudPage {
    private enum Tab { BACKUP, FILES, CATALOG }
    @FunctionalInterface private interface Work { Runnable run(CloudApi api, CloudExplorer files) throws Exception; }
    @FunctionalInterface private interface Change { void run(CloudExplorer files) throws Exception; }
    private record State(CloudExplorer.Listing files, CloudSystem.BackupManifest backup) {}
    private static final java.util.concurrent.ExecutorService IO = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Axelotol-Cloud");
        thread.setDaemon(true);
        return thread;
    });
    private final Zones zones = new Zones();
    private final Map<String, Runnable> actions = new HashMap<>();
    private final SearchField search = new SearchField();
    private final Consumer<Set<CloudSystem.Section>> flush;
    private final Consumer<Set<CloudSystem.Section>> reload;
    private final EnumSet<CloudSystem.Section> selected = EnumSet.of(CloudSystem.Section.PROFILES, CloudSystem.Section.INTERFACE,
            CloudSystem.Section.SOCIAL, CloudSystem.Section.BINDS, CloudSystem.Section.TOOLS);
    private CloudExplorer.Listing listing;
    private CloudSystem.BackupManifest backup = new CloudSystem.BackupManifest(0, Map.of());
    private List<CloudExplorer.Item> catalog = List.of();
    private CloudExplorer.Node file;
    private CloudExplorer.Item item;
    private CloudExplorer.Detail detail;
    private Tab tab = Tab.BACKUP;
    private String session = "", prefix = "", status = "", progress = "";
    private String dialog = "", explanation = "", draft = "", fieldHint = "";
    private Runnable confirm;
    private boolean busy, loaded, catalogLoaded, error, replace, fieldFocus, selectAll;
    private int sort, generation;
    private float x, y, w, h, split, bodyY, bodyH, leftScroll, rightScroll, leftMax, rightMax;
    private float searchX, searchY, searchW, searchH;
    private GuiLayout layout;
    private float mx, my;
    private int alpha;
    private boolean demo;

    public CloudPage(Consumer<Set<CloudSystem.Section>> flush, Consumer<Set<CloudSystem.Section>> reload) {
        this.flush = flush;
        this.reload = reload;
        readPrefs();
    }
    public String backupTime() { return backup.updatedAt() > 0 ? date(backup.updatedAt()) : ""; }
    public boolean editing() { return search.isFocused() || !dialog.isEmpty(); }
    public void blur() { search.setFocused(false); fieldFocus = false; }
    public void release() { search.release(); }
    private boolean online() { return !demo && new CloudApi().current(); }
    private boolean ready() { return !busy && listing != null && listing.protocol() >= 3; }

    public void render(float x, float y, float w, float h, float mx, float my, int alpha, GuiLayout g, boolean preview) {
        this.x = x; this.y = y; this.w = w; this.h = h; this.mx = mx; this.my = my;
        this.alpha = alpha; this.layout = g; this.demo = preview;
        String current = "";
        if (!current.equals(session) || !online() && loaded) {
            session = current;
            generation++;
            loaded = false; busy = false; listing = null; file = null; item = null; detail = null;
            backup = new CloudSystem.BackupManifest(0, Map.of());
            catalog = List.of(); catalogLoaded = false; dialog = ""; status = ""; search.reset();
        }
        if (!loaded && online()) { loaded = true; refresh(); }
        zones.begin(y, y + h);
        actions.clear();
        float gap = s(4), refreshW = s(22), tabsW = w - refreshW - gap;
        String[] labels = { "Резервная копия", "Мои файлы", "Каталог" };
        for (int index = 0; index < labels.length; index++) {
            final Tab next = Tab.values()[index];
            button(labels[index], x + index * (tabsW + gap) / 3, y, (tabsW - gap * 2) / 3, s(21),
                    next == tab, true, () -> switchTab(next));
        }
        button("↻", x + w - refreshW, y, refreshW, s(21), false, online() && !busy, this::refresh);
        String quota = listing == null ? "Облачное хранилище" : bytes(listing.used()) + " / " + bytes(listing.quota())
                + "  ·  версии: " + bytes(listing.revisions());
        text(quota, x + s(2), y + s(24), w - s(80), s(12), false, UiTheme.textFaint(alpha));
        if (listing != null && listing.quota() > 0) Ui.meter(x + w - s(66), y + s(29), s(64), s(3),
                Math.min(1f, (float) listing.used() / listing.quota()), UiTheme.accent(alpha), alpha);
        bodyY = y + s(42);
        bodyH = Math.max(s(30), h - s(66));
        split = x + w * 0.58f;
        leftMax = rightMax = 0;
        if (!online()) {
            empty(x, bodyY, w, bodyH, Icon.LOCK, "Войдите в аккаунт Axelotol", "Облако хранит ваши файлы между устройствами.");
        } else if (listing == null) {
            empty(x, bodyY, w, bodyH, busy ? Icon.LOADER : Icon.CLOUD,
                    busy ? "Подключение к облаку" : "Не удалось загрузить облако", busy ? "Получаем список и состояние копии…" : "Нажмите обновление справа вверху.");
        } else if (listing.protocol() < 3) {
            empty(x, bodyY, w, bodyH, Icon.INFO, "Нужно обновить API сервера", "Установите новую версию API, чтобы открыть этот раздел.");
        } else if (tab == Tab.BACKUP) renderBackup();
        else renderLibrary();
        leftScroll = Math.clamp(leftScroll, -leftMax, 0);
        rightScroll = Math.clamp(rightScroll, -rightMax, 0);
        zones.clip(y, y + h);
        Ui.divider(x, y + h - s(20), w, alpha);
        String message = busy ? progress : status.isBlank() ? "Файлы загружаются только по вашему действию." : status;
        Icon stateIcon = busy ? Icon.LOADER : error ? Icon.WARNING : Icon.INFO;
        stateIcon.drawInRow(x + s(2), y + h - s(17), s(14), g.iconSm, error && !busy ? UiTheme.bad(alpha) : UiTheme.icon(alpha));
        text(message, x + s(15), y + h - s(17), w - s(18), s(14), false, error && !busy ? UiTheme.bad(alpha) : UiTheme.textDim(alpha));
        if (Ui.hit(mx, my, x, y + h - s(20), w, s(20)) && !message.isBlank()) ClickGui.INSTANCE.setTooltip(message);
        if (!dialog.isEmpty()) renderDialog();
    }

    private void renderBackup() {
        float gap = s(7), sideW = w * 0.34f, gridW = w - sideW - gap;
        float sideX = x + gridW + gap;
        clip(x, bodyY, w, bodyH);
        float top = bodyY + leftScroll, cellW = (gridW - s(4)) / 2, rowH = s(37);
        text("Состав копии", x + s(2), top, gridW - s(44), s(17), true, UiTheme.text(alpha));
        button(selected.size() == CloudSystem.Section.values().length ? "Снять" : "Все", x + gridW - s(42), top,
                s(42), s(16), false, !busy, () -> {
                    if (selected.size() == CloudSystem.Section.values().length) selected.clear();
                    else selected.addAll(EnumSet.allOf(CloudSystem.Section.class));
                    savePrefs();
                });
        CloudSystem.Section[] sections = CloudSystem.Section.values();
        Icon[] icons = { Icon.FOLDER, Icon.PALETTE, Icon.GROUPS, Icon.KEYBOARD, Icon.BUILD, Icon.CODE, Icon.PSYCHOLOGY, Icon.INVENTORY, Icon.SETTINGS };
        for (int index = 0; index < sections.length; index++) {
            CloudSystem.Section section = sections[index];
            float cx = x + (index % 2) * (cellW + s(4)), cy = top + s(22) + index / 2 * (rowH + s(4));
            boolean on = selected.contains(section);
            Ui.card(cx, cy, cellW, rowH, layout.radiusCard, alpha);
            Ui.row(cx, cy, cellW, rowH, layout.radiusCard, alpha, Ui.hit(mx, my, cx, cy, cellW, rowH) && !busy ? 1 : 0, on ? 1 : 0);
            icons[index].drawInRow(cx + s(7), cy + s(4), s(13), layout.iconSm, on ? UiTheme.accent(alpha) : UiTheme.icon(alpha));
            text(Lang.t("cloud.sec." + section.key()), cx + s(20), cy + s(3), cellW - s(38), s(15), true, UiTheme.text(alpha));
            CloudSystem.SectionInfo info = backup.sections().get(section);
            text(info == null ? "Нет в облаке" : info.files() + " файлов · " + bytes(info.rawBytes()),
                    cx + s(7), cy + s(21), cellW - s(14), s(11), false, UiTheme.textFaint(alpha));
            Ui.checkBox(cx + cellW - s(14), cy + s(7), s(7), on ? 1 : 0, alpha);
            hit(cx, cy, cellW, rowH, !busy, () -> { if (!selected.remove(section)) selected.add(section); savePrefs(); });
            if (Ui.hit(mx, my, cx, cy, cellW, rowH)) ClickGui.INSTANCE.setTooltip(Lang.t("cloud.sec." + section.key() + ".hint"));
        }
        float sideH = s(227);
        Ui.inset(sideX, top, sideW, sideH, layout.radiusCard, alpha);
        Icon.CLOUD.drawInRow(sideX + s(9), top + s(9), s(16), layout.iconLg, UiTheme.accent(alpha));
        text("Последняя копия", sideX + s(27), top + s(9), sideW - s(36), s(16), true, UiTheme.text(alpha));
        text(backup.updatedAt() == 0 ? "Ещё не создана" : date(backup.updatedAt()), sideX + s(9), top + s(31), sideW - s(18), s(13), false, UiTheme.textDim(alpha));
        paragraph(backup.updatedAt() == 0 ? "Выберите разделы слева и сохраните их в облако."
                : "При сохранении обновятся только выбранные разделы.", sideX + s(9), top + s(49), sideW - s(18), 3);
        button("Сохранить · " + selected.size(), sideX + s(9), top + s(85), sideW - s(18), s(22), true, ready() && !selected.isEmpty(), this::saveBackup);
        text("При восстановлении", sideX + s(9), top + s(116), sideW - s(18), s(13), true, UiTheme.text(alpha));
        button(replace ? "Режим: заменить разделы" : "Режим: объединить", sideX + s(9), top + s(133), sideW - s(18), s(19), false, !busy,
                () -> { replace = !replace; savePrefs(); });
        paragraph(replace ? "Локальные файлы выбранных разделов будут заменены копией."
                : "Совпадающие файлы обновятся, остальные останутся.", sideX + s(9), top + s(159), sideW - s(18), 3);
        boolean has = selected.stream().anyMatch(backup.sections()::containsKey);
        button("Восстановить", sideX + s(9), top + s(196), sideW - s(18), s(22), false, ready() && has, this::askRestore);
        endClip();
        leftMax = Math.max(0, sideH - bodyH);
        scrollbar(x + w - s(2), bodyY, bodyH, sideH, leftScroll);
    }

    private void renderLibrary() {
        float toolbarH = s(20), gap = s(5);
        searchX = x; searchY = bodyY; searchW = w - s(191); searchH = toolbarH;
        search.update(0.016f);
        search.render(searchX, searchY, searchW, searchH, mx, my, alpha,
                tab == Tab.FILES ? "Найти файл" : "Название или автор", layout);
        float bx = x + searchW + gap;
        if (tab == Tab.FILES) {
            button("Загрузить", bx, bodyY, s(65), toolbarH, true, ready(), this::upload);
            button("По коду", bx + s(70), bodyY, s(57), toolbarH, false, ready(), this::askImport);
        } else {
            button("Публикации: " + catalog.size(), bx, bodyY, s(127), toolbarH, false, false, () -> {});
        }
        button(switch (sort) { case 1 -> "Имя"; case 2 -> "Размер"; default -> tab == Tab.FILES ? "Дата" : "Рейтинг"; },
                x + w - s(49), bodyY, s(49), toolbarH, false, !busy, () -> { sort = (sort + 1) % 3; leftScroll = 0; });
        float listTop = bodyY + toolbarH + gap, viewH = bodyH - toolbarH - gap, listW = split - x - s(6), sideX = split + s(4), sideW = x + w - sideX;
        Ui.inset(x, listTop, listW, viewH, layout.radiusCard, alpha);
        Ui.inset(sideX, listTop, sideW, viewH, layout.radiusCard, alpha);
        clip(x, listTop, listW, viewH);
        float cy = listTop + leftScroll + s(4);
        if (tab == Tab.FILES) {
            if (!prefix.isBlank() && search.isEmpty()) {
                String parent = prefix.contains("/") ? prefix.substring(0, prefix.lastIndexOf('/')) : "";
                row(Icon.BACK, "Назад", prefix, x + s(4), cy, listW - s(8), false, () -> { prefix = parent; leftScroll = 0; });
                cy += s(33);
            }
            String scope = prefix.isBlank() ? "" : prefix + "/";
            List<String> folders = new ArrayList<>();
            List<CloudExplorer.Node> files = listing.files().stream().filter(node -> !node.id().equals("backup_main"))
                    .filter(node -> !search.isEmpty() ? search.score(node.name(), node.path()) >= 0 : node.path().startsWith(scope)).sorted(fileOrder()).toList();
            for (CloudExplorer.Node node : files) {
                String rest = node.path().substring(Math.min(scope.length(), node.path().length()));
                if (search.isEmpty() && rest.contains("/")) {
                    String folder = rest.substring(0, rest.indexOf('/'));
                    if (!folders.contains(folder)) folders.add(folder);
                }
            }
            for (String folder : folders.stream().sorted().toList()) {
                row(Icon.FOLDER, folder, "Папка", x + s(4), cy, listW - s(8), false, () -> { prefix = scope + folder; leftScroll = 0; });
                cy += s(33);
            }
            int count = 0;
            for (CloudExplorer.Node node : files) {
                if (search.isEmpty() && node.path().substring(Math.min(scope.length(), node.path().length())).contains("/")) continue;
                row(icon(node.kind()), node.name(), bytes(node.size()) + " · " + date(node.updated()) + (node.published() ? " · в каталоге" : ""),
                        x + s(4), cy, listW - s(8), file != null && file.id().equals(node.id()), () -> select(node));
                cy += s(33); count++;
            }
            if (count == 0 && folders.isEmpty()) {
                paragraph(search.isEmpty() ? "Здесь пока нет файлов. Загрузите файл с компьютера или введите код друга." : "По этому запросу ничего нет.",
                        x + s(12), cy + s(16), listW - s(24), 5);
                cy += s(80);
            }
        } else {
            List<CloudExplorer.Item> items = catalog.stream().filter(node -> search.score(node.title(), node.user()) >= 0)
                    .sorted(sort == 1 ? Comparator.comparing(CloudExplorer.Item::title, String.CASE_INSENSITIVE_ORDER)
                            : Comparator.comparingDouble(CloudExplorer.Item::rating).reversed()).toList();
            for (CloudExplorer.Item node : items) {
                row(icon(node.kind()), node.title(), node.user() + " · " + String.format(Locale.ROOT, "%.1f", node.rating()) + " ★ · " + node.votes() + " оценок",
                        x + s(4), cy, listW - s(8), item != null && item.id() == node.id(),
                        () -> { item = node; rightScroll = 0; });
                cy += s(33);
            }
            if (items.isEmpty()) {
                paragraph(catalogLoaded ? "Публикаций пока нет. Свой файл можно опубликовать во вкладке «Мои файлы»." : "Загружаем каталог…",
                        x + s(12), cy + s(16), listW - s(24), 5);
                cy += s(80);
            }
        }
        endClip();
        leftMax = Math.max(0, cy - listTop - leftScroll + s(4) - viewH);
        scrollbar(x + listW - s(2), listTop, viewH, viewH + leftMax, leftScroll);
        clip(sideX, listTop, sideW, viewH);
        float start = listTop + rightScroll + s(9);
        float end = tab == Tab.FILES ? fileDetails(sideX + s(9), start, sideW - s(18)) : catalogDetails(sideX + s(9), start, sideW - s(18));
        endClip();
        rightMax = Math.max(0, end - listTop - rightScroll + s(9) - viewH);
        scrollbar(x + w - s(2), listTop, viewH, viewH + rightMax, rightScroll);
    }

    private float fileDetails(float dx, float dy, float dw) {
        if (file == null) {
            paragraph("Выберите файл слева. Здесь появятся его содержимое, версии и действия.", dx, dy + s(18), dw, 5);
            return dy + s(90);
        }
        CloudExplorer.Node target = file;
        text(target.name(), dx, dy, dw, s(16), true, UiTheme.text(alpha));
        text(bytes(target.size()) + " · " + date(target.updated()), dx, dy + s(20), dw, s(12), false, UiTheme.textFaint(alpha));
        float cy = dy + s(40), bh = s(20), half = (dw - s(4)) / 2;
        button("Скачать", dx, cy, half, bh, true, ready(), () -> download(target, false));
        button("В профили", dx + half + s(4), cy, half, bh, false, ready() && target.name().toLowerCase(Locale.ROOT).endsWith(".json"), () -> askProfile(target));
        cy += s(25);
        button("Имя файла", dx, cy, half, bh, false, ready(), () -> askRename(target));
        button("Код доступа", dx + half + s(4), cy, half, bh, false, ready(), () -> share(target));
        cy += s(25);
        button(target.published() ? "Снять публикацию" : "Опубликовать", dx, cy, dw, bh, false, ready(), () -> askPublish(target));
        cy += s(25);
        button("Отозвать код", dx, cy, half, bh, false, ready(), () -> ask("Отозвать код?", "Старый NX-код перестанет работать. Публикация в каталоге управляется отдельно.", "", "",
                () -> change("Код доступа отозван", explorer -> explorer.revoke(target))));
        button("Удалить", dx + half + s(4), cy, half, bh, false, ready(), () -> ask("Удалить файл?", target.name() + " и его версии будут удалены из облака.", "", "",
                () -> change("Файл удалён", explorer -> explorer.delete(target))));
        cy += s(32);
        text("Версии файла", dx, cy, dw - s(57), s(17), true, UiTheme.text(alpha));
        button("Снимок", dx + dw - s(53), cy, s(53), s(17), false, ready(),
                () -> change("Версия сохранена", explorer -> explorer.snapshot(target)));
        cy += s(22);
        if (detail == null) { paragraph("Загружаем содержимое и историю…", dx, cy, dw, 2); return cy + s(30); }
        if (detail.revisions().isEmpty()) { text("Появятся после обновления файла.", dx, cy, dw, s(13), false, UiTheme.textFaint(alpha)); cy += s(18); }
        for (CloudExplorer.Rev rev : detail.revisions()) {
            text(date(rev.created()) + " · " + bytes(rev.size()), dx, cy, dw - s(21), s(15), false, UiTheme.textDim(alpha));
            button("×", dx + dw - s(17), cy, s(17), s(15), false, ready(), () -> ask("Удалить версию?", "Текущий файл останется в облаке.", "", "",
                    () -> change("Версия удалена", explorer -> explorer.deleteRevision(target, rev))));
            cy += s(18);
            button("Восстановить эту версию", dx, cy, dw, s(18), false, ready(), () -> ask("Восстановить версию?", "Изменится файл в облаке. Текущая версия останется в истории.", "", "",
                    () -> change("Облачный файл восстановлен", explorer -> explorer.restore(target, rev))));
            cy += s(24);
        }
        cy += s(5);
        text("Содержимое", dx, cy, dw, s(16), true, UiTheme.text(alpha));
        cy += s(20);
        if (detail.binary()) { paragraph("Предпросмотр доступен для текстовых файлов. Этот файл можно скачать.", dx, cy, dw, 3); return cy + s(42); }
        String[] lines = detail.text().split("\\R", 81);
        for (int i = 0; i < Math.min(80, lines.length); i++) {
            text(lines[i].replace("\t", "  "), dx, cy, dw, s(11), false, UiTheme.textFaint(alpha));
            cy += s(11);
        }
        if (lines.length > 80) { text("Продолжение — в скачанном файле.", dx, cy, dw, s(14), false, UiTheme.textDim(alpha)); cy += s(14); }
        return cy;
    }

    private float catalogDetails(float dx, float dy, float dw) {
        if (item == null) { paragraph("Выберите публикацию: можно скачать файл, добавить профиль и поставить оценку.", dx, dy + s(18), dw, 5); return dy + s(90); }
        CloudExplorer.Item target = item;
        text(target.title(), dx, dy, dw, s(17), true, UiTheme.text(alpha));
        text("Автор: " + target.user(), dx, dy + s(22), dw, s(13), false, UiTheme.textDim(alpha));
        text(String.format(Locale.ROOT, "%.1f", target.rating()) + " ★ · " + target.votes() + " оценок", dx, dy + s(40), dw, s(13), false, UiTheme.textFaint(alpha));
        button("Скачать файл", dx, dy + s(66), dw, s(22), true, ready(), () -> run("Скачивание…", (api, explorer) -> {
            Path path = explorer.download(target, false);
            return () -> downloaded(path, false);
        }));
        button("Добавить в профили", dx, dy + s(93), dw, s(22), false, ready() && target.name().toLowerCase(Locale.ROOT).endsWith(".json"),
                () -> ask("Добавить профиль?", "Он появится в разделе «Конфиги». Применить его можно будет там.", "", "",
                        () -> run("Установка профиля…", (api, explorer) -> { Path path = explorer.download(target, true); return () -> downloaded(path, true); })));
        paragraph("Скачанные скрипты не запускаются автоматически.", dx, dy + s(124), dw, 3);
        text("Ваша оценка", dx, dy + s(164), dw, s(15), true, UiTheme.text(alpha));
        for (int star = 1; star <= 5; star++) {
            int rating = star;
            button(star + " ★", dx + (star - 1) * (dw + s(3)) / 5, dy + s(184), (dw - s(12)) / 5, s(19), false, ready(),
                    () -> run("Отправляем оценку…", (api, explorer) -> {
                        explorer.rate(target, rating);
                        List<CloudExplorer.Item> next = explorer.catalog();
                        return () -> { setCatalog(next); notice("Оценка сохранена", false); };
                    }));
        }
        return dy + s(210);
    }

    private void select(CloudExplorer.Node target) {
        if (busy) return;
        file = target; detail = null; rightScroll = 0;
        run("Загрузка файла…", (api, explorer) -> {
            CloudExplorer.Detail next = explorer.detail(target);
            return () -> { detail = next; notice("", false); };
        });
    }
    private void switchTab(Tab next) {
        if (tab == next) return;
        tab = next; search.reset(); leftScroll = rightScroll = 0;
        if (next == Tab.CATALOG && !catalogLoaded && !busy) loadCatalog();
    }
    private void loadCatalog() {
        run("Загрузка каталога…", (api, explorer) -> {
            List<CloudExplorer.Item> next = explorer.catalog();
            return () -> setCatalog(next);
        });
    }
    private void setCatalog(List<CloudExplorer.Item> next) {
        catalog = next; catalogLoaded = true;
        if (item != null) item = next.stream().filter(row -> row.id() == item.id()).findFirst().orElse(null);
    }
    private State fetch(CloudApi api, CloudExplorer explorer) throws Exception { return new State(explorer.list(), CloudSystem.inspect(api)); }
    private void apply(State state) {
        listing = state.files(); backup = state.backup();
        if (file != null) file = listing.files().stream().filter(row -> row.id().equals(file.id())).findFirst().orElse(null);
        if (file == null) detail = null;
    }
    private void refresh() {
        boolean needCatalog = tab == Tab.CATALOG;
        CloudExplorer.Node target = file;
        run("Обновление облака…", (api, explorer) -> {
            State state = fetch(api, explorer);
            List<CloudExplorer.Item> next = needCatalog ? explorer.catalog() : null;
            CloudExplorer.Detail info = target != null && state.files().files().stream().anyMatch(row -> row.id().equals(target.id())) ? explorer.detail(target) : null;
            return () -> { apply(state); detail = info; if (next != null) setCatalog(next); notice("Облако обновлено", false); };
        });
    }
    private void change(String message, Change action) {
        CloudExplorer.Node target = file;
        run("Сохраняем изменения…", (api, explorer) -> {
            action.run(explorer);
            State state = fetch(api, explorer);
            CloudExplorer.Detail next = target != null && state.files().files().stream().anyMatch(row -> row.id().equals(target.id())) ? explorer.detail(target) : null;
            return () -> { apply(state); detail = next; catalogLoaded = false; notice(message, false); };
        });
    }
    private void saveBackup() {
        Set<CloudSystem.Section> sections = Set.copyOf(selected);
        try { flush.accept(sections); }
        catch (RuntimeException e) { notice(message(e), true); return; }
        run("Упаковываем и сохраняем копию…", (api, explorer) -> {
            CloudSystem.TransferResult result = CloudSystem.save(api, sections);
            State next = fetch(api, explorer);
            return () -> { apply(next); notice("Сохранено: " + result.sections() + " разделов, " + result.files() + " файлов", false); };
        });
    }
    private void askRestore() {
        Set<CloudSystem.Section> sections = selected.stream().filter(backup.sections()::containsKey).collect(java.util.stream.Collectors.toUnmodifiableSet());
        boolean mode = replace;
        ask("Восстановить " + sections.size() + " разделов?", mode ? "Локальные файлы выбранных разделов будут заменены копией. Остальные разделы останутся."
                : "Файлы из облака заменят одноимённые локальные файлы. Остальные останутся.", "", "", () -> {
            run("Проверяем и восстанавливаем копию…", (api, explorer) -> {
                CloudSystem.TransferResult result = CloudSystem.load(api, sections, mode);
                return () -> { reload.accept(sections); notice("Восстановлено файлов: " + result.files(), false); };
            });
        });
    }
    private void upload() {
        String folder = prefix;
        run("Выберите файл на компьютере…", (api, explorer) -> {
            java.util.concurrent.atomic.AtomicReference<Path> chosen = new java.util.concurrent.atomic.AtomicReference<>();
            java.awt.EventQueue.invokeAndWait(() -> {
                java.awt.FileDialog picker = new java.awt.FileDialog((java.awt.Frame) null, "Загрузить в облако Axelotol", java.awt.FileDialog.LOAD);
                picker.setDirectory(AxelotolPaths.root().toString());
                picker.setVisible(true);
                if (picker.getFile() != null) chosen.set(Path.of(picker.getDirectory(), picker.getFile()));
                picker.dispose();
            });
            if (chosen.get() == null) return () -> notice("Выбор файла отменён", false);
            explorer.upload(chosen.get(), folder);
            State next = fetch(api, explorer);
            return () -> { apply(next); notice("Загружен " + chosen.get().getFileName(), false); };
        });
    }
    private void askImport() {
        ask("Получить файл по коду", "Файл появится в «Моих файлах». Существующие файлы останутся.", "", "NX-XXXXXXXX",
                () -> { String code = draft; change("Файл добавлен в облако", explorer -> explorer.importCode(code)); });
    }
    private void askRename(CloudExplorer.Node target) {
        ask("Переименовать файл", "Сохраните расширение. История и код доступа останутся.", target.name(), "Имя файла",
                () -> { String name = draft; change("Имя файла изменено", explorer -> explorer.rename(target, name)); });
    }
    private void askPublish(CloudExplorer.Node target) {
        ask(target.published() ? "Снять публикацию?" : "Опубликовать файл?",
                target.published() ? "Файл исчезнет из каталога. Ваш личный файл и NX-код сохранятся." : "Файл станет доступен всем пользователям клиента. Проверьте его содержимое перед публикацией.",
                "", "", () -> change(target.published() ? "Публикация снята" : "Файл опубликован", explorer -> {
                    if (target.published()) explorer.unpublish(target); else explorer.publish(target);
                }));
    }
    private void share(CloudExplorer.Node target) {
        run("Получаем код доступа…", (api, explorer) -> {
            String code = explorer.share(target.id());
            return () -> { MinecraftClient.getInstance().keyboard.setClipboard(code); notice("Код " + code + " скопирован", false); };
        });
    }
    private void askProfile(CloudExplorer.Node target) {
        ask("Добавить в профили?", "Профиль появится в разделе «Конфиги». Вы сможете применить его там.", "", "", () -> download(target, true));
    }
    private void download(CloudExplorer.Node target, boolean profile) {
        run("Скачивание файла…", (api, explorer) -> {
            Path path = explorer.download(target, profile);
            return () -> downloaded(path, profile);
        });
    }
    private void downloaded(Path path, boolean profile) {
        notice(profile ? "Профиль добавлен: " + path.getFileName() + ". Откройте «Конфиги»." : "Сохранено в Axelotol/downloads: " + path.getFileName(), false);
    }
    private void run(String label, Work work) {
        if (busy || !online()) return;
        CloudApi api = new CloudApi();
        int ticket = generation;
        busy = true; progress = label; error = false;
        CompletableFuture.supplyAsync(() -> {
            try { return work.run(api, new CloudExplorer(api)); }
            catch (Exception e) { throw new java.util.concurrent.CompletionException(e); }
        }, IO).whenComplete((done, failure) -> MinecraftClient.getInstance().execute(() -> {
            if (ticket != generation) return;
            busy = false;
            if (!api.current()) { loaded = false; return; }
            if (failure != null) { notice(message(failure), true); return; }
            try {
                done.run(); dialog = ""; fieldFocus = false;
                if (tab == Tab.CATALOG && !catalogLoaded) loadCatalog();
            } catch (RuntimeException e) { notice(message(e), true); }
        }));
    }
    private static String message(Throwable error) {
        while (error.getCause() != null) error = error.getCause();
        return error.getMessage() == null || error.getMessage().isBlank() ? "Не удалось выполнить действие" : error.getMessage();
    }
    private void notice(String value, boolean error) { status = value; this.error = error; }

    private void ask(String title, String text, String initial, String hint, Runnable action) {
        dialog = title; explanation = text; draft = initial; fieldHint = hint; confirm = action;
        fieldFocus = !hint.isEmpty(); selectAll = !initial.isEmpty(); error = false; search.setFocused(false);
    }
    private void renderDialog() {
        zones.begin(y, y + h); actions.clear();
        Ui.fill(x, y, w, h, layout.radiusCard, UiTheme.sink((int) (alpha * 0.74f)));
        float dw = Math.min(w - s(24), s(290)), dh = s(fieldHint.isEmpty() ? 127 : 152);
        float dx = x + (w - dw) / 2, dy = y + (h - dh) / 2, pad = s(13);
        Ui.plate(dx, dy, dw, dh, layout.radiusCard, alpha);
        Ui.hairline(dx, dy, dw, dh, layout.radiusCard, UiTheme.line(alpha));
        text(dialog, dx + pad, dy + pad, dw - 2 * pad, s(18), true, UiTheme.text(alpha));
        paragraph(explanation, dx + pad, dy + s(39), dw - 2 * pad, 3);
        if (!fieldHint.isEmpty()) {
            float fy = dy + s(80);
            Ui.field(dx + pad, fy, dw - 2 * pad, s(21), layout.radiusControl, alpha, fieldFocus ? 1 : 0, false);
            text(draft.isEmpty() ? fieldHint : draft, dx + pad + s(6), fy, dw - 2 * pad - s(12), s(21), false,
                    draft.isEmpty() ? UiTheme.textFaint(alpha) : UiTheme.text(alpha));
            hit(dx + pad, fy, dw - 2 * pad, s(21), !busy, () -> fieldFocus = true);
            if (fieldFocus) Ui.caret(Math.min(dx + dw - pad - s(4), dx + pad + s(6) + Ui.textWidth(draft, layout.metaSize)), fy, s(21), layout.metaSize, alpha);
        }
        if (error) text(status, dx + pad, dy + dh - s(43), dw - 2 * pad, s(12), false, UiTheme.bad(alpha));
        float bw = (dw - pad * 2 - s(6)) / 2, by = dy + dh - s(28);
        button("Отмена", dx + pad, by, bw, s(20), false, !busy, () -> { dialog = ""; fieldFocus = false; });
        button(busy ? "Выполняется…" : "Подтвердить", dx + pad + bw + s(6), by, bw, s(20), true, !busy && (fieldHint.isEmpty() || !draft.isBlank()), () -> confirm.run());
    }
    public boolean click(float mx, float my, int button) {
        if (!Ui.hit(mx, my, x, y, w, h)) { blur(); return false; }
        if (button != 0) return true;
        if (dialog.isEmpty() && tab != Tab.BACKUP && listing != null && listing.protocol() >= 3 && online()) {
            if (search.mouseClicked(mx, my, button, searchX, searchY, searchW, searchH, layout)) { leftScroll = 0; return true; }
            search.setFocused(false);
        }
        Zones.Zone zone = zones.at(mx, my);
        if (zone != null) { Runnable action = actions.get(zone.id()); if (action != null) action.run(); }
        return true;
    }
    public boolean scroll(float mx, float my, double amount, GuiLayout g) {
        if (!dialog.isEmpty() || !Ui.hit(mx, my, x, bodyY, w, bodyH)) return false;
        if (tab != Tab.BACKUP && mx >= split) rightScroll = Math.clamp(rightScroll + (float) amount * g.scrollStep, -rightMax, 0);
        else leftScroll = Math.clamp(leftScroll + (float) amount * g.scrollStep, -leftMax, 0);
        return true;
    }
    public boolean key(int key, int mods) {
        if (!dialog.isEmpty()) {
            if (busy) return true;
            if (key == GLFW.GLFW_KEY_ESCAPE) { dialog = ""; fieldFocus = false; return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { if (fieldHint.isEmpty() || !draft.isBlank()) confirm.run(); return true; }
            if (!fieldFocus) return true;
            boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0;
            if (ctrl && key == GLFW.GLFW_KEY_A) selectAll = true;
            else if (ctrl && key == GLFW.GLFW_KEY_V) append(MinecraftClient.getInstance().keyboard.getClipboard());
            else if (key == GLFW.GLFW_KEY_BACKSPACE) { draft = selectAll || draft.isEmpty() ? "" : draft.substring(0, draft.offsetByCodePoints(draft.length(), -1)); selectAll = false; }
            else if (key == GLFW.GLFW_KEY_DELETE && selectAll) { draft = ""; selectAll = false; }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && search.isFocused()) { search.setFocused(false); return true; }
        if (tab != Tab.BACKUP && (mods & GLFW.GLFW_MOD_CONTROL) != 0 && key == GLFW.GLFW_KEY_F) { search.selectAll(); return true; }
        boolean handled = search.keyPressed(key, mods);
        if (handled) leftScroll = 0;
        return handled;
    }
    public boolean typed(char ch) {
        if (!dialog.isEmpty()) { if (fieldFocus && !busy) append(String.valueOf(ch)); return true; }
        boolean handled = search.charTyped(ch);
        if (handled) leftScroll = 0;
        return handled;
    }
    private void append(String value) {
        if (selectAll) { draft = ""; selectAll = false; }
        draft += value.replaceAll("[\\p{Cntrl}]", "");
        if (draft.length() > 120) draft = draft.substring(0, 120);
    }
    private void row(Icon icon, String title, String meta, float rx, float ry, float rw, boolean selected, Runnable action) {
        Ui.row(rx, ry, rw, s(30), layout.radiusRow, alpha, Ui.hit(mx, my, rx, ry, rw, s(30)) && !busy ? 1 : 0, selected ? 1 : 0);
        icon.drawInRow(rx + s(6), ry, s(30), layout.iconSm, selected ? UiTheme.accent(alpha) : UiTheme.icon(alpha));
        text(title, rx + s(22), ry + s(3), rw - s(28), s(13), true, UiTheme.text(alpha));
        text(meta, rx + s(22), ry + s(17), rw - s(28), s(10), false, UiTheme.textFaint(alpha));
        hit(rx, ry, rw, s(30), !busy, action);
        if (Ui.hit(mx, my, rx, ry, rw, s(30))) ClickGui.INSTANCE.setTooltip(title + " · " + meta);
    }
    private void button(String label, float bx, float by, float bw, float bh, boolean active, boolean enabled, Runnable action) {
        int a = enabled ? alpha : (int) (alpha * 0.42f);
        Ui.chip(bx, by, bw, bh, layout.radiusControl, a, active ? 1 : 0);
        if (enabled) Ui.hover(bx, by, bw, bh, layout.radiusControl, a, Ui.hit(mx, my, bx, by, bw, bh) ? 1 : 0);
        Ui.titleCenteredRow(Ui.clip(label, bw - s(8), layout.metaSize), bx, by, bw, bh, layout.metaSize, active ? UiTheme.accent(a) : UiTheme.textDim(a));
        hit(bx, by, bw, bh, enabled, action);
    }
    private void hit(float bx, float by, float bw, float bh, boolean enabled, Runnable action) {
        if (!enabled) return;
        String id = Integer.toString(actions.size());
        actions.put(id, action);
        zones.add(id, bx, by, bw, bh);
    }
    private void text(String text, float tx, float ty, float tw, float th, boolean title, int color) {
        if (title) Ui.titleClipRow(text, tx, ty, th, tw, layout.settingValueSize, color);
        else Ui.textClipRow(text, tx, ty, th, tw, layout.metaSize, color);
    }
    private void paragraph(String text, float tx, float ty, float tw, int max) {
        for (String line : Ui.wrap(text, tw, layout.metaSize, max)) {
            text(line, tx, ty, tw, s(11), false, UiTheme.textFaint(alpha));
            ty += s(11);
        }
    }
    private void empty(float ex, float ey, float ew, float eh, Icon icon, String title, String hint) {
        float cy = ey + eh * 0.35f;
        icon.drawCentered(ex + ew / 2, cy, s(19), UiTheme.accent(alpha));
        Ui.titleCenteredRow(title, ex, cy + s(17), ew, s(17), layout.headSize, UiTheme.text(alpha));
        Ui.textCentered(Ui.clip(hint, ew - s(20), layout.metaSize), ex + ew / 2, cy + s(41), layout.metaSize, UiTheme.textFaint(alpha));
    }
    private void clip(float cx, float cy, float cw, float ch) { zones.clip(cy, cy + ch); Ui.clipStart(cx, cy, cw, ch); }
    private void endClip() { Ui.clipEnd(); zones.clip(y, y + h); }
    private void scrollbar(float sx, float sy, float sh, float content, float scroll) { Ui.scrollbar(sx, sy, sh, content, -scroll, s(2), alpha); }
    private float s(float value) { return layout.scaled(value); }
    private Comparator<CloudExplorer.Node> fileOrder() {
        return switch (sort) {
            case 1 -> Comparator.comparing(CloudExplorer.Node::name, String.CASE_INSENSITIVE_ORDER);
            case 2 -> Comparator.comparingLong(CloudExplorer.Node::size).reversed();
            default -> Comparator.comparing(CloudExplorer.Node::updated).reversed();
        };
    }
    private static Icon icon(String kind) { return switch (kind) { case "script" -> Icon.CODE; case "hud" -> Icon.PALETTE; case "neuro" -> Icon.PSYCHOLOGY; default -> Icon.FOLDER; }; }
    private static String date(String value) { try { return date(Instant.parse(value).toEpochMilli()); } catch (RuntimeException e) { return "—"; } }
    private static String date(long value) { return DateTimeFormatter.ofPattern("dd.MM.yy HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(value)); }
    private static String bytes(long value) {
        if (value < 1024) return value + " Б";
        if (value < 1024 * 1024) return String.format(Locale.ROOT, "%.1f КБ", value / 1024.0);
        return String.format(Locale.ROOT, "%.1f МБ", value / (1024.0 * 1024.0));
    }
    private void readPrefs() {
        Path path = AxelotolPaths.data("cloud.json");
        if (!java.nio.file.Files.exists(path)) path = AxelotolPaths.configs().resolve("cloud.json");
        if (!java.nio.file.Files.exists(path)) return;
        try {
            var data = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(path)).getAsJsonObject();
            replace = data.has("replaceLocal") && data.get("replaceLocal").getAsBoolean();
            if (data.has("selected")) {
                selected.clear();
                for (var value : data.getAsJsonArray("selected")) for (var section : CloudSystem.Section.values()) {
                    if (section.key().equals(value.getAsString())) selected.add(section);
                }
            }
        } catch (Exception e) { notice("Не удалось прочитать настройки облака", true); }
    }
    private void savePrefs() {
        var data = new com.google.gson.JsonObject();
        data.addProperty("replaceLocal", replace);
        var values = new com.google.gson.JsonArray();
        selected.forEach(section -> values.add(section.key()));
        data.add("selected", values);
        new axelotol.util.config.storage.JsonStore(AxelotolPaths.data("cloud.json")).write(data);
    }
}

