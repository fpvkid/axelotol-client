(function () {
  const DATA = window.AXELOTOL_DOCS;
  if (!DATA) return;

  const esc = (s) => String(s)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");

  const KEYWORDS = new Set([
    "var", "let", "const", "function", "return", "if", "else", "for", "while",
    "true", "false", "null", "undefined", "new", "try", "catch", "finally",
    "in", "of", "typeof", "void", "uniform", "vec2", "vec3", "vec4", "float",
    "int", "out", "break", "continue", "switch", "case", "default"
  ]);

  const APIS = new Set([
    "script", "cfg", "me", "combat", "color", "commands", "worlds", "chats",
    "r3d", "tasks", "net", "macros", "ways", "container", "predict", "scoreboard",
    "alerts", "engine", "Java", "module", "client",
    "gfx", "hud", "shader", "theme", "anim", "screen", "entity", "block",
    "move", "interact", "inv", "rotation", "packets", "env", "keys", "sound",
    "storage", "files", "http", "config", "bus", "party", "seq", "math",
    "util", "debug", "console", "events", "mc", "player", "world", "Math", "JSON"
  ]);

  function highlightJs(code) {
    const tokens = [];
    const re = /("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')|(\b0x[0-9a-fA-F]+\b|\b\d+(?:\.\d+)?\b)|(\b[A-Za-z_$][\w$]*\b)|([{}()\[\].,:;+\-*/=<>!&|?]+)/g;
    let last = 0;
    let m;
    while ((m = re.exec(code)) !== null) {
      if (m.index > last) tokens.push(esc(code.slice(last, m.index)));
      if (m[1]) {
        tokens.push('<span class="tok-str">' + esc(m[1]) + '</span>');
      } else if (m[2]) {
        tokens.push('<span class="tok-num">' + esc(m[2]) + '</span>');
      } else if (m[3]) {
        const w = m[3];
        if (KEYWORDS.has(w)) tokens.push('<span class="tok-kw">' + esc(w) + '</span>');
        else if (APIS.has(w)) tokens.push('<span class="tok-api">' + esc(w) + '</span>');
        else {
          const nextChar = code[re.lastIndex];
          if (nextChar === "(") tokens.push('<span class="tok-fn">' + esc(w) + '</span>');
          else tokens.push(esc(w));
        }
      } else if (m[4]) {
        tokens.push('<span class="tok-punc">' + esc(m[4]) + '</span>');
      }
      last = re.lastIndex;
    }
    if (last < code.length) tokens.push(esc(code.slice(last)));
    return tokens.join("");
  }

  let toastTimer = null;
  function showToast(text) {
    const el = document.getElementById("toast");
    if (!el) return;
    el.textContent = text;
    el.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove("show"), 1800);
  }

  function copyText(text, btn) {
    const finish = () => {
      showToast("Скопировано");
      if (btn) {
        const prev = btn.textContent;
        btn.classList.add("copied");
        btn.textContent = "Готово";
        setTimeout(() => {
          btn.classList.remove("copied");
          btn.textContent = prev;
        }, 1200);
      }
    };
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(finish).catch(() => fallbackCopy(text, finish));
    } else {
      fallbackCopy(text, finish);
    }
  }

  function fallbackCopy(text, done) {
    const ta = document.createElement("textarea");
    ta.value = text;
    ta.style.position = "fixed";
    ta.style.opacity = "0";
    document.body.appendChild(ta);
    ta.select();
    try { document.execCommand("copy"); } catch (e) {}
    document.body.removeChild(ta);
    done();
  }

  function downloadFile(fileName, content) {
    const blob = new Blob([content], { type: "application/javascript;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = fileName.endsWith(".js") ? fileName : fileName + ".js";
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(() => URL.revokeObjectURL(url), 500);
    showToast("Скачан " + a.download);
  }

  function initNavbar() {
    const nav = document.getElementById("site-nav");
    const menuBtn = document.getElementById("nav-menu");
    const panel = document.getElementById("mobile-nav");
    if (!nav) return;

    const onScroll = () => nav.setAttribute("data-scrolled", window.scrollY > 24 ? "true" : "false");
    window.addEventListener("scroll", onScroll, { passive: true });
    onScroll();

    if (menuBtn && panel) {
      const setOpen = (v) => {
        panel.setAttribute("data-open", v ? "true" : "false");
        panel.setAttribute("aria-hidden", v ? "false" : "true");
        menuBtn.setAttribute("aria-expanded", v ? "true" : "false");
      };
      menuBtn.addEventListener("click", () => setOpen(panel.getAttribute("data-open") !== "true"));
      panel.querySelectorAll("a").forEach((a) => a.addEventListener("click", () => setOpen(false)));
      document.addEventListener("pointerdown", (e) => {
        if (panel.getAttribute("data-open") === "true" && !nav.contains(e.target)) setOpen(false);
      });
      document.addEventListener("keydown", (e) => {
        if (e.key === "Escape" && panel.getAttribute("data-open") === "true") setOpen(false);
      });
      window.addEventListener("resize", () => {
        if (window.innerWidth > 900) setOpen(false);
      });
    }
  }

  function initBackToTop() {
    const btn = document.getElementById("docs-top");
    if (!btn) return;
    const sync = () => btn.classList.toggle("show", window.scrollY > 480);
    window.addEventListener("scroll", sync, { passive: true });
    btn.addEventListener("click", () => window.scrollTo({ top: 0, behavior: "smooth" }));
    sync();
  }

  function hydrateStaticCode() {
    document.querySelectorAll("pre[data-code]").forEach((pre) => {
      const raw = pre.textContent;
      pre.dataset.raw = raw;
      pre.innerHTML = highlightJs(raw);
    });
    document.querySelectorAll("[data-copy-target]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const block = btn.closest(".code-block");
        const pre = block ? block.querySelector("pre") : null;
        if (pre) copyText(pre.dataset.raw || pre.textContent, btn);
      });
    });
  }

  function initTabs() {
    document.querySelectorAll("[data-tabs]").forEach((group) => {
      const buttons = group.querySelectorAll(".seg-tabs button");
      const panels = group.querySelectorAll(".tab-panel");
      buttons.forEach((btn) => {
        btn.addEventListener("click", () => {
          const id = btn.dataset.tab;
          buttons.forEach((b) => b.classList.toggle("active", b === btn));
          panels.forEach((p) => p.classList.toggle("active", p.dataset.panel === id));
        });
      });
    });
  }

  let activeApiGroup = "all";
  let activeApiId = DATA.apis[0].id;
  let apiQuery = "";

  function renderApiSection() {
    const groupBar = document.getElementById("api-groups");
    const nav = document.getElementById("api-nav");
    const detail = document.getElementById("api-detail");
    if (!groupBar || !nav || !detail) return;

    if (!groupBar.dataset.ready) {
      groupBar.dataset.ready = "1";
      groupBar.innerHTML = DATA.apiGroups.map((g) =>
        '<button class="' + (g.id === activeApiGroup ? "active" : "") + '" type="button" data-group="' + g.id + '">' + esc(g.label) + '</button>'
      ).join("");
      groupBar.querySelectorAll("button").forEach((b) => {
        b.addEventListener("click", () => {
          activeApiGroup = b.dataset.group;
          groupBar.querySelectorAll("button").forEach((x) => x.classList.toggle("active", x === b));
          renderApiList();
        });
      });
      const input = document.getElementById("api-search");
      if (input) {
        input.addEventListener("input", () => {
          apiQuery = input.value.trim().toLowerCase();
          renderApiList();
        });
      }
    }
    renderApiList();
  }

  function filteredApis() {
    return DATA.apis.filter((api) => {
      if (activeApiGroup !== "all" && api.group !== activeApiGroup) return false;
      if (!apiQuery) return true;
      if (api.name.toLowerCase().includes(apiQuery) || api.desc.toLowerCase().includes(apiQuery)) return true;
      return api.methods.some((m) => m.sig.toLowerCase().includes(apiQuery) || m.desc.toLowerCase().includes(apiQuery));
    });
  }

  function renderApiList(highlightSig) {
    const nav = document.getElementById("api-nav");
    const detail = document.getElementById("api-detail");
    const list = filteredApis();
    if (list.length === 0) {
      nav.innerHTML = '<div style="padding:10px;color:var(--dim);font-size:12px">Не найдено</div>';
      detail.innerHTML = '<div style="padding:20px;color:var(--dim);text-align:center">Попробуйте другой запрос.</div>';
      return;
    }
    if (!list.some((a) => a.id === activeApiId)) {
      activeApiId = list[0].id;
    }
    nav.innerHTML = list.map((api) =>
      '<button class="' + (api.id === activeApiId ? "api-ns-btn active" : "api-ns-btn") + '" type="button" data-api="' + api.id + '">' + esc(api.name) + '</button>'
    ).join("");
    nav.querySelectorAll("button").forEach((b) => {
      b.addEventListener("click", () => {
        activeApiId = b.dataset.api;
        renderApiList();
      });
    });

    const current = list.find((a) => a.id === activeApiId) || list[0];
    const methods = apiQuery
      ? current.methods.filter((m) =>
          current.name.toLowerCase().includes(apiQuery)
          || m.sig.toLowerCase().includes(apiQuery)
          || m.desc.toLowerCase().includes(apiQuery))
      : current.methods;

    detail.innerHTML =
      '<div class="api-detail-head">' +
        '<h3>' + esc(current.name) + '</h3>' +
        '<p>' + esc(current.desc) + '</p>' +
      '</div>' +
      '<div class="code-block" style="margin-top:0;margin-bottom:14px">' +
        '<div class="code-head">' +
          '<span class="code-title">' + esc(current.name) + '</span>' +
          '<button class="copy-btn" type="button" id="api-example-copy">Копировать</button>' +
        '</div>' +
        '<pre>' + highlightJs(current.example) + '</pre>' +
      '</div>' +
      '<div class="method-list">' +
        methods.map((m) => {
          const isFlash = highlightSig && m.sig === highlightSig;
          return '<div class="method-row' + (isFlash ? ' flash' : '') + '">' +
            '<div class="method-sig-row">' +
              '<span class="method-sig">' + esc(m.sig) + '</span>' +
              '<span class="method-ret">' + esc(m.ret) + '</span>' +
            '</div>' +
            '<div class="method-desc">' + esc(m.desc) + '</div>' +
          '</div>';
        }).join("") +
      '</div>';

    const copyBtn = document.getElementById("api-example-copy");
    if (copyBtn) copyBtn.addEventListener("click", () => copyText(current.example, copyBtn));

    if (highlightSig) {
      const targetRow = detail.querySelector(".method-row.flash");
      if (targetRow) {
        targetRow.scrollIntoView({ behavior: "smooth", block: "center" });
        setTimeout(() => targetRow.classList.remove("flash"), 2000);
      }
    }
  }

  let eventQuery = "";
  let eventCat = "Все";

  function renderEvents() {
    const tbody = document.getElementById("events-tbody");
    const catBar = document.getElementById("events-cats");
    const input = document.getElementById("events-search");
    if (!tbody || !catBar) return;

    if (!catBar.dataset.ready) {
      catBar.dataset.ready = "1";
      const cats = ["Все"].concat(Array.from(new Set(DATA.events.map((e) => e.cat))));
      catBar.innerHTML = cats.map((c) => '<button class="' + (c === eventCat ? "active" : "") + '" type="button" data-cat="' + esc(c) + '">' + esc(c) + '</button>').join("");
      catBar.querySelectorAll("button").forEach((b) => {
        b.addEventListener("click", () => {
          eventCat = b.dataset.cat;
          catBar.querySelectorAll("button").forEach((x) => x.classList.toggle("active", x === b));
          renderEvents();
        });
      });
      if (input) {
        input.addEventListener("input", () => {
          eventQuery = input.value.trim().toLowerCase();
          renderEvents();
        });
      }
    }

    const rows = DATA.events.filter((ev) => {
      if (eventCat !== "Все" && ev.cat !== eventCat) return false;
      if (!eventQuery) return true;
      return ev.key.toLowerCase().includes(eventQuery)
        || ev.cb.toLowerCase().includes(eventQuery)
        || ev.desc.toLowerCase().includes(eventQuery)
        || ev.cat.toLowerCase().includes(eventQuery);
    });

    tbody.innerHTML = rows.length
      ? rows.map((ev) =>
          '<tr>' +
            '<td><span class="inline-code">' + esc(ev.cb) + '</span></td>' +
            '<td><span class="inline-code">' + esc(ev.key) + '</span></td>' +
            '<td>' + esc(ev.cat) + '</td>' +
            '<td>' + (ev.cancel ? '<span class="inline-code">cancel()</span>' : '<span style="color:var(--dim)">—</span>') + '</td>' +
            '<td>' + esc(ev.desc) + '</td>' +
          '</tr>'
        ).join("")
      : '<tr><td colspan="5" style="text-align:center;color:var(--dim);padding:20px">События не найдены</td></tr>';
  }

  let activeRecipeCat = "Все";
  let recipeQuery = "";

  function renderRecipes() {
    const bar = document.getElementById("recipe-cats");
    const grid = document.getElementById("recipe-grid");
    const search = document.getElementById("recipe-search");
    if (!bar || !grid) return;

    if (!bar.dataset.ready) {
      bar.dataset.ready = "1";
      const cats = ["Все"].concat(Array.from(new Set(DATA.recipes.map((r) => r.category))));
      bar.innerHTML = cats.map((c) => '<button class="' + (c === activeRecipeCat ? "active" : "") + '" type="button" data-rcat="' + esc(c) + '">' + esc(c) + '</button>').join("");
      bar.querySelectorAll("button").forEach((b) => {
        b.addEventListener("click", () => {
          activeRecipeCat = b.dataset.rcat;
          bar.querySelectorAll("button").forEach((x) => x.classList.toggle("active", x === b));
          renderRecipes();
        });
      });
      if (search) {
        search.addEventListener("input", () => {
          recipeQuery = search.value.trim().toLowerCase();
          renderRecipes();
        });
      }
    }

    const items = DATA.recipes.filter((r) => {
      if (activeRecipeCat !== "Все" && r.category !== activeRecipeCat) return false;
      if (!recipeQuery) return true;
      return r.title.toLowerCase().includes(recipeQuery)
        || r.desc.toLowerCase().includes(recipeQuery)
        || r.file.toLowerCase().includes(recipeQuery)
        || r.category.toLowerCase().includes(recipeQuery)
        || r.code.toLowerCase().includes(recipeQuery);
    });
    grid.innerHTML = items.length ? items.map((r) =>
      '<article class="recipe-card" id="recipe-' + esc(r.id) + '">' +
        '<div class="recipe-head">' +
          '<h3>' + esc(r.title) + '</h3>' +
          '<span class="inline-code">' + esc(r.file) + '</span>' +
        '</div>' +
        '<p>' + esc(r.desc) + '</p>' +
        '<div class="code-block">' +
          '<div class="code-head">' +
            '<span class="code-title">' + esc(r.file) + '</span>' +
            '<div class="code-actions">' +
              '<button class="copy-btn" type="button" data-rcopy="' + esc(r.id) + '">Копировать</button>' +
              '<button class="copy-btn" type="button" data-rdl="' + esc(r.id) + '">Скачать .js</button>' +
            '</div>' +
          '</div>' +
          '<pre>' + highlightJs(r.code) + '</pre>' +
        '</div>' +
      '</article>'
    ).join("") : '<div class="surface" style="text-align:center;color:var(--dim);padding:24px">Скрипты не найдены</div>';

    grid.querySelectorAll("[data-rcopy]").forEach((btn) => {
      const rec = DATA.recipes.find((r) => r.id === btn.dataset.rcopy);
      if (rec) btn.addEventListener("click", () => copyText(rec.code, btn));
    });
    grid.querySelectorAll("[data-rdl]").forEach((btn) => {
      const rec = DATA.recipes.find((r) => r.id === btn.dataset.rdl);
      if (rec) btn.addEventListener("click", () => downloadFile(rec.file, rec.code));
    });
  }

  function renderCliAndFaq() {
    const cli = document.getElementById("cli-tbody");
    if (cli) {
      cli.innerHTML = DATA.cliCommands.map((c) =>
        '<tr><td><span class="inline-code">' + esc(c.cmd) + '</span></td><td>' + esc(c.desc) + '</td></tr>'
      ).join("");
    }
    const faq = document.getElementById("faq-list");
    if (faq) {
      let openIdx = 0;
      const drawFaq = () => {
        faq.innerHTML = DATA.faq.map((f, idx) => {
          const isOpen = idx === openIdx;
          return '<div class="faq-item">' +
            '<button type="button" aria-expanded="' + (isOpen ? "true" : "false") + '" data-faq="' + idx + '">' +
              '<span>' + esc(f.q) + '</span>' +
              '<svg width="17" height="17" viewBox="0 0 17 17" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">' +
                '<path d="M3.5 8.5h10"/>' +
                '<path class="faq-toggle-bar" d="M8.5 3.5v10"/>' +
              '</svg>' +
            '</button>' +
            '<div class="faq-body"' + (isOpen ? "" : " hidden") + '>' + esc(f.a) + '</div>' +
          '</div>';
        }).join("");
        faq.querySelectorAll("button[data-faq]").forEach((btn) => {
          btn.addEventListener("click", () => {
            const idx = Number(btn.dataset.faq);
            openIdx = openIdx === idx ? -1 : idx;
            drawFaq();
          });
        });
      };
      drawFaq();
    }
  }

  function initBuilder() {
    const out = document.getElementById("builder-code");
    const fnameEl = document.getElementById("builder-filename");
    if (!out) return;

    const getVal = (id, def) => {
      const el = document.getElementById(id);
      return el && el.value.trim() ? el.value.trim() : def;
    };
    const isChecked = (id) => {
      const el = document.getElementById(id);
      return Boolean(el && el.checked);
    };

    let generated = "";

    function rebuild() {
      const name = getVal("b-name", "MyModule");
      const desc = getVal("b-desc", "Пользовательский скрипт");
      const author = getVal("b-author", "User");
      const category = getVal("b-category", "Misc");
      const safeFile = name.toLowerCase().replace(/[^a-z0-9_-]+/g, "-") + ".js";
      if (fnameEl) fnameEl.textContent = safeFile;

      const useSettings = isChecked("b-opt-settings");
      const useHud = isChecked("b-opt-hud");
      const useCmd = isChecked("b-opt-cmd");
      const useStorage = isChecked("b-opt-storage");
      const evTick = isChecked("b-ev-tick");
      const ev2d = isChecked("b-ev-2d");
      const ev3d = isChecked("b-ev-3d");
      const evAttack = isChecked("b-ev-attack");
      const evPacket = isChecked("b-ev-packet");
      const evChat = isChecked("b-ev-chat");

      const lines = [];
      if (useStorage) lines.push("var counter = 0;", "");
      lines.push("var script = {");
      lines.push('    name: "' + name.replace(/"/g, '\\"') + '",');
      lines.push('    description: "' + desc.replace(/"/g, '\\"') + '",');
      lines.push('    author: "' + author.replace(/"/g, '\\"') + '",');
      lines.push('    version: "1.0",');
      lines.push('    category: "' + category + '",');

      if (useSettings) {
        lines.push("");
        lines.push("    settings: {");
        lines.push('        enabledLog: { type: "boolean", name: "Сообщать в чат", value: true },');
        lines.push('        radius: { type: "slider", name: "Радиус", value: 16.0, min: 4.0, max: 64.0 },');
        lines.push('        accent: { type: "color", name: "Цвет", value: "#C7C7CF" }');
        lines.push("    },");
      }

      if (useCmd) {
        const cmdName = name.toLowerCase().replace(/[^a-z0-9]/g, "") || "mycmd";
        lines.push("");
        lines.push("    commands: {");
        lines.push("        " + cmdName + ": {");
        lines.push('            description: "Команда скрипта ' + name.replace(/"/g, '\\"') + '",');
        lines.push("            run: function (args, raw) {");
        lines.push('                chat("' + name.replace(/"/g, '\\"') + ': " + (raw || "готово"));');
        lines.push("            }");
        lines.push("        }");
        lines.push("    },");
      }

      lines.push("");
      lines.push("    onEnable: function () {");
      if (useStorage) lines.push('        counter = storage.getInt("counter", 0);');
      if (useSettings) lines.push('        if (cfg.enabledLog) notify("' + name.replace(/"/g, '\\"') + ' включён");');
      else lines.push('        notify("' + name.replace(/"/g, '\\"') + ' включён");');
      if (useHud) {
        lines.push('        hud.widget("' + name.replace(/"/g, '\\"') + '", 18, 86, 160, 42, function (w, ctx, alpha) {');
        lines.push("            var x = w.getX(), y = w.getY();");
        lines.push("            gfx.glass(x, y, w.getWidth(), w.getHeight(), 8, alpha);");
        lines.push('            gfx.bold("' + name.replace(/"/g, '\\"') + '", x + 10, y + 8, 5.6, theme.text(alpha));');
        lines.push('            gfx.text("HP " + me.totalHealth().toFixed(1) + " · " + client.fps() + " FPS", x + 10, y + 23, 5.2, theme.textDim(alpha));');
        lines.push("        });");
      }
      lines.push("    },");

      lines.push("");
      lines.push("    onDisable: function () {");
      if (useStorage) {
        lines.push('        storage.set("counter", counter);');
        lines.push("        storage.save();");
      }
      lines.push("    }");

      if (evTick) {
        lines[lines.length - 1] += ",";
        lines.push("", "    onTick: function () {", "        if (!me.present()) return;", "    }");
      }
      if (ev2d) {
        lines[lines.length - 1] += ",";
        lines.push("", "    onRender2d: function () {", "        if (!me.present()) return;", '        gfx.text("' + name.replace(/"/g, '\\"') + '", 14, 14, 5.5, ' + (useSettings ? "cfg.accent" : "theme.text(230)") + ");", "    }");
      }
      if (ev3d) {
        lines[lines.length - 1] += ",";
        lines.push("", "    onRender3d: function () {", "        var target = combat.target();", "        if (!target) return;", "        gfx.esp(target, " + (useSettings ? "cfg.accent" : 'color.hex("#E8E8ED")') + ", 1.4, true, false);", "    }");
      }
      if (evAttack) {
        lines[lines.length - 1] += ",";
        lines.push("", "    onAttack: function (event) {");
        if (useStorage) lines.push('        counter = storage.inc("counter", 1);');
        lines.push('        console.log("Attack:", combat.targetName());', "    }");
      }
      if (evPacket) {
        lines[lines.length - 1] += ",";
        lines.push("", "    onPacket: function (event) {", "        if (packets.isSend(event)) {", "            var name = packets.name(event);", "        }", "    }");
      }
      if (evChat) {
        lines[lines.length - 1] += ",";
        lines.push("", "    onChatReceive: function (event) {", "        var text = util.strip(String(event.getMessage()));", "    }");
      }

      lines.push("};");
      generated = lines.join("\n");
      out.dataset.raw = generated;
      out.innerHTML = highlightJs(generated);
    }

    document.querySelectorAll("#builder input, #builder select").forEach((el) => {
      el.addEventListener("input", rebuild);
      el.addEventListener("change", rebuild);
    });

    const copyBtn = document.getElementById("builder-copy");
    if (copyBtn) copyBtn.addEventListener("click", () => copyText(generated, copyBtn));
    const dlBtn = document.getElementById("builder-dl");
    if (dlBtn) dlBtn.addEventListener("click", () => downloadFile(fnameEl ? fnameEl.textContent : "script.js", generated));

    rebuild();
  }

  function buildSearchIndex() {
    const idx = [
      { kind: "Раздел", title: "Быстрый старт", desc: "Структура папки, первый скрипт и axelotol.d.ts", go: () => jump("#quickstart") },
      { kind: "Раздел", title: "Манифест и настройки", desc: "settings + cfg, module.add*, команды и require()", go: () => jump("#manifest") },
      { kind: "Раздел", title: "Справочник API", desc: "Все объекты и методы", go: () => jump("#api") },
      { kind: "Раздел", title: "События", desc: "Обработчики событий, on(), once(), off()", go: () => jump("#events") },
      { kind: "Раздел", title: "Примеры", desc: "Готовые скрипты для копирования и скачивания", go: () => jump("#examples") },
      { kind: "Раздел", title: "Конструктор скрипта", desc: "Сборка шаблона .js файла", go: () => jump("#builder") },
      { kind: "Раздел", title: "Команды в чате", desc: "Управление через .script", go: () => jump("#commands") }
    ];

    DATA.apis.forEach((api) => {
      idx.push({
        kind: "API",
        title: api.name,
        desc: api.desc,
        go: () => {
          activeApiGroup = "all";
          apiQuery = "";
          const s = document.getElementById("api-search");
          if (s) s.value = "";
          document.querySelectorAll("#api-groups button").forEach((b) => b.classList.toggle("active", b.dataset.group === "all"));
          activeApiId = api.id;
          renderApiList();
          jump("#api");
        }
      });
      api.methods.forEach((m) => {
        idx.push({
          kind: api.name,
          title: m.sig,
          desc: m.desc + " → " + m.ret,
          go: () => {
            activeApiGroup = "all";
            apiQuery = "";
            const s = document.getElementById("api-search");
            if (s) s.value = "";
            document.querySelectorAll("#api-groups button").forEach((b) => b.classList.toggle("active", b.dataset.group === "all"));
            activeApiId = api.id;
            jump("#api");
            setTimeout(() => renderApiList(m.sig), 80);
          }
        });
      });
    });

    DATA.events.forEach((ev) => {
      idx.push({
        kind: "Событие",
        title: ev.cb + " ('" + ev.key + "')",
        desc: ev.desc,
        go: () => {
          eventCat = "Все";
          eventQuery = ev.key.toLowerCase();
          const inp = document.getElementById("events-search");
          if (inp) inp.value = ev.key;
          document.querySelectorAll("#events-cats button").forEach((b) => b.classList.toggle("active", b.dataset.cat === "Все"));
          renderEvents();
          jump("#events");
        }
      });
    });

    DATA.recipes.forEach((r) => {
      idx.push({
        kind: "Пример",
        title: r.title,
        desc: r.desc,
        go: () => {
          activeRecipeCat = "Все";
          document.querySelectorAll("#recipe-cats button").forEach((b) => b.classList.toggle("active", b.dataset.rcat === "Все"));
          renderRecipes();
          jump("#recipe-" + r.id);
        }
      });
    });

    DATA.cliCommands.forEach((c) => {
      idx.push({ kind: "Команда", title: c.cmd, desc: c.desc, go: () => jump("#commands") });
    });

    DATA.faq.forEach((f) => {
      idx.push({ kind: "Вопрос", title: f.q, desc: f.a, go: () => jump("#faq") });
    });

    return idx;
  }

  function jump(selector) {
    const el = document.querySelector(selector);
    if (el) el.scrollIntoView({ behavior: "smooth", block: "start" });
  }

  function initSearchModal() {
    const backdrop = document.getElementById("search-modal");
    const input = document.getElementById("modal-search-input");
    const results = document.getElementById("modal-results");
    const closeBtn = document.getElementById("modal-close");
    if (!backdrop || !input || !results) return;

    const index = buildSearchIndex();
    let hits = [];
    let selected = 0;

    function openModal() {
      backdrop.classList.add("open");
      input.value = "";
      renderHits("");
      setTimeout(() => input.focus(), 20);
    }

    function closeModal() {
      backdrop.classList.remove("open");
    }

    function mark(text, q) {
      if (!q) return esc(text);
      const safe = q.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
      return esc(text).replace(new RegExp("(" + safe + ")", "ig"), "<mark>$1</mark>");
    }

    function renderHits(raw) {
      const q = raw.trim().toLowerCase();
      if (!q) {
        hits = index.slice(0, 10);
      } else {
        const terms = q.split(/\s+/).filter(Boolean);
        hits = index
          .map((item) => {
            const t = item.title.toLowerCase();
            const d = item.desc.toLowerCase();
            const k = item.kind.toLowerCase();
            let score = 0;
            for (const term of terms) {
              if (t === term) score += 100;
              else if (t.startsWith(term)) score += 60;
              else if (t.includes(term)) score += 35;
              else if (k.includes(term)) score += 20;
              else if (d.includes(term)) score += 12;
              else return null;
            }
            return { item, score };
          })
          .filter(Boolean)
          .sort((a, b) => b.score - a.score)
          .slice(0, 24)
          .map((x) => x.item);
      }
      selected = 0;
      if (!hits.length) {
        results.innerHTML = '<div class="search-empty">Ничего не найдено</div>';
        return;
      }
      results.innerHTML = hits.map((h, i) =>
        '<div class="search-hit' + (i === 0 ? " selected" : "") + '" data-idx="' + i + '">' +
          '<div>' +
            '<div class="search-hit-title">' + mark(h.title, q) + '</div>' +
            '<div class="search-hit-desc">' + mark(h.desc, q) + '</div>' +
          '</div>' +
          '<span class="search-hit-kind">' + esc(h.kind) + '</span>' +
        '</div>'
      ).join("");

      results.querySelectorAll(".search-hit").forEach((row) => {
        row.addEventListener("click", () => {
          const hit = hits[Number(row.dataset.idx)];
          closeModal();
          if (hit) hit.go();
        });
      });
    }

    function moveSelection(delta) {
      if (!hits.length) return;
      selected = (selected + delta + hits.length) % hits.length;
      results.querySelectorAll(".search-hit").forEach((el, i) => {
        el.classList.toggle("selected", i === selected);
        if (i === selected) el.scrollIntoView({ block: "nearest" });
      });
    }

    document.querySelectorAll("[data-open-search]").forEach((b) => b.addEventListener("click", openModal));
    if (closeBtn) closeBtn.addEventListener("click", closeModal);
    backdrop.addEventListener("click", (e) => { if (e.target === backdrop) closeModal(); });
    input.addEventListener("input", () => renderHits(input.value));
    input.addEventListener("keydown", (e) => {
      if (e.key === "ArrowDown") { e.preventDefault(); moveSelection(1); }
      else if (e.key === "ArrowUp") { e.preventDefault(); moveSelection(-1); }
      else if (e.key === "Enter" && hits[selected]) {
        e.preventDefault();
        const hit = hits[selected];
        closeModal();
        hit.go();
      } else if (e.key === "Escape") {
        closeModal();
      }
    });

    document.addEventListener("keydown", (e) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
        e.preventDefault();
        if (backdrop.classList.contains("open")) closeModal();
        else openModal();
      } else if (e.key === "Escape" && backdrop.classList.contains("open")) {
        closeModal();
      } else if (e.key === "/" && !backdrop.classList.contains("open") && !/INPUT|TEXTAREA|SELECT/.test(document.activeElement.tagName)) {
        e.preventDefault();
        openModal();
      }
    });
  }

  function initScrollSpy() {
    const sections = Array.from(document.querySelectorAll("section[id]"));
    const tocLinks = Array.from(document.querySelectorAll(".toc-link[href^='#']"));
    const topLinks = Array.from(document.querySelectorAll(".nav-links a[href^='#']"));
    if (!sections.length) return;

    function update() {
      const y = window.scrollY + 140;
      let current = sections[0].id;
      for (const sec of sections) {
        if (sec.offsetTop <= y) current = sec.id;
      }
      tocLinks.forEach((a) => a.classList.toggle("active", a.getAttribute("href") === "#" + current));
      topLinks.forEach((a) => a.classList.toggle("active", a.getAttribute("href") === "#" + current));
    }

    window.addEventListener("scroll", update, { passive: true });
    update();
  }

  document.addEventListener("DOMContentLoaded", () => {
    initNavbar();
    initBackToTop();
    hydrateStaticCode();
    initTabs();
    renderApiSection();
    renderEvents();
    renderRecipes();
    renderCliAndFaq();
    initBuilder();
    initSearchModal();
    initScrollSpy();
  });
})();
