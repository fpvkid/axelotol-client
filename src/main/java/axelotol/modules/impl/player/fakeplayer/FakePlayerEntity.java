package axelotol.modules.impl.player.fakeplayer;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import axelotol.util.IMinecraft;

import java.util.UUID;

public class FakePlayerEntity extends OtherClientPlayerEntity implements IMinecraft {
    private final FakePlayer module;
    private int wanderTimer;
    private float wanderYaw;

    public FakePlayerEntity(ClientWorld world, GameProfile profile, FakePlayer module) {
        super(world, profile);
        this.module = module;
    }

    @Override
    public SkinTextures getSkin() {
        if ("Свой".equals(module.skin.getSelected()) && mc.player != null) {
            return mc.player.getSkin();
        }
        if ("Алекс".equals(module.skin.getSelected())) {
            return DefaultSkinHelper.getSkinTextures(UUID.fromString("c06f8906-4c8a-4911-9c29-ea1dbd1aab82"));
        }
        return DefaultSkinHelper.getSteve();
    }

    @Override
    public Text getDisplayName() {
        String name = module.nameSetting.getText();
        return Text.literal(name != null && !name.isBlank() ? name : "FakePlayer");
    }

    @Override
    public Text getName() {
        return getDisplayName();
    }

    @Override
    public boolean handleAttack(Entity attacker) {
        onAttacked(attacker);
        return false;
    }

    @Override
    public boolean clientDamage(DamageSource source) {
        onAttacked(source.getAttacker());
        return true;
    }

    public void onAttacked(Entity attacker) {
        float dmg = 4.0f;
        setHealth(Math.max(0, getHealth() - dmg));
        animateDamage(getYaw());
        if (mc.world != null) {
            mc.world.playSoundClient(getX(), getY(), getZ(), SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1.0f, (random.nextFloat() - random.nextFloat()) * 0.2f + 1.0f, false);
            mc.particleManager.addParticle(ParticleTypes.DAMAGE_INDICATOR, getX(), getY() + 1.0, getZ(), 0, 0.1, 0);
        }
        if (getHealth() <= 0) {
            handleDeathOrTotem();
        }
    }

