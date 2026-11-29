package axelotol.modules.module.script;

import axelotol.util.config.storage.AxelotolPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ScriptDts {
    private ScriptDts() {}

    public static void write() {
        Path file = AxelotolPaths.scripts().resolve("axelotol.d.ts");
        AxelotolPaths.ensureDirectory(AxelotolPaths.scripts());
        try {
            Files.writeString(file, SOURCE, StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }

    private static final String SOURCE = """
declare function chat(text: any): void;
declare function print(text: any): void;
declare function cmd(text: string): void;
declare function say(text: string): void;
declare function notify(text: string): void;
declare function on(event: ScriptEventName, fn: (event?: any) => void): boolean;
declare function once(event: ScriptEventName, fn: (event?: any) => void): boolean;
declare function off(event: ScriptEventName, fn?: Function): boolean;
declare function setTimeout(fn: () => void, ms: number): number;
declare function setInterval(fn: () => void, ms: number): number;
declare function setImmediate(fn: () => void): number;
declare function clearTimeout(id: number): boolean;
declare function clearInterval(id: number): boolean;
declare function clearAllTimers(): void;
declare function require(path: string): any;

declare const Java: {
  type(className: string): any;
  from(collection: any): any[];
};

declare const console: {
  log(...args: any[]): void;
  info(...args: any[]): void;
  warn(...args: any[]): void;
  error(...args: any[]): void;
  table(obj: any): void;
  time(label?: string): void;
  timeEnd(label?: string): number;
  clear(): void;
};

type ScriptEventName =
  | "tick" | "render2d" | "render3d" | "attack" | "key" | "move" | "jump"
  | "rotation" | "packet" | "chatSend" | "chatReceive" | "interact"
  | "entitySpawn" | "slotClick" | "useItem" | "sound" | "screen" | "screenClose"
  | "death" | "worldLoad" | "worldChange" | "gameLeft" | "moduleToggle"
  | "hotbarUpdate" | "blockBreak" | "input" | "camera" | "fov"
  | "travel" | "strafe" | "push" | "collision" | "swimming" | "firework"
  | "mouseRotation" | "cameraPosition" | "entityColor" | "boundingBox"
  | "handAnimation" | "handOffset" | "swingDuration" | "hotbarScroll"
  | "handledScreen" | "text";

declare const mc: any;
declare const player: any;
declare const world: any;
declare const cfg: Record<string, any>;
declare const module: ScriptModuleApi;
declare const events: ScriptModuleApi;
declare const me: ScriptPlayerApi;
declare const combat: ScriptCombatApi;
declare const color: ScriptColorApi;
declare const commands: ScriptCommandsApi;
declare const worlds: ScriptWorldApi;
declare const chats: ScriptChatApi;
declare const r3d: ScriptRender3dApi;
declare const tasks: ScriptTaskApi;
declare const net: ScriptNetApi;
declare const macros: ScriptMacroApi;
declare const ways: ScriptWayApi;
declare const container: ScriptContainerApi;
declare const predict: ScriptPredictApi;
declare const scoreboard: ScriptScoreboardApi;
declare const alerts: ScriptAlertsApi;
declare const engine: ScriptEngineApi;
declare const client: ScriptClientApi;
declare const util: ScriptUtilApi;
declare const keys: ScriptKeysApi;
declare const storage: ScriptStorageApi;
declare const shader: ScriptShaderApi;
declare const packets: ScriptPacketApi;
declare const inv: ScriptInventoryApi;
declare const rotation: ScriptRotationApi;
declare const hud: ScriptHudApi;
declare const http: ScriptHttpApi;
declare const move: ScriptMoveApi;
declare const math: ScriptMathApi;
declare const gfx: ScriptGfxApi;
declare const block: ScriptBlockApi;
declare const entity: ScriptEntityApi;
declare const env: ScriptEnvApi;
declare const screen: ScriptScreenApi;
declare const sound: ScriptSoundApi;
declare const interact: ScriptInteractApi;
declare const files: ScriptFilesApi;
declare const config: ScriptConfigApi;
declare const anim: ScriptAnimApi;
declare const theme: ScriptThemeApi;
declare const bus: ScriptBusApi;
declare const debug: ScriptDebugApi;
declare const party: ScriptPartyApi;
declare const seq: { create(): ScriptSeq };

declare const Fonts: any;
declare const Palette: any;
declare const Render2D: any;
declare const Render3D: any;
declare const Chat: any;
declare const Ui: any;
declare const UiTheme: any;
declare const HudKit: any;
declare const Icon: any;

interface ScriptVec {
  x: number; y: number; z: number;
  add(dx: number, dy: number, dz: number): ScriptVec;
  plus(other: ScriptVec): ScriptVec;
  minus(other: ScriptVec): ScriptVec;
  mul(factor: number): ScriptVec;
  withY(value: number): ScriptVec;
  floor(): ScriptVec;
  length(): number;
  flat(): number;
  norm(): ScriptVec;
  dot(other: ScriptVec): number;
  cross(other: ScriptVec): ScriptVec;
  dist(other: ScriptVec): number;
  lerp(other: ScriptVec, delta: number): ScriptVec;
  rotateY(degrees: number): ScriptVec;
  yaw(): number;
  pitch(): number;
}

interface ScriptPlayerApi {
  present(): boolean; name(): string; uuid(): string;
  x(): number; y(): number; z(): number;
  pos(): ScriptVec; eyes(): ScriptVec; velocity(): ScriptVec;
  yaw(): number; pitch(): number;
  health(): number; maxHealth(): number; absorption(): number; totalHealth(): number;
  hunger(): number; saturation(): number; level(): number; xp(): number;
  armor(): number; air(): number; hurtTime(): number; age(): number;
  fallDistance(): number; speed(): number;
  onGround(): boolean; inWater(): boolean; inLava(): boolean;
  sprinting(): boolean; sneaking(): boolean; swimming(): boolean; gliding(): boolean;
  usingItem(): boolean; useTicks(): number; cooldown(): number; canCrit(): boolean;
  held(): string; offhand(): string; slot(): number; totems(): number;
  effects(): string[]; hasEffect(id: string): boolean; effectAmp(id: string): number;
  lookingAt(): any; lookingBlock(): ScriptVec | null;
}

interface ScriptCombatApi {
  target(): any; auraTarget(): any; crosshair(): any;
  inCombat(): boolean; attacking(): boolean; reach(): number;
  cooldown(): number; canCrit(): boolean;
  hurtTime(): number; targetHurtTime(): number; targetHealth(): number;
  targetName(): string; targetDistance(): number;
  isBot(e: any): boolean; isFriend(e: any): boolean; isEnemy(e: any): boolean;
  enemies(range: number): any[]; nearest(range: number): any;
  totems(): number; attack(e: any): void; attackSafe(e: any, swing: boolean): void;
  swing(): void; recordClick(): void; cps(): number;
}

interface ScriptColorApi {
  rgb(r: number, g: number, b: number): number;
  rgba(r: number, g: number, b: number, a: number): number;
  argb(a: number, r: number, g: number, b: number): number;
  hex(text: string): number; toHex(color: number): string;
  hsv(h: number, s: number, v: number): number;
  hsva(h: number, s: number, v: number, a: number): number;
  rainbow(periodMs: number, offset: number): number;
  lerp(from: number, to: number, t: number): number;
  alpha(color: number, alpha: number): number;
  opacity(color: number, factor: number): number;
  brighten(color: number, factor: number): number;
  darken(color: number, factor: number): number;
  red(color: number): number; green(color: number): number;
  blue(color: number): number; alphaOf(color: number): number;
  themeAccent(alpha: number): number; themeText(alpha: number): number;
}

interface ScriptCommandsApi {
  register(name: string, handler: (args: string[], raw: string) => void): boolean;
  register(name: string, description: string, handler: (args: string[], raw: string) => void): boolean;
  unregister(name: string): boolean;
  unregisterAll(): number;
  exists(name: string): boolean;
  list(): { name: string; description: string; owner: string }[];
}

interface ScriptWorldApi {
  present(): boolean; dimension(): string;
  entityCount(): number; playerCount(): number;
  players(): string[]; entities(): any[];
  spawnPos(): ScriptVec; borderSize(): number; borderCenter(): ScriptVec;
  seaLevel(): number; heightAt(x: number, z: number): number;
  isChunkLoaded(x: number, z: number): boolean;
  raycastBlock(maxDist: number, fluids: boolean): { x: number; y: number; z: number; side: string; id: string } | null;
  raycastEntity(maxDist: number): any;
  canSeePoint(x: number, y: number, z: number): boolean;
  findBlocks(ids: string[], radius: number, limit: number): ScriptVec[];
  difficulty(): string; timeOfDay(): number; weather(): string; moonPhase(): number;
}

interface ScriptChatApi {
  info(msg: any): void; ok(msg: any): void; warn(msg: any): void;
  error(msg: any): void; hint(msg: any): void; raw(msg: any): void;
  header(title: string): void; row(key: string, value: any): void;
  say(msg: string): void; command(cmd: string): void; clear(): void;
  strip(text: string): string; colorize(text: string): string;
  copy(text: any): void; clipboard(): string;
}

interface ScriptRender3dApi {
  box(x: number, y: number, z: number, w: number, h: number, d: number, color: number, lineWidth: number, fill: boolean): void;
  block(x: number, y: number, z: number, color: number, fill: boolean): void;
  entity(entity: any, color: number, lineWidth: number, fill: boolean): void;
  line(x1: number, y1: number, z1: number, x2: number, y2: number, z2: number, color: number, width: number): void;
  path(points: any[], color: number, width: number): void;
  circle(x: number, y: number, z: number, radius: number, segments: number, color: number): void;
  ring(x: number, y: number, z: number, radius: number, yOffset: number, color: number): void;
  sphere(x: number, y: number, z: number, radius: number, color: number): void;
  beam(x: number, y: number, z: number, height: number, color: number): void;
  tracer(entity: any, color: number, width: number): void;
  tracerTo(x: number, y: number, z: number, color: number, width: number): void;
  label(text: string, x: number, y: number, z: number, size: number, color: number): void;
  tag(text: string, entity: any, yOffset: number, size: number, color: number): void;
  cameraPos(): ScriptVec; cameraYaw(): number; cameraPitch(): number;
  distanceFromCamera(x: number, y: number, z: number): number;
}

interface ScriptTaskApi {
  inTicks(ticks: number, fn: () => void): number;
  everyTicks(ticks: number, fn: () => void): number;
  waitUntil(condition: () => boolean, thenFn: () => void, timeoutTicks?: number): number;
  cooldown(key: string, millis: number): boolean;
  remaining(key: string): number;
  throttle(key: string, millis: number, fn: () => void): boolean;
  debounce(key: string, millis: number, fn: () => void): void;
  cancel(id: number): boolean; activeCount(): number; clear(): void;
}

interface ScriptNetApi {
  server(): string; ip(): string; port(): number; ping(): number;
  tps(): number; online(): number; tabNames(): string[];
  hasPlayer(name: string): boolean;
  getJson(url: string, cb: (status: number, data: any) => void): void;
  postJson(url: string, payload: any, cb: (status: number, data: any) => void): void;
  webhook(url: string, content: string, cb?: (status: number, body: string) => void): void;
}

interface ScriptMacroApi {
  bind(keyName: string, fn: (key: string) => void): boolean;
  hold(keyName: string, onDown: ((key: string) => void) | null, onUp: ((key: string) => void) | null): boolean;
  unbind(keyName: string): boolean;
  boundKeys(): string[];
  clear(): void;
  clipboardGet(): string;
  clipboardSet(text: any): void;
}

interface ScriptWayApi {
  all(): { name: string; x: number; y: number; z: number; server: string; dist: number }[];
  forServer(): { name: string; x: number; y: number; z: number; server: string; dist: number }[];
  names(): string[]; exists(name: string): boolean;
  get(name: string): { name: string; x: number; y: number; z: number; server: string; dist: number } | null;
  add(name: string, x: number, y: number, z: number): boolean;
  addHere(name: string): boolean; remove(name: string): boolean;
  clear(): void; count(): number; distance(name: string): number;
  nearest(): { name: string; x: number; y: number; z: number; server: string; dist: number } | null;
}

interface ScriptContainerItem {
  slot: number; empty: boolean; id: string; name: string;
  count: number; maxCount: number; damage: number; maxDamage: number;
  durability: number; enchanted: boolean; enchants: Record<string, number>; lore: string[];
  armorSlot?: string;
}

interface ScriptContainerApi {
  open(): boolean; title(): string; syncId(): number;
  size(): number; containerSize(): number;
  slot(index: number): ScriptContainerItem | null;
  items(): ScriptContainerItem[]; containerItems(): ScriptContainerItem[];
  find(query: string): number; findAll(query: string): ScriptContainerItem[];
  findByEnchant(enchantQuery: string, minLevel: number): ScriptContainerItem[];
  cursor(): ScriptContainerItem | null;
  click(slot: number, button: number, action?: string): boolean;
  quickMove(slot: number): boolean; swap(slot: number, hotbarSlot: number): boolean;
  drop(slot: number, wholeStack?: boolean): boolean; close(): void;
  itemInfo(invSlot: number): ScriptContainerItem | null;
  armorInfo(): ScriptContainerItem[];
}

interface ScriptPredictApi {
  player(ticks: number): { x: number; y: number; z: number; vx: number; vy: number; vz: number; onGround: boolean; fallDistance: number; inWater: boolean; horizontalCollision: boolean } | null;
  path(ticks: number): ScriptVec[];
  willFall(ticks: number, minFall: number): boolean;
  entity(entity: any, ticks: number): ScriptVec;
  pearlTo(x: number, y: number, z: number): { yaw: number; pitch: number; ticks: number; error: number; vx: number; vy: number; vz: number } | null;
  pearlAt(entity: any): { yaw: number; pitch: number; ticks: number; error: number; vx: number; vy: number; vz: number } | null;
  projectile(x: number, y: number, z: number, vx: number, vy: number, vz: number, gravity: number, drag: number, maxTicks: number): ScriptVec[];
}

interface ScriptScoreboardApi {
  title(): string; rawLines(): string[]; lines(): string[];
  findLine(contains: string): string; numberAfter(prefix: string): number;
  teamOf(playerName: string): string; prefixOf(playerName: string): string; suffixOf(playerName: string): string;
  bossBars(): { name: string; rawName: string; percent: number; color: string }[];
  tabHeader(): string; tabFooter(): string;
}

interface ScriptAlertsApi {
  info(text: any, ms?: number): void; ok(text: any, ms?: number): void;
  warn(text: any, ms?: number): void; warnUnique(id: string, text: any, ms: number): void;
  error(text: any, ms?: number): void;
  totem(victim: string, count: number): void; ownTotem(left: number): void; kill(victim: string): void;
  clear(): void;
  friends(): string[]; isFriend(name: string): boolean; addFriend(name: string): void; removeFriend(name: string): void;
  staff(): string[]; isStaff(name: string): boolean; addStaff(name: string): void; removeStaff(name: string): void;
  vanishedStaff(): string[]; normalizeFont(text: string): string; expand(text: string): string;
}

interface ScriptEngineApi {
  timer(): number; setTimer(factor: number): void; resetTimer(): void;
  scripts(): { name: string; file: string; category: string; enabled: boolean; active: boolean; cpuMs: number; handlers: number; error: string }[];
  isLoaded(name: string): boolean; enableScript(name: string): boolean;
  disableScript(name: string): boolean; toggleScript(name: string): boolean;
  reloadScript(name: string): boolean; reloadAll(): void;
  eval(code: string): string; evalIn(scriptName: string, code: string): string;
  memoryUsedMb(): number; memoryMaxMb(): number; fps(): number; uptimeMs(): number;
  platform(): string; threads(): number; javaClass(className: string): any;
}

interface ScriptClientApi {
  name(): string; version(): string; prefix(): string; inGame(): boolean;
  fps(): number; screenWidth(): number; screenHeight(): number;
  mouseX(): number; mouseY(): number; time(): number;
  serverAddress(): string; username(): string; moduleNames(): string[];
  isEnabled(name: string): boolean; enable(name: string): boolean;
  disable(name: string): boolean; toggle(name: string): boolean;
  module(name: string): any; notify(msg: string): void; notifyError(msg: string): void;
  command(cmd: string): void; say(msg: string): void;
  isFriend(name: string): boolean; addFriend(name: string): void;
  removeFriend(name: string): void; isStaff(name: string): boolean;
}

interface ScriptUtilApi {
  clamp(v: number, min: number, max: number): number;
  lerp(a: number, b: number, t: number): number;
  round(v: number, digits: number): number;
  random(min: number, max: number): number; randomInt(min: number, max: number): number;
  format(v: number, digits: number): string; formatTime(ms: number): string;
  duration(ms: number): string; commas(v: number): string; compact(v: number): string;
  clock(): string; date(pattern: string): string; now(): number; nanos(): number; uuid(): string;
  strip(text: string): string; truncate(text: string, max: number): string;
  base64(text: string): string; unbase64(text: string): string;
  hex(value: number): string; unhex(text: string): number;
  color(r: number, g: number, b: number, a: number): number; alpha(c: number, a: number): number;
  distanceTo(entity: any): number; players(): any[]; entities(): any[];
  nearestPlayer(max: number): any; nearestEntity(max: number): any;
  crosshairTarget(): any; lookingAtBlock(): any;
  yawTo(entity: any): number; pitchTo(entity: any): number;
  holdingItem(itemId: string): boolean; health(): number; speed(): number;
}

interface ScriptKeysApi {
  code(name: string): number; name(code: number): string;
  isPressed(key: string | number): boolean; mouse(button: number): boolean;
  shift(): boolean; ctrl(): boolean; alt(): boolean;
  bound(binding: string): boolean; bindCode(binding: string): number;
  typing(): boolean; event(keyEvent: any): number;
  down(keyEvent: any, name: string): boolean; released(keyEvent: any, name: string): boolean;
  names(): string[];
}

interface ScriptStorageApi {
  reload(): void; save(): boolean; has(key: string): boolean;
  getString(key: string, fallback: string): string;
  getNumber(key: string, fallback: number): number;
  getInt(key: string, fallback: number): number;
  getBoolean(key: string, fallback: boolean): boolean;
  set(key: string, value: any): void;
  inc(key: string, delta: number): number; toggle(key: string): boolean;
  getList(key: string): string[]; setList(key: string, values: any[]): void;
  push(key: string, value: any): number;
  size(): number; remove(key: string): void; clear(): void; keys(): string[];
  toJson(): string; fromJson(json: string): void;
}

interface ScriptModuleApi {
  getName(): string; getDescription(): string; getAuthor(): string; getVersion(): string;
  isState(): boolean; setState(state: boolean): void;
  addBoolean(name: string, def: boolean): any;
  addSlider(name: string, def: number, min: number, max: number): any;
  addIntSlider(name: string, def: number, min: number, max: number): any;
  addSelect(name: string, def: string, modes: string[]): any;
  addMultiSelect(name: string, options: string[]): any;
  addText(name: string, def: string): any;
  addColor(name: string, defColor: number): any;
  addBind(name: string, defKey: number): any;
  addButton(name: string, label: string, action: () => void): any;
  addGroup(name: string, def: boolean): any;
  on(event: ScriptEventName, fn: Function): boolean;
  once(event: ScriptEventName, fn: Function): boolean;
  off(event: ScriptEventName, fn?: Function): boolean;
  parseJson(json: string): any; stringifyJson(value: any): string;
}

interface ScriptGfxApi {
  rect(x: number, y: number, w: number, h: number, color: number): void;
  round(x: number, y: number, w: number, h: number, r: number, color: number): void;
  outline(x: number, y: number, w: number, h: number, r: number, t: number, color: number): void;
  hairline(x: number, y: number, w: number, h: number, r: number, color: number): void;
  gradient(x: number, y: number, w: number, h: number, r: number, top: number, bottom: number): void;
  shadow(x: number, y: number, w: number, h: number, r: number, alpha: number): void;
  softShadow(x: number, y: number, w: number, h: number, r: number, alpha: number, spread: number): void;
  glow(x: number, y: number, w: number, h: number, r: number, color: number, strength: number): void;
  card(x: number, y: number, w: number, h: number, r: number, alpha: number): void;
  plate(x: number, y: number, w: number, h: number, r: number, alpha: number): void;
  inset(x: number, y: number, w: number, h: number, r: number, alpha: number): void;
  glass(x: number, y: number, w: number, h: number, r: number, alpha: number): void;
  chip(x: number, y: number, w: number, h: number, r: number, alpha: number, accent: number): void;
  keycap(x: number, y: number, w: number, h: number, r: number, pressed: number, alpha: number): void;
  divider(x: number, y: number, w: number, alpha: number): void;
  dot(cx: number, cy: number, diameter: number, color: number): void;
  bar(x: number, y: number, w: number, h: number, progress: number, alpha: number): void;
  meter(x: number, y: number, w: number, h: number, progress: number, color: number, alpha: number): void;
  blur(x: number, y: number, w: number, h: number, blurR: number, r: number, tint: number): void;
  arc(cx: number, cy: number, size: number, thick: number, deg: number, rot: number, color: number): void;
  ring(cx: number, cy: number, size: number, thick: number, color: number): void;
  line(x1: number, y1: number, x2: number, y2: number, thick: number, color: number): void;
  poly(points: number[][], thick: number, color: number): void;
  icon(name: string, x: number, y: number, size: number, color: number): void;
  iconCentered(name: string, cx: number, cy: number, size: number, color: number): void;
  iconSpinning(name: string, cx: number, cy: number, size: number, color: number, deg: number): void;
  text(value: string, x: number, y: number, size: number, color: number): void;
  textCenter(value: string, cx: number, y: number, size: number, color: number): void;
  textRight(value: string, right: number, y: number, size: number, color: number): void;
  bold(value: string, x: number, y: number, size: number, color: number): void;
  title(value: string, x: number, y: number, size: number, color: number): void;
  code(value: string, x: number, y: number, size: number, color: number): void;
  width(value: string, size: number): number; height(size: number): number;
  clip(value: string, maxW: number, size: number): string;
  wrap(value: string, maxW: number, size: number, limit: number): string[];
  box3(x: number, y: number, z: number, w: number, h: number, d: number, color: number, thick: number, line: boolean, fill: boolean): void;
  blockBox(x: number, y: number, z: number, color: number, thick: number, fill: boolean): void;
  entityBox(e: any, color: number, thick: number, line: boolean, fill: boolean): void;
  esp(e: any, color: number, thick: number, line: boolean, fill: boolean): void;
  line3(x1: number, y1: number, z1: number, x2: number, y2: number, z2: number, thick: number, color: number): void;
  circle3(x: number, y: number, z: number, radius: number, segments: number, color: number): void;
  text3(value: string, x: number, y: number, z: number, size: number, color: number): void;
  tracer(e: any, color: number, thick: number): void;
  series(name: string, value: number): void;
  graph(name: string, x: number, y: number, w: number, h: number, color: number): void;
  seriesLast(name: string): number; seriesAvg(name: string): number; seriesClear(name: string): void;
  color(r: number, g: number, b: number, a: number): number;
  hsb(h: number, s: number, b: number, a: number): number;
  withAlpha(color: number, alpha: number): number;
  mix(from: number, to: number, delta: number): number;
  rainbow(periodMs: number, offset: number): number;
  icons(): string[];
}

interface ScriptEntityApi {
  name(e: any): string; type(e: any): string; id(e: any): number;
  dist(e: any): number; flatDist(e: any): number;
  pos(e: any): ScriptVec; eyes(e: any): ScriptVec; velocity(e: any): ScriptVec;
  speed(e: any): number; health(e: any): number; maxHealth(e: any): number;
  absorption(e: any): number; armor(e: any): number;
  yaw(e: any): number; pitch(e: any): number; width(e: any): number; height(e: any): number;
  alive(e: any): boolean; onGround(e: any): boolean; sneaking(e: any): boolean;
  sprinting(e: any): boolean; invisible(e: any): boolean; visible(e: any): boolean;
  isPlayer(e: any): boolean; isLiving(e: any): boolean; isMob(e: any): boolean;
  isHostile(e: any): boolean; isItem(e: any): boolean; isSelf(e: any): boolean;
  friend(e: any): boolean; staff(e: any): boolean;
  held(e: any): string; offhand(e: any): string; gear(e: any, slot: string): string;
  effect(e: any, id: string): number; effects(e: any): string[];
  crystalDamage(x: number, y: number, z: number, e: any): number;
  exposure(x: number, y: number, z: number, e: any): number;
  byName(name: string): any; byId(id: number): any;
  all(r: number): any[]; players(r: number): any[]; hostiles(r: number): any[];
  animals(r: number): any[]; items(r: number): any[]; living(r: number): any[];
  ofType(typeId: string, r: number): any[];
  closest(list: any[]): any; weakest(list: any[]): any;
}

interface ScriptBlockApi {
  id(x: number, y: number, z: number): string; name(x: number, y: number, z: number): string;
  is(x: number, y: number, z: number, blockId: string): boolean;
  isAir(x: number, y: number, z: number): boolean; isSolid(x: number, y: number, z: number): boolean;
  isPassable(x: number, y: number, z: number): boolean; isLiquid(x: number, y: number, z: number): boolean;
  isReplaceable(x: number, y: number, z: number): boolean;
  hardness(x: number, y: number, z: number): number;
  light(x: number, y: number, z: number): number; skyLight(x: number, y: number, z: number): number;
  biome(x: number, y: number, z: number): string; top(x: number, z: number): number;
  pos(): ScriptVec; below(): string; inside(): string;
  canStand(x: number, y: number, z: number): boolean; center(x: number, y: number, z: number): ScriptVec;
  find(blockId: string, radius: number): ScriptVec[]; nearest(blockId: string, radius: number): ScriptVec | null;
  count(blockId: string, radius: number): number;
  target(): ScriptVec | null; targetSide(): string; raycast(dist: number): ScriptVec | null;
  inReach(x: number, y: number, z: number): boolean;
  place(): boolean; placeAt(x: number, y: number, z: number, side: string, hotbar: number): void;
  destroy(x: number, y: number, z: number): boolean; breaking(): boolean;
}

interface ScriptMoveApi {
  speed(): number; perTick(): number; velocity(): ScriptVec;
  setVelocity(x: number, y: number, z: number): void; push(x: number, y: number, z: number): void;
  stop(): void; boost(bpt: number): void;
  direction(bpt: number): ScriptVec; strafe(fwd: number, side: number, bpt: number): ScriptVec;
  moving(): boolean; moveYaw(): number; groundDistance(): number;
  onGround(): boolean; inWater(): boolean; inLava(): boolean;
  flying(): boolean; elytra(): boolean; sprinting(): boolean; sneaking(): boolean;
  fallDistance(): number; jump(): void;
  pressed(key: string): boolean; press(key: string, down: boolean): void;
  input(): ScriptVec; w(): boolean; a(): boolean; s(): boolean; d(): boolean;
}

interface ScriptInventoryApi {
  size(): number; find(id: string): number; findHotbar(id: string): number; findInventory(id: string): number;
  has(id: string): boolean; total(id: string): number; firstEmpty(): number;
  ids(): string[]; id(slot: number): string; label(slot: number): string;
  count(slot: number): number; stackSize(slot: number): number;
  empty(slot: number): boolean; enchanted(slot: number): boolean;
  durability(slot: number): number; damage(slot: number): number; maxDamage(slot: number): number;
  held(): string; offhand(): string; armor(slot: string): string; selected(): number;
  swap(from: number, to: number): void; hotbar(inv: number, hot: number): void;
  toOffhand(slot: number): void; select(hotbar: number): void; selectSilent(hotbar: number): void;
  saveSlot(): void; restoreSlot(): void;
  click(slot: number, button: number, type?: string): void;
  drop(slot: number, whole: boolean): void; close(): void;
  eating(): boolean; elytra(): number; hasElytra(): boolean; rotate(id: string): boolean;
}

interface ScriptRotationApi {
  gcd(): number; sens(): number; yaw(): number; pitch(): number;
  serverYaw(): number; serverPitch(): number; outgoingYaw(): number; outgoingPitch(): number;
  look(yaw: number, pitch: number): void; silent(yaw: number, pitch: number): void;
  at(entity: any): void; atPoint(x: number, y: number, z: number): void;
  atBlock(x: number, y: number, z: number): void;
  yawTo(x: number, y: number, z: number): number; pitchTo(x: number, y: number, z: number): number;
  diff(from: number, to: number): number; distance(yaw: number, pitch: number): number;
  facing(entity: any, fovDeg: number): boolean; step(from: number, to: number, maxStep: number): number;
  vector(yaw: number, pitch: number): ScriptVec; snapped(yaw: number, pitch: number): ScriptVec;
  onGrid(yaw: number, pitch: number): boolean;
}

interface ScriptPacketApi {
  isSend(e: any): boolean; isReceive(e: any): boolean;
  cancel(e: any): void; cancelled(e: any): boolean;
  name(packet: any): string; is(packet: any, match: string): boolean;
  raw(e: any): any; replace(e: any, packet: any): void;
  send(packet: any): void; sendSilent(packet: any): void;
  field(packet: any, name: string): any; fields(packet: any): string[];
  move(x: number, y: number, z: number, onGround: boolean): any;
  moveFull(x: number, y: number, z: number, yaw: number, pitch: number, onGround: boolean): any;
  look(yaw: number, pitch: number, onGround: boolean): any;
  ground(onGround: boolean): any; slot(hotbar: number): any;
  swing(offhand: boolean): any; useItem(offhand: boolean): any;
  command(mode: string): any;
  action(action: string, x: number, y: number, z: number, face: string): any;
  closeScreen(): any;
}

interface ScriptShaderApi {
  compile(frag: string, vert?: string): any;
  fromFile(fragPath: string, vertPath?: string): any;
  uniform(shader: any, name: string, value: any): void;
  draw(shader: any, x: number, y: number, w: number, h: number, radius?: number): void;
  kawase(x: number, y: number, w: number, h: number, r?: number): void;
  glass(x: number, y: number, w: number, h: number, r?: number): void;
  bloom(x: number, y: number, w: number, h: number, r?: number): void;
  chroma(amount: number): void; distort(amount: number): void;
  fullscreen(shader: any): void; closeAll(): void;
}

interface ScriptHudApi {
  widget(name: string, x: number, y: number, w: number, h: number, draw: (w: any, ctx: any, alpha: number) => void): any;
  remove(name: string): boolean; removeAll(): number; exists(name: string): boolean;
  list(): string[]; move(name: string, x: number, y: number): boolean;
  resize(name: string, w: number, h: number): boolean;
  enable(name: string, value: boolean): boolean; enabled(name: string): boolean;
  scale(name: string, value: number): boolean; opacity(name: string, value: number): boolean;
  anchor(name: string, corner: string, ox: number, oy: number): boolean;
  get(name: string): any;
}

interface ScriptHttpApi {
  get(url: string, cb: (status: number, body: string) => void): void;
  post(url: string, body: string, cb: (status: number, body: string) => void): void;
  put(url: string, body: string, cb: (status: number, body: string) => void): void;
  patch(url: string, body: string, cb: (status: number, body: string) => void): void;
  delete(url: string, cb: (status: number, body: string) => void): void;
  head(url: string, cb: (status: number, body: string) => void): void;
  getSync(url: string): string; postSync(url: string, body: string): string;
  request(method: string, url: string, body: string, cb: (status: number, body: string) => void): void;
  download(url: string, fileName: string, cb: (status: number, body: string) => void): void;
  header(name: string, value: string): ScriptHttpApi; clearHeaders(): ScriptHttpApi;
  bearer(token: string): ScriptHttpApi; basicAuth(user: string, pass: string): ScriptHttpApi;
  timeout(seconds: number): ScriptHttpApi; encode(text: string): string;
  query(url: string, key: string, value: string): string;
}

interface ScriptMathApi {
  clamp(v: number, min: number, max: number): number;
  lerp(a: number, b: number, t: number): number;
  map(v: number, a1: number, b1: number, a2: number, b2: number): number;
  smooth(t: number): number; approach(cur: number, dst: number, step: number): number;
  damp(cur: number, dst: number, dt: number, rate: number): number;
  ease(name: string, t: number): number;
  wrap(deg: number): number; angleDiff(a: number, b: number): number;
  rad(deg: number): number; deg(rad: number): number;
  dist(x1: number, y1: number, z1: number, x2: number, y2: number, z2: number): number;
  flatDist(x1: number, z1: number, x2: number, z2: number): number;
  vec(x: number, y: number, z: number): ScriptVec;
  fromAngle(yaw: number, pitch: number, len: number): ScriptVec;
  rand(min: number, max: number): number; randInt(min: number, max: number): number;
  chance(p: number): boolean; gauss(mean: number, dev: number): number;
  noise(pos: number, seed: number): number; fbm(pos: number, octaves: number, seed: number): number;
  pulse(periodMs: number): number; sweep(periodMs: number): number;
  sum(arr: number[]): number; avg(arr: number[]): number;
  min(arr: number[]): number; max(arr: number[]): number;
  median(arr: number[]): number; stdev(arr: number[]): number;
}

interface ScriptEnvApi {
  time(): number; ticks(): number; day(): number; hour(): number;
  night(): boolean; raining(): boolean; thundering(): boolean; moon(): number;
  difficulty(): string; dimension(): string; nether(): boolean; end(): boolean;
  singleplayer(): boolean; server(): string;
  tps(): number; tickMs(): number; tickRatio(): number; lagging(): boolean; tpsFresh(): boolean;
  ping(playerName?: string): number; online(): number; names(): string[];
  bottom(): number; topY(): number;
}

interface ScriptScreenApi {
  width(): number; height(): number; centerX(): number; centerY(): number;
  scale(): number; mouseX(): number; mouseY(): number;
  open(): string; isGui(): boolean; isChat(): boolean; isInventory(): boolean; close(): void;
  project(x: number, y: number, z: number): ScriptVec | null;
  inFront(x: number, y: number, z: number): boolean;
  inFrustum(x: number, y: number, z: number, radius: number): boolean;
  box(entity: any): number[] | null;
  clip(x: number, y: number, w: number, h: number): void; clipEnd(): void;
  hovered(x: number, y: number, w: number, h: number): boolean;
  hit(mx: number, my: number, x: number, y: number, w: number, h: number): boolean;
}

interface ScriptSoundApi {
  play(id: string, volume?: number, pitch?: number): void;
  playAt(id: string, x: number, y: number, z: number, volume: number, pitch: number): void;
  click(): void; on(): void; off(): void; ping(): void;
  volume(): number; names(): string[];
}

interface ScriptInteractApi {
  attack(e: any): void; attackSafe(e: any, swing: boolean): void; attackTarget(): void;
  use(): void; useOffhand(): void; useEntity(e: any): void;
  swing(): void; swingOffhand(): void; jump(): void;
  place(x: number, y: number, z: number, face: string, hotbar: number, silent: boolean, swing: boolean): void;
  placeHeld(x: number, y: number, z: number): void;
  mine(x: number, y: number, z: number, face: string): boolean; stopMining(): void;
  busy(): boolean; inReach(x: number, y: number, z: number): boolean;
  aimedAt(x: number, y: number, z: number): boolean; aimedAtEntity(e: any): boolean;
  target(): any; targetBlock(): ScriptVec | null; drop(wholeStack: boolean): void;
  slot(hotbar?: number): number; slotSilent(hotbar: number): void;
  sprint(v: boolean): void; sneak(v: boolean): void; elytra(): void;
}

interface ScriptFilesApi {
  dir(): string; axelotolDir(): string; path(name: string): string;
  exists(name: string): boolean; mkdir(name: string): boolean;
  read(name: string): string; lines(name: string): string[];
  write(name: string, text: string): boolean; append(name: string, text: string): boolean;
  copy(src: string, dst: string): boolean; move(src: string, dst: string): boolean;
  delete(name: string): boolean; size(name: string): number; modified(name: string): number;
  list(subDir?: string): string[];
  readBase64(name: string): string; writeBase64(name: string, base64: string): boolean;
  readScript(relPath: string): string; writeScript(relPath: string, text: string): boolean;
  json(name: string): any; saveJson(name: string, value: any): boolean;
}

interface ScriptConfigApi {
  modules(): string[]; enabled(mod: string): boolean; category(mod: string): string;
  bind(mod: string): number; setBind(mod: string, key: number): boolean;
  settings(mod: string): string[]; has(mod: string, setting: string): boolean;
  type(mod: string, setting: string): string; get(mod: string, setting: string): any;
  set(mod: string, setting: string, value: any): boolean;
  toggle(mod: string, setting: string): boolean; pick(mod: string, setting: string, option: string): boolean;
  options(mod: string, setting: string): string[];
  min(mod: string, setting: string): number; max(mod: string, setting: string): number;
  save(): void; profile(): string; profiles(): string[];
  saveProfile(name: string): boolean; loadProfile(name: string): boolean;
}

interface ScriptAnimApi {
  spring(initial: number, stiffness: number): any; watch(): any;
  to(name: string, target: number, rate: number): number;
  fade(name: string, visible: boolean, rate: number): number;
  count(name: string, target: number, perSec: number): number;
  value(name: string): number; set(name: string, val: number): void; reset(name: string): void;
  type(name: string, text: string, cps: number): string;
  mark(name: string): void; since(name: string): number;
  flash(name: string, durationMs: number): number;
  blink(periodMs: number): boolean; cycle(periodMs: number, steps: number): number;
  pulse(periodMs: number): number; sweep(periodMs: number): number; clear(): void;
}

interface ScriptThemeApi {
  accent(a: number): number; accentSoft(a: number): number; accentDeep(a: number): number;
  text(a: number): number; textDim(a: number): number; textFaint(a: number): number;
  base(a: number): number; bg(a: number): number; raised(a: number): number;
  inset(a: number): number; line(a: number): number; lineSoft(a: number): number;
  good(a: number): number; warn(a: number): number; bad(a: number): number;
  state(ok: boolean, a: number): number; gauge(ratio: number, a: number): number;
  light(): boolean; size(v: number): number; unit(): number;
}

interface ScriptBusApi {
  on(topic: string, handler: (payload: any) => void): void;
  off(topic?: string): void;
  emit(topic: string, payload?: any): number;
  topics(): string[]; set(key: string, value: any): void; get(key: string): any;
  has(key: string): boolean; keys(): string[]; clear(): void;
}

interface ScriptDebugApi {
  watch(name: string, value: any): void; watches(): string[]; unwatch(name: string): void;
  clear(): void; time(label: string): void; timeEnd(label: string): number;
  measure(body: () => void, repeats: number): number;
  type(value: any): string; keys(value: any): string[]; dump(value: any): string;
  log(value: any): void; error(value: any): void;
  check(condition: boolean, message: string): boolean;
  console(limit: number): string[]; timings(): string[]; memory(): number; errors(): number;
}

interface ScriptPartyApi {
  present(): boolean; name(): string; pin(): string; target(): string;
  protects(player: string): boolean; members(): any[]; member(player: string): any;
  pings(): any[]; share(player: string): void;
  ping(kind: "point" | "loot" | "danger" | "enemy", x: number, y: number, z: number, label?: string): void;
  chat(text: string): void;
}

interface ScriptSeq {
  delay(ms: number): ScriptSeq;
  then(step: () => void): ScriptSeq;
  repeat(times: number): ScriptSeq;
  duration(): number; run(): ScriptSeq; stop(): void;
}

interface ScriptManifest {
  name: string;
  description?: string;
  author?: string;
  version?: string;
  category?: "Combat" | "Movement" | "Render" | "Player" | "Misc";
  maxErrors?: number;
  autoEnable?: boolean;
  bind?: string | number;
  settings?: Record<string, any>;
  commands?: Record<string, ((args: string[], raw: string) => void) | { description?: string; run: (args: string[], raw: string) => void }>;
  onLoad?: () => void;
  onUnload?: () => void;
  onEnable?: () => void;
  onDisable?: () => void;
  onTick?: (e: any) => void;
  onRender2d?: (e: any) => void;
  onRender3d?: (e: any) => void;
  onAttack?: (e: any) => void;
  onKey?: (e: any) => void;
  onMove?: (e: any) => void;
  onJump?: (e: any) => void;
  onRotation?: (e: any) => void;
  onPacket?: (e: any) => void;
  onChatSend?: (e: any) => void;
  onChatReceive?: (e: any) => void;
  onInteract?: (e: any) => void;
  onEntitySpawn?: (e: any) => void;
  onSlotClick?: (e: any) => void;
  onUseItem?: (e: any) => void;
  onSound?: (e: any) => void;
  onScreen?: (e: any) => void;
  onScreenClose?: (e: any) => void;
  onDeath?: (e: any) => void;
  onWorldLoad?: (e: any) => void;
  onWorldChange?: (e: any) => void;
  onGameLeft?: (e: any) => void;
  onModuleToggle?: (e: any) => void;
  onHotbarUpdate?: (e: any) => void;
  onBlockBreak?: (e: any) => void;
  onInput?: (e: any) => void;
  onCamera?: (e: any) => void;
  onFov?: (e: any) => void;
  onTravel?: (e: any) => void;
  onStrafe?: (e: any) => void;
  onPush?: (e: any) => void;
  onCollision?: (e: any) => void;
  onSwimming?: (e: any) => void;
  onFirework?: (e: any) => void;
  onMouseRotation?: (e: any) => void;
  onCameraPosition?: (e: any) => void;
  onEntityColor?: (e: any) => void;
  onBoundingBox?: (e: any) => void;
  onHandAnimation?: (e: any) => void;
  onHandOffset?: (e: any) => void;
  onSwingDuration?: (e: any) => void;
  onHotbarScroll?: (e: any) => void;
  onHandledScreen?: (e: any) => void;
  onText?: (e: any) => void;
}

declare const script: ScriptManifest;
""";
}
