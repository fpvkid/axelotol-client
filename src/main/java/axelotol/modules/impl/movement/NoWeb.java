package axelotol.modules.impl.movement;

import lombok.Getter;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import java.util.ArrayDeque;

@FunctionRegister(name = "NoWeb", category = ModuleCategory.MOVEMENT, description = "Проход сквозь паутину: неподтверждённые блоки не замедляют")
public final class NoWeb extends ModuleStructure {
    private static final long ARM_DELAY = 120_000_000L;
    private static final long CORRECTION_HOLD = 400_000_000L;

    @Getter
    private final SliderSettings delay = new SliderSettings("Задержка", "Постоянная задержка подтверждений в миллисекундах")
            .range(30, 400).setValue(120);
    @Getter
    private final SliderSettings window = new SliderSettings("Окно", "Максимальное удержание в неподтверждённой паутине, мс")
            .range(200, 8000).setValue(1500);
    @Getter
    private final SliderSettings lookahead = new SliderSettings("Запас", "На сколько блоков вперёд работает удержание")
            .range(0F, 2F).setValue(0.8F);
    @Getter
    private final BooleanSetting sprint = new BooleanSetting("Спринт", "Разрешать спринт во время прохода").setValue(true);

    private static final class Held {
        final CommonPongC2SPacket packet;
        final long at;
        final LongArrayList blocks = new LongArrayList();

        Held(CommonPongC2SPacket packet, long at) {
            this.packet = packet;
            this.at = at;
        }
    }

    private final Object lock = new Object();
    private final ArrayDeque<Held> pings = new ArrayDeque<>();
    private final LongOpenHashSet blind = new LongOpenHashSet();
    private volatile long armed, resume, holdFrom;
    private volatile ClientPlayNetworkHandler handler;
    private volatile ClientWorld world;
    private Thread replay;

    public NoWeb() {
        settings(delay, window, lookahead, sprint);
    }

    public static NoWeb getInstance() {
        return Instance.get(NoWeb.class);
    }

    @Override
    public void activate() {
        synchronized (lock) {
            handler = mc.getNetworkHandler();
            world = mc.world;
            armed = System.nanoTime() + ARM_DELAY;
            resume = 0;
            holdFrom = 0;
            pings.clear();
            blind.clear();
        }
    }

    @Override
    public void deactivate() {
        finish(0);
    }

    public void block(BlockPos pos, BlockState state, ClientPlayNetworkHandler source) {
        if (!isState()) return;
        if (source != mc.getNetworkHandler() || world != mc.world || handler != mc.getNetworkHandler()) return;
        long now = System.nanoTime();
        if (now < armed || now < resume) return;
        if (!state.isOf(Blocks.COBWEB)) {
            synchronized (lock) { blind.remove(pos.asLong()); }
            return;
        }
        var player = mc.player;
        var level = mc.world;
        if (player == null || level == null || player.isSpectator()) return;

        if (level.getBlockState(pos).isOf(Blocks.COBWEB)) return;
        synchronized (lock) {
            Held held = pings.peekLast();
            if (held == null || blind.size() >= 8192) return;
            blind.add(pos.asLong());
            held.blocks.add(pos.asLong());
        }
    }

    public boolean ignoresWeb() {
        if (!isState()) return false;
        var player = mc.player;
        var level = mc.world;
        if (player == null || level == null || player.isSpectator() || player.hasVehicle()) return false;
        long now = System.nanoTime();
        if (now < armed || now < resume) return false;
        if (world != level || handler != mc.getNetworkHandler()) return false;
        Box bounds = player.getBoundingBox().contract(0.000001);
        boolean web = false;
        synchronized (lock) {
            for (BlockPos pos : BlockPos.iterate(BlockPos.ofFloored(bounds.minX, bounds.minY, bounds.minZ),
                    BlockPos.ofFloored(bounds.maxX, bounds.maxY, bounds.maxZ))) {
                if (!level.getBlockState(pos).isOf(Blocks.COBWEB)) continue;
                web = true;
                if (!blind.contains(pos.asLong())) return false;
            }
        }
        return web;
    }

    public boolean walking() {
        return isState() && sprint.isValue() && ignoresWeb();
    }

    public void correction() {
        finish(0);
        synchronized (lock) {
            resume = System.nanoTime() + CORRECTION_HOLD;
            armed = resume + ARM_DELAY;
            holdFrom = 0;
            blind.clear();
        }
    }

