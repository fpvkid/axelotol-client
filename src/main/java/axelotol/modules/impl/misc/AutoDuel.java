package axelotol.modules.impl.misc;
import com.google.common.collect.Lists;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.timer.TimerUtil;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@FunctionRegister(name = "AutoDuel", category = ModuleCategory.MISC, description = "Автоматизирует действия для дуэлей")
public class AutoDuel extends ModuleStructure {
    private final Pattern pattern = Pattern.compile("^\\w{3,16}$");
    private final SelectSetting mode = new SelectSetting("Режим", "Режим дуэли")
            .value("Шары", "Щит", "Шипы 3", "Незеритка", "Читерский рай", "Лук", "Классик", "Тотемы", "Нодебафф")
            .selected("Шары");
    private final SliderSettings slowTime = new SliderSettings("Скорость отправки", "Задержка между запросами")
            .setValue(500F).range(300F, 1000F);
    private final BooleanSetting babki = new BooleanSetting("Играть на деньги", "Ставка монет")
            .setValue(false);
    private final TextSetting money = new TextSetting("Монет", "Количество монет для ставки")
            .setText("10000")
            .visible(() -> babki.isValue());
    private double lastPosX, lastPosY, lastPosZ;
    private boolean hasPos;
    private final List<String> sent = Lists.newArrayList();
    private final TimerUtil counter = TimerUtil.create();
    private final TimerUtil counter2 = TimerUtil.create();
    private final TimerUtil counterChoice = TimerUtil.create();
    private final TimerUtil counterTo = TimerUtil.create();

    public AutoDuel() {
        super();
        settings(mode, slowTime, babki, money);
    }

    @Override
    public void activate() {
        counter.resetCounter();
        counter2.resetCounter();
        counterChoice.resetCounter();
        counterTo.resetCounter();
        sent.clear();
        if (mc.player != null) {
            lastPosX = mc.player.getX();
            lastPosY = mc.player.getY();
            lastPosZ = mc.player.getZ();
            hasPos = true;
        } else {
            hasPos = false;
        }
        super.activate();
    }

    @Override
    public void deactivate() {
        hasPos = false;
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        handleDuelLogic();
        handleScreenInteraction();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getType() == PacketEvent.Type.RECEIVE && event.getPacket() instanceof GameMessageS2CPacket chat) {
            String text = chat.content().getString().toLowerCase(Locale.ROOT);
            if ((text.contains("начало") && text.contains("через") && text.contains("секунд")) || text.contains("во время поединка запрещено")) {
                mc.execute(() -> setState(false));
            }
        }
    }
    private void handleDuelLogic() {
        if (!hasPos) {
            lastPosX = mc.player.getX();
            lastPosY = mc.player.getY();
            lastPosZ = mc.player.getZ();
            hasPos = true;
        }
        double dst = Math.sqrt(Math.pow(lastPosX - mc.player.getX(), 2) + Math.pow(lastPosY - mc.player.getY(), 2) + Math.pow(lastPosZ - mc.player.getZ(), 2));
        if (dst > 500) {
            setState(false);
            return;
        }
        lastPosX = mc.player.getX();
        lastPosY = mc.player.getY();
        lastPosZ = mc.player.getZ();
        List<String> players = getOnlinePlayers();
        if (counter2.hasTimeElapsed(800L * Math.max(1, players.size()))) {
            sent.clear();
            counter2.resetCounter();
        }
        for (String player : players) {
            if (!sent.contains(player) && !player.equals(mc.player.getGameProfile().name())) {
                if (counter.hasTimeElapsed((long) slowTime.getValue())) {
                    sendDuelRequest(player);
                    sent.add(player);
                    counter.resetCounter();
                }
            }
        }
    }
    private void sendDuelRequest(String player) {
        if (babki.isValue()) {
            mc.player.networkHandler.sendChatCommand("duel " + player + " " + money.getText());
        } else {
            mc.player.networkHandler.sendChatCommand("duel " + player);
        }
    }
    private void handleScreenInteraction() {
        if (mc.currentScreen != null && mc.player.currentScreenHandler instanceof ScreenHandler chest) {
            String title = mc.currentScreen.getTitle().getString().toLowerCase(Locale.ROOT);
            if (title.contains("выбор набора")) {
                if (counterChoice.hasTimeElapsed(150)) {
                    int slotId = getKitSlot();
                    if (slotId >= 0) {
                        mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, slotId, 0, SlotActionType.QUICK_MOVE, mc.player);
                    }
                    counterChoice.resetCounter();
                }
            } else if (title.contains("настройка поединка")) {
                if (counterTo.hasTimeElapsed(150)) {
                    mc.interactionManager.clickSlot(chest.syncId, 0, 0, SlotActionType.QUICK_MOVE, mc.player);
                    counterTo.resetCounter();
                }
            }
        }
    }
    private int getKitSlot() {
        return switch (mode.getSelected()) {
            case "Щит" -> 0;
            case "Шипы 3" -> 1;
            case "Лук" -> 2;
            case "Тотемы" -> 3;
            case "Нодебафф" -> 4;
            case "Шары" -> 5;
            case "Классик" -> 6;
            case "Читерский рай" -> 7;
            case "Незеритка" -> 8;
            default -> -1;
        };
    }

    private List<String> getOnlinePlayers() {
        return mc.player.networkHandler.getPlayerList().stream()
                .map(PlayerListEntry::getProfile)
                .map(GameProfile::name)
                .filter(profileName -> pattern.matcher(profileName).matches())
                .collect(Collectors.toList());
    }
}
