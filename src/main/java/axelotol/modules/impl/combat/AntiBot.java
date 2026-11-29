package axelotol.modules.impl.combat;

import lombok.Getter;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.Instance;
import axelotol.util.repository.friend.FriendUtils;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@FunctionRegister(name = "AntiBot", category = ModuleCategory.COMBAT, description = "Умная фильтрация античит-ботов и NPC")
public class AntiBot extends ModuleStructure {
    private static final long TAB_FLASH_MS = 450L;
    private static final int TAB_GRACE_TICKS = 5;

    private final SelectSetting mode = new SelectSetting("Режим", "Алгоритм определения ботов")
            .value("Умный", "ReallyWorld", "Matrix", "TabList")
            .selected("Умный");
    private final BooleanSetting removeBots = new BooleanSetting("Удалять ботов", "Удалять подтверждённых ботов из мира")
            .setValue(false);

    @Getter
    public final List<PlayerEntity> bots = new ArrayList<>();
    private final Set<UUID> botIds = ConcurrentHashMap.newKeySet();
    private final Set<UUID> hardBots = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> tabAddedAt = new ConcurrentHashMap<>();
    private final Set<UUID> tabFlashed = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Track> tracks = new HashMap<>();
    private final Map<String, UUID> legitNames = new HashMap<>();
    private String lastMode = "";

    public AntiBot() {
        super();
        settings(mode, removeBots);
    }
    public static AntiBot getInstance() {
        return Instance.get(AntiBot.class);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        clearState();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        clearState();
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        clearState();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!isState() || event.isSend()) return;
        var packet = event.getPacket();
        long now = System.currentTimeMillis();
        if (packet instanceof PlayerListS2CPacket list) {
            if (list.getActions().contains(PlayerListS2CPacket.Action.ADD_PLAYER)) {
                for (var entry : list.getPlayerAdditionEntries()) {
                    UUID id = entry.profileId();
                    if (id == null) continue;
                    tabAddedAt.put(id, now);
                }
            }
            if (tabAddedAt.size() > 512) pruneTabTimestamps(now);
        } else if (packet instanceof PlayerRemoveS2CPacket remove) {
            for (UUID id : remove.profileIds()) {
                Long added = tabAddedAt.remove(id);
                if (added != null && now - added <= TAB_FLASH_MS) {
                    tabFlashed.add(id);
                }
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) return;
        String activeMode = mode.getSelected();
        if (!activeMode.equals(lastMode)) {
            clearState();
            lastMode = activeMode;
        }
        ClientPlayNetworkHandler net = mc.getNetworkHandler();
        boolean selfOffline = isSelfOfflineMode(mc.player);
        String selfName = mc.player.getName().getString().toLowerCase(Locale.ROOT);
        UUID selfId = mc.player.getUuid();

        indexLegitNames(net, selfId, selfName);

        Set<UUID> seenNow = new HashSet<>();
        bots.clear();
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == null || player == mc.player) continue;
            UUID id = player.getUuid();
            seenNow.add(id);
            if (FriendUtils.isFriend(player)) {
                botIds.remove(id);
                hardBots.remove(id);
                continue;
            }
            Track track = tracks.computeIfAbsent(id, k -> new Track());
            updateTrack(track, player);