    public void beforeInput() {
        if (!isState()) {
            if (!pings.isEmpty()) finish(0);
            return;
        }
        if (world != mc.world || handler != mc.getNetworkHandler()) {
            finish(0);
            return;
        }
        long now = System.nanoTime();
        boolean inside;
        synchronized (lock) { inside = insideBlind(now); }
        long hold = window.getInt() * 1_000_000L;
        long base = delay.getInt() * 1_000_000L;
        java.util.ArrayList<Held> out = null;
        synchronized (lock) {
            if (inside) {
                if (holdFrom == 0) holdFrom = now;
            } else {
                holdFrom = 0;
            }
            boolean cap = inside && holdFrom != 0 && now - holdFrom > hold;
            if (inside && !cap) return;
            int size = pings.size();
            for (int i = 0; i < size; i++) {
                Held held = pings.peekFirst();
                if (held == null) break;
                if (!cap && now - held.at < base) break;
                pings.removeFirst();
                if (out == null) out = new java.util.ArrayList<>();
                out.add(held);
            }
        }
        if (out != null) release(out);
    }

    private void release(java.util.List<Held> batch) {
        batch.sort(java.util.Comparator.comparingInt(held -> Math.abs((int) (short) held.packet.getParameter())));
        for (Held held : batch) send(held);
    }

    private boolean insideBlind(long now) {
        var player = mc.player;
        var level = mc.world;
        if (player == null || level == null) return false;
        if (now < armed || now < resume) return false;
        Box bounds = player.getBoundingBox().expand(lookahead.getValue());
        boolean web = false;
        for (BlockPos pos : BlockPos.iterate(BlockPos.ofFloored(bounds.minX, bounds.minY, bounds.minZ),
                BlockPos.ofFloored(bounds.maxX, bounds.maxY, bounds.maxZ))) {
            if (!blind.contains(pos.asLong())) continue;
            if (level.getBlockState(pos).isOf(Blocks.COBWEB)) { web = true; break; }
        }
        return web;
    }

    @EventHandler(Priority.HIGHEST)
    public void onPacket(PacketEvent event) {
        if (!event.isSend()) {
            if (event.getPacket() instanceof PlayerPositionLookS2CPacket) correction();
            return;
        }
        if (!(event.getPacket() instanceof CommonPongC2SPacket pong)) return;
        if (Thread.currentThread() == replay || !isState()) return;
        if (mc.world == null || mc.getNetworkHandler() == null) return;
        synchronized (lock) {
            if (handler == null) { handler = mc.getNetworkHandler(); world = mc.world; }
            if (world != mc.world || handler != mc.getNetworkHandler()) return;
            long now = System.nanoTime();
            if (now < armed || now < resume) return;
            if (pings.size() >= 160) return;
            event.cancel();
            pings.addLast(new Held(pong, now));
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (world != mc.world || handler != mc.getNetworkHandler()) finish(0);
        keepSprint();
    }

    private void keepSprint() {
        var player = mc.player;
        if (player == null || !sprint.isValue() || !ignoresWeb()) return;

        if (player.hasStatusEffect(StatusEffects.SPEED)) {
            if (player.isSprinting()) player.setSprinting(false);
            return;
        }
        if (player.isSprinting()) return;
        if (mc.options == null || !mc.options.forwardKey.isPressed()) return;
        player.setSprinting(true);
    }

    @EventHandler
    public void onWorld(WorldChangeEvent event) {
        finish(0);
        synchronized (lock) { blind.clear(); holdFrom = 0; }
    }

    @EventHandler
    public void onLeave(GameLeftEvent event) {
        finish(0);
    }

    private void finish(long deadline) {
        if (!mc.isOnThread()) { mc.execute(() -> finish(deadline)); return; }
        synchronized (lock) {
            while (!pings.isEmpty()) send(pings.removeFirst());
            holdFrom = 0;
            blind.clear();
            if (isState()) {
                handler = mc.getNetworkHandler();
                world = mc.world;
                armed = Math.max(armed, System.nanoTime() + ARM_DELAY);
            } else {
                handler = null;
                world = null;
            }
        }
    }

    private void send(Held held) {
        var connection = handler;
        replay = Thread.currentThread();
        try {
            if (connection != null && connection == mc.getNetworkHandler() && connection.getConnection().isOpen()) {
                connection.sendPacket(held.packet);
            }
        } finally {
            replay = null;
        }
        for (int i = 0; i < held.blocks.size(); i++) blind.remove(held.blocks.getLong(i));
    }

    public String debug() {
        synchronized (lock) {
            return "held=" + pings.size() + " blind=" + blind.size() + (holdFrom != 0 ? " hold" : "");
        }
    }
}