    private void handleDeathOrTotem() {
        boolean offTotem = getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        boolean mainTotem = getMainHandStack().isOf(Items.TOTEM_OF_UNDYING);
        if (offTotem || mainTotem) {
            if (mc.world != null) {
                mc.world.playSoundClient(getX(), getY(), getZ(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
            }
            if (mc.particleManager != null) {
                mc.particleManager.addEmitter(this, ParticleTypes.TOTEM_OF_UNDYING, 30);
            }
            setHealth(module.health.getValue());
            if (offTotem) equipStack(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            else equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        } else {
            if (mc.world != null) {
                mc.world.playSoundClient(getX(), getY(), getZ(), SoundEvents.ENTITY_PLAYER_DEATH, SoundCategory.PLAYERS, 1.0f, 1.0f, false);
            }
            setHealth(module.health.getValue());
        }
    }

    public void syncEquipment() {
        switch (module.armor.getSelected()) {
            case "Алмазная" -> {
                equipStack(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                equipStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                equipStack(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                equipStack(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            }
            case "Незеритовая" -> {
                equipStack(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
                equipStack(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                equipStack(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                equipStack(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            }
            case "Железная" -> {
                equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                equipStack(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                equipStack(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            }
            default -> {
                equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
                equipStack(EquipmentSlot.CHEST, ItemStack.EMPTY);
                equipStack(EquipmentSlot.LEGS, ItemStack.EMPTY);
                equipStack(EquipmentSlot.FEET, ItemStack.EMPTY);
            }
        }
        switch (module.mainHand.getSelected()) {
            case "Меч" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            case "Кристалл" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.END_CRYSTAL));
            case "Тотем" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            case "Булава" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));
            case "Лук" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            default -> equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        switch (module.offHand.getSelected()) {
            case "Тотем" -> equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            case "Щит" -> equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            case "Золотое яблоко" -> equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
            default -> equipStack(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
    }

    private void lookAtPlayer() {
        if (mc.player == null) return;
        double dx = mc.player.getX() - getX();
        double dy = (mc.player.getEyeY()) - getEyeY();
        double dz = mc.player.getZ() - getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, dist)));
        setYaw(yaw);
        setHeadYaw(yaw);
        setBodyYaw(yaw);
        setPitch(pitch);
    }

    @Override
    public void tick() {
        syncEquipment();
        setSneaking(module.sneak.isValue());
        String mode = module.mode.getSelected();
        double targetVx = 0;
        double targetVz = 0;
        boolean wantJump = module.jump.isValue();

        if ("Стоять".equals(mode)) {
            if (module.lookAtMe.isValue()) lookAtPlayer();
            if (module.swingHand.isValue() && age % 20 == 0) swingHand(Hand.MAIN_HAND);
        } else if ("Следовать".equals(mode) && mc.player != null) {
            lookAtPlayer();
            double dist = distanceTo(mc.player);
            if (dist > module.distance.getValue()) {
                double dx = mc.player.getX() - getX();
                double dz = mc.player.getZ() - getZ();
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len > 0.01) {
                    float spd = module.speed.getValue() * 0.7f;
                    targetVx = (dx / len) * spd;
                    targetVz = (dz / len) * spd;
                    if (horizontalCollision && isOnGround()) wantJump = true;
                }
            }
        } else if ("Атаковать".equals(mode) && mc.player != null) {
            lookAtPlayer();
            setSprinting(true);
            double dist = distanceTo(mc.player);
            double dx = mc.player.getX() - getX();
            double dz = mc.player.getZ() - getZ();
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 0.01) {
                float spd = module.speed.getValue() * 0.85f;
                targetVx = (dx / len) * spd;
                targetVz = (dz / len) * spd;
                if ((horizontalCollision || dist < 2.5) && isOnGround()) wantJump = true;
            }
            if (dist <= 3.2 && age % 12 == 0) {
                swingHand(Hand.MAIN_HAND);
                if (mc.world != null) {
                    mc.world.playSoundClient(getX(), getY(), getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.8f, 1.0f, false);
                }
            }
        } else if ("Бродить".equals(mode)) {
            if (--wanderTimer <= 0) {
                wanderTimer = 40 + random.nextInt(40);
                wanderYaw = random.nextFloat() * 360f;
            }
            setYaw(wanderYaw);
            setHeadYaw(wanderYaw);
            setBodyYaw(wanderYaw);
            double rad = Math.toRadians(wanderYaw);
            float spd = module.speed.getValue() * 0.4f;
            targetVx = -Math.sin(rad) * spd;
            targetVz = Math.cos(rad) * spd;
            if (horizontalCollision && isOnGround()) wantJump = true;
        } else if ("Зеркало".equals(mode) && mc.player != null) {
            setYaw(mc.player.getYaw());
            setHeadYaw(mc.player.getHeadYaw());
            setBodyYaw(mc.player.bodyYaw);
            setPitch(mc.player.getPitch());
            setSneaking(mc.player.isSneaking());
            setSprinting(mc.player.isSprinting());
            if (mc.player.handSwinging && !handSwinging) swingHand(mc.player.preferredHand);
            if (mc.player.isOnGround() && mc.player.getVelocity().y > 0.25 && isOnGround()) wantJump = true;
        }

        Vec3d v = getVelocity();
        double vy = v.y;
        if (!isOnGround()) vy -= 0.08;
        else if (wantJump) vy = 0.42;
        setVelocity(targetVx, vy, targetVz);
        move(MovementType.SELF, getVelocity());
        setVelocity(getVelocity().multiply(0.85, 0.98, 0.85));
        super.tick();
    }
}
