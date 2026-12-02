package axelotol.modules.module;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import axelotol.modules.impl.combat.*;
import axelotol.modules.impl.player.NoInteract;
import axelotol.modules.impl.combat.AutoTotem;
import axelotol.modules.impl.misc.*;
import axelotol.modules.impl.misc.ItemParser;
import axelotol.modules.impl.movement.*;
import axelotol.modules.impl.player.*;
import axelotol.modules.impl.render.*;
import axelotol.modules.impl.cosmetics.*;
import axelotol.modules.impl.pve.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ModuleRepository {
    static final List<Class<? extends ModuleStructure>> MODULES = List.of(
            Hud.class,
            BetterTab.class,
            kkkkk.class,
            Backtrack.class,
            PvpNotifier.class,
            Criticals.class,
            HitEffect.class,
            KillEffect.class,
            Crosshair.class,
            DamageNumbers.class,
            Esp.class,
            BlockESP.class,
            AutoTool.class,
            FastBreak.class,
            WorldParticles.class,
            ServerVisuals.class,
            TntTimer.class,
            TrajectoryPredictor.class,
            Particles.class,
            AuctionHelper.class,
            DiscordPresence.class,
            AntiAfk.class,
            GlassHands.class,
            MaceTarget.class,
            AutoCrystal.class,
            TriggerBot.class,
            AimBot.class,
            BowSpammer.class,
            Ambience.class,
            Graffiti.class,
            HandSmoke.class,
            AutoTotem.class,
            TapeMouse.class,
            ElytraHelper.class,
            ChinaHat.class,
            Spijner.class,
            FastXP.class,
            AutoPotion.class,
            AutoBrewing.class,
            Jesus.class,
            ClientSounds.class,
            AutoGApple.class,
            ServerHelper.class,
            axelotol.modules.impl.misc.ContainerButtonsModule.class,
            WindHelper.class,
            WindPearl.class,
            SkyTracker.class,
            TargetESP.class,
            Skeleton.class,
            BlockOverlay.class,
            ArmorShader.class,
            HitSound.class,
            ClickPearl.class,
            JumpCircle.class,
            ItemScroller.class,
            TargetStrafe.class,
            AutoLeave.class,
            AntiCheatFilter.class,
            axelotol.modules.impl.player.fakeplayer.FakePlayer.class,
            AntiCrash.class,
            AutoDuel.class,
            NoWeb.class,
            AutoTpAccept.class,
            Spider.class,
            ClickFriend.class,
            FreeLook.class,
            Fly.class,
            NoClip.class,
            AirStuck.class,
            FullBright.class,
            CameraSettings.class,
            Cape.class,
            Accessories.class,
            Pets.class,
            ItemPhysic.class,
            NoDelay.class,
            ServerRPSpoofer.class,
            SeeInvisible.class,
            AutoPilot.class,
            NoFall.class,
            NoRender.class,
            Optimizer.class,
            FrameGen.class,
            HitBox.class,
            WaterSpeed.class,
            NameProtect.class,
            NoFriendDamage.class,
            ProjectileHelper.class,
            GuiMove.class,
            ChestStealer.class,
            NoInteract.class,
            AntiBot.class,
            ViewModel.class,
            ScreenAnimations.class,
            ElytraTarget.class,
            FreeCam.class,
            Speed.class,
            NoEntityTrace.class,
            AutoRespawn.class,
            AutoSwap.class,
            NoPush.class,
            NoSlow.class,
            Velocity.class,
            SwingAnimation.class,
            AutoSprint.class,
            WebAura.class,
            ItemParser.class,
            SelfDestruct.class,
            Selfmedia.class,
            AutoSpam.class,
            AutoEZ.class,
            axelotol.modules.impl.misc.BetterChat.class,
            AutoAuth.class,
            WeaponSwap.class,
            WindJump.class,
            Trails.class,
            Arrows.class,
            Fireflies.class,
            AspectRatio.class,
            AppleFarmer.class,
            ChorusFarmer.class,
            AutoMiner.class,
            AutoFish.class,
            AutoWarden.class,
            WardenESP.class,
            Duplicate.class,
            Macros.class,
            Waypoints.class,
            AutoSell.class,
            MotionBlur.class,
            KnifeSkins.class,
            ChunkAnimator.class,
            BlockBreakFX.class,
            ReplayClip.class
    );

    static final List<Class<? extends ModuleStructure>> HIDDEN_MODULES = List.of(
            Baritone.class
    );

    List<ModuleStructure> moduleStructures = new ArrayList<>();
    List<ModuleStructure> hiddenModules = new ArrayList<>();
    Set<Class<? extends ModuleStructure>> registeredClasses = new HashSet<>();
    Map<String, ModuleStructure> modulesByName = new HashMap<>();
    Map<Integer, ModuleStructure> modulesByHash = new HashMap<>();

    public void setup() {
        if (!registeredClasses.isEmpty()) return;
        MODULES.forEach(module -> registerModule(createModule(module), false));
        HIDDEN_MODULES.forEach(module -> registerModule(createModule(module), true));
        ScriptManager.getInstance().loadScripts(this);
    }

    private ModuleStructure createModule(Class<? extends ModuleStructure> module) {
        if (!module.isAnnotationPresent(FunctionRegister.class)) {
            throw new IllegalStateException("FunctionRegister is missing: " + module.getName());
        }
        try {
            return module.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Module registration failed: " + module.getName(), exception);
        }
    }

    void registerModule(ModuleStructure module, boolean hidden) {
        Class<? extends ModuleStructure> clazz = module.getClass();
        if (clazz != ScriptModule.class) {
            if (registeredClasses.contains(clazz)) {
                throw new DuplicateModuleException(clazz.getSimpleName());
            }
            registeredClasses.add(clazz);
        }
        int hash = module.getNameHash();
        if (hash != 0) {
            if (modulesByHash.putIfAbsent(hash, module) != null) {
                throw new DuplicateModuleException(module.getName());
            }
        } else {
            String nameKey = module.getName().toLowerCase(Locale.ROOT);
            if (modulesByName.putIfAbsent(nameKey, module) != null) {
                throw new DuplicateModuleException(module.getName());
            }
        }
        if (hidden) {
            hiddenModules.add(module);
            module.setState(true);
        } else {
            moduleStructures.add(module);
        }
    }

    public void unregisterModule(ModuleStructure module) {
        moduleStructures.remove(module);
        int hash = module.getNameHash();
        if (hash != 0) modulesByHash.remove(hash);
        else modulesByName.remove(module.getName().toLowerCase(Locale.ROOT));
    }

    public List<ModuleStructure> modules() {
        return moduleStructures;
    }

    public List<ModuleStructure> hiddenModules() {
        return hiddenModules;
    }

    public List<ModuleStructure> allModules() {
        List<ModuleStructure> all = new ArrayList<>(moduleStructures);
        all.addAll(hiddenModules);
        return all;
    }

    public ModuleStructure findByName(String name) {
        if (name == null || name.isBlank()) return null;
        String query = name.trim();
        if (query.equalsIgnoreCase("AutoCrystal") || query.equalsIgnoreCase("AutoAnchor") || query.equalsIgnoreCase("AutoExplosion")) {
            query = "CrystalAura";
        }
        int hash = ModuleStructure.queryHash(query);
        ModuleStructure found = modulesByHash.get(hash);
        if (found != null) return found;
        found = modulesByName.get(query.toLowerCase(Locale.ROOT));
        if (found != null) return found;
        for (ModuleStructure module : moduleStructures) {
            if (module.getName().equalsIgnoreCase(query)) return module;
        }
        return null;
    }
}