            PlayerListEntry entry = net != null ? net.getPlayerListEntry(id) : null;
            boolean hard = checkHard(player, id, entry, selfOffline, selfName, selfId, activeMode);
            if (hard) {
                hardBots.add(id);
                botIds.add(id);
                bots.add(player);
                if (removeBots.isValue()) player.discard();
                continue;
            }
            if (hardBots.contains(id)) {
                botIds.add(id);
                bots.add(player);
                if (removeBots.isValue()) player.discard();
                continue;
            }
            boolean soft = checkSoft(player, id, entry, track, activeMode);
            if (soft) {
                botIds.add(id);
                bots.add(player);
            } else {
                botIds.remove(id);
            }
        }
        pruneStale(seenNow);
    }

    private void indexLegitNames(ClientPlayNetworkHandler net, UUID selfId, String selfName) {
        legitNames.clear();
        legitNames.put(selfName, selfId);
        if (net == null) return;
        for (PlayerListEntry entry : net.getPlayerList()) {
            if (entry == null || entry.getProfile() == null) continue;
            String name = entry.getProfile().name();
            UUID id = entry.getProfile().id();
            if (name == null || id == null || isInvalidName(name)) continue;
            String key = name.toLowerCase(Locale.ROOT);
            if (key.equals(selfName)) continue;
            legitNames.putIfAbsent(key, id);
        }
    }

    private boolean checkHard(PlayerEntity player, UUID id, PlayerListEntry entry,
                              boolean selfOffline, String selfName, UUID selfId, String activeMode) {
        String name = player.getName().getString();
        if (isInvalidName(name)) return true;

        String key = name.toLowerCase(Locale.ROOT);
        if (key.equals(selfName) && !id.equals(selfId)) return true;
        UUID legitId = legitNames.get(key);
        if (legitId != null && !legitId.equals(id)) return true;

        if (tabFlashed.contains(id) && entry == null) return true;

        if (activeMode.equals("ReallyWorld")) {
            if (!isFloodgateUuid(id) && !id.equals(offlineUuid(name))) return true;
            if (hasMatrixBotKit(player) && entry != null && entry.getLatency() <= 0) return true;
            return false;
        }
        if (activeMode.equals("Умный") && selfOffline && !isFloodgateUuid(id)) {
            if (!id.equals(offlineUuid(name))) return true;
        }
        return false;
    }

    private boolean checkSoft(PlayerEntity player, UUID id, PlayerListEntry entry, Track track, String activeMode) {
        boolean missingTab = entry == null || entry.getProfile() == null || entry.getGameMode() == null;
        if (activeMode.equals("TabList")) {
            return missingTab && track.seenTicks >= TAB_GRACE_TICKS;
        }
        if (missingTab && track.seenTicks >= TAB_GRACE_TICKS) {
            return true;
        }
        if (activeMode.equals("ReallyWorld")) {
            return false;
        }

        int score = 0;
        if (track.orbitTicks >= 4 && !track.hadGround) score += 3;
        if (track.hoverTicks >= 8 && track.closeTicks >= 6 && !track.hadGround) score += 2;
        if (hasMatrixBotKit(player) && track.seenTicks <= 40 && !track.hadDamage) score += 2;
        if (entry != null && entry.getLatency() <= 0 && !track.hadGround && track.closeTicks >= 4) score += 1;
        if (player.isInvisible() && track.closeTicks >= 4 && track.orbitTicks >= 2) score += 2;

        int threshold = activeMode.equals("Matrix") ? 3 : 4;
        if (score >= threshold) {
            hardBots.add(id);
            return true;
        }
        return false;
    }

    private void updateTrack(Track track, PlayerEntity player) {
        track.seenTicks++;
        if (player.isOnGround()) track.hadGround = true;
        if (player.hurtTime > 0) track.hadDamage = true;

        Vec3d pos = player.getEntityPos();
        double dx = pos.x - mc.player.getX();
        double dy = pos.y - mc.player.getY();
        double dz = pos.z - mc.player.getZ();
        double horizSq = dx * dx + dz * dz;
        double distSq = horizSq + dy * dy;
        boolean close = distSq <= 36.0;
        if (close) track.closeTicks++;

        boolean exempt = player.isGliding() || player.isUsingRiptide() || player.hasVehicle()
                || player.isTouchingWater() || player.isInLava() || player.isClimbing()
                || player.getAbilities().flying;
        if (!exempt && close && !player.isOnGround() && Math.abs(pos.y - track.prevY) < 0.08 && track.hasPrev) {
            track.hoverTicks++;
        } else if (player.isOnGround() || exempt) {
            track.hoverTicks = 0;
        }

        float angle = (float) Math.toDegrees(Math.atan2(dz, dx));
        if (track.hasPrev && !exempt && isOrbitBotStep(horizSq, dy, angle, track.prevAngle, player.isOnGround())) {
            track.orbitTicks++;
        } else {
            track.orbitTicks = Math.max(0, track.orbitTicks - 1);
        }

        track.prevAngle = angle;
        track.prevY = pos.y;
        track.hasPrev = true;
    }

    private void pruneStale(Set<UUID> seenNow) {
        if (tracks.size() > seenNow.size() + 32) {
            tracks.keySet().retainAll(seenNow);
        }
        botIds.retainAll(seenNow);
        if (hardBots.size() > 256) hardBots.retainAll(seenNow);
        if (tabFlashed.size() > 256) tabFlashed.retainAll(seenNow);
    }

    private void pruneTabTimestamps(long now) {
        tabAddedAt.entrySet().removeIf(e -> now - e.getValue() > 5000L);
    }

    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    public static boolean isFloodgateUuid(UUID id) {
        return id != null && id.getMostSignificantBits() == 0L;
    }

    public static boolean isInvalidName(String name) {
        if (name == null || name.isEmpty()) return true;
        int start = (name.charAt(0) == '.' || name.charAt(0) == '*') ? 1 : 0;
        int len = name.length() - start;
        if (len < 3 || len > 16) return true;
        if (name.startsWith("CIT-") || name.startsWith("[NPC]")) return true;
        for (int i = start; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
            if (!ok) return true;
        }
        return false;
    }

    public static boolean isOrbitBotStep(double horizSq, double dy, float angleDeg, float prevAngleDeg, boolean onGround) {
        if (onGround || horizSq < 0.64 || horizSq > 30.25 || Math.abs(dy) > 4.5) return false;
        float delta = Math.abs(MathHelper.wrapDegrees(angleDeg - prevAngleDeg));
        return delta >= 22.0f && delta <= 165.0f;
    }

    private static boolean isSelfOfflineMode(PlayerEntity self) {
        if (self == null) return false;
        return self.getUuid().equals(offlineUuid(self.getName().getString()));
    }

    private static boolean hasMatrixBotKit(PlayerEntity entity) {
        int leather = 0;
        int iron = 0;
        if (isPlainLeather(entity.getEquippedStack(EquipmentSlot.HEAD), Items.LEATHER_HELMET)) leather++;
        if (isPlainLeather(entity.getEquippedStack(EquipmentSlot.CHEST), Items.LEATHER_CHESTPLATE)) leather++;
        if (isPlainLeather(entity.getEquippedStack(EquipmentSlot.LEGS), Items.LEATHER_LEGGINGS)) leather++;
        if (isPlainLeather(entity.getEquippedStack(EquipmentSlot.FEET), Items.LEATHER_BOOTS)) leather++;
        if (isPlain(entity.getEquippedStack(EquipmentSlot.HEAD), Items.IRON_HELMET)) iron++;
        if (isPlain(entity.getEquippedStack(EquipmentSlot.CHEST), Items.IRON_CHESTPLATE)) iron++;
        if (isPlain(entity.getEquippedStack(EquipmentSlot.LEGS), Items.IRON_LEGGINGS)) iron++;
        if (isPlain(entity.getEquippedStack(EquipmentSlot.FEET), Items.IRON_BOOTS)) iron++;
        return leather >= 4 || iron >= 4;
    }

    private static boolean isPlainLeather(ItemStack stack, Item item) {
        return stack.isOf(item) && !stack.contains(DataComponentTypes.DYED_COLOR) && !stack.hasEnchantments();
    }

    private static boolean isPlain(ItemStack stack, Item item) {
        return stack.isOf(item) && !stack.hasEnchantments();
    }

    public static boolean isBot(PlayerEntity entity) {
        if (entity == null) return false;
        AntiBot instance = getInstance();
        return instance != null && instance.isState() && instance.botIds.contains(entity.getUuid());
    }

    public boolean isBot(UUID uuid) {
        return isState() && uuid != null && botIds.contains(uuid);
    }

    @Override
    public void activate() {
        super.activate();
        clearState();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        clearState();
    }

    private void clearState() {
        bots.clear();
        botIds.clear();
        hardBots.clear();
        tabAddedAt.clear();
        tabFlashed.clear();
        tracks.clear();
        legitNames.clear();
    }

    private static final class Track {
        int seenTicks;
        int closeTicks;
        int hoverTicks;
        int orbitTicks;
        boolean hadGround;
        boolean hadDamage;
        boolean hasPrev;
        float prevAngle;
        double prevY;
    }
}
