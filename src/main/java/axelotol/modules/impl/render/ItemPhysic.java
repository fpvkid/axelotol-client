package axelotol.modules.impl.render;

import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.util.Instance;

import java.util.WeakHashMap;

@FunctionRegister(name = "ItemPhysic", category = ModuleCategory.RENDER, description = "Физика падения и лежания предметов")
public class ItemPhysic extends ModuleStructure {
    private static final WeakHashMap<ItemEntity, Sim> SIMS = new WeakHashMap<>();

    public static ItemPhysic getInstance() {
        return Instance.get(ItemPhysic.class);
    }

    public static void update(ItemEntity entity, ItemEntityRenderState renderState, float tickDelta) {
        if (!(renderState instanceof State s)) return;
        Sim sim = SIMS.get(entity);
        if (sim == null) {
            sim = new Sim(entity);
            SIMS.put(entity, sim);
        }
        sim.step(entity, tickDelta);
        s.yaw = sim.yaw;
        s.pitch = sim.pitch;
        s.roll = sim.roll;
        s.settle = sim.settle;
        s.bounce = sim.bounce;
    }

    private static float hash(float seed) {
        float value = MathHelper.sin(seed * 91.37F) * 43758.547F;
        return value - MathHelper.floor(value);
    }

    public static class State extends ItemEntityRenderState {
        public float yaw;
        public float pitch;
        public float roll;
        public float settle;
        public float bounce;
    }

    private static final class Sim {
        float yaw;
        float pitch;
        float roll;
        float settle;
        float bounce;
        float bounceVel;
        boolean wasGround;
        boolean ready;
        long lastNano;

        Sim(ItemEntity entity) {
            float seed = entity.uniqueOffset;
            yaw = MathHelper.wrapDegrees(seed * 360F);
            roll = (hash(seed * 1.7F) - 0.5F) * 7F;
            if (entity.isOnGround()) {
                pitch = 90F;
                settle = 1F;
                wasGround = true;
            } else {
                pitch = MathHelper.wrapDegrees(seed * 180F);
                settle = 0F;
                wasGround = false;
            }
        }

        void step(ItemEntity entity, float tickDelta) {
            long now = Util.getMeasuringTimeNano();
            if (!ready) {
                ready = true;
                lastNano = now;
                return;
            }
            float dt = (now - lastNano) * 1e-9F;
            if (dt >= 0F && dt < 0.0003F) return;
            lastNano = now;
            dt = MathHelper.clamp(dt, 0.001F, 0.08F);

            boolean ground = entity.isOnGround();
            boolean fluid = entity.isTouchingWater() || entity.isInLava();
            Vec3d vel = entity.getVelocity();
            float hSpeed = (float) Math.hypot(vel.x, vel.z);
            float speed = (float) vel.length();
            float dir = hash(entity.uniqueOffset) >= 0.5F ? 1F : -1F;

            if (ground) {
                if (!wasGround) {
                    float impact = MathHelper.clamp((float) -vel.y, 0.06F, 0.65F);
                    bounceVel = impact * 0.42F;
                    wasGround = true;
                }
                settle = MathHelper.clamp(settle + dt * 6.5F, 0F, 1F);
                bounceVel -= bounce * 115F * dt;
                bounceVel *= (float) Math.exp(-14F * dt);
                bounce += bounceVel * dt;
                if (bounce < 0F) {
                    bounce = 0F;
                    bounceVel = -bounceVel * 0.35F;
                }
                float targetPitch = Math.abs(MathHelper.wrapDegrees(pitch - 90F)) <= 90F ? 90F : -90F;
                float wobble = bounce * 180F * dir;
                pitch = MathHelper.wrapDegrees(pitch + MathHelper.wrapDegrees(targetPitch + wobble - pitch) * Math.min(1F, dt * 14F));
                float targetRoll = (hash(entity.uniqueOffset * 1.7F) - 0.5F) * 7F;
                roll = MathHelper.wrapDegrees(roll + MathHelper.wrapDegrees(targetRoll - roll) * Math.min(1F, dt * 12F));
                yaw = MathHelper.wrapDegrees(yaw + hSpeed * 140F * dir * dt);
            } else if (fluid) {
                wasGround = false;
                settle = MathHelper.clamp(settle - dt * 3.5F, 0F, 1F);
                bounce = MathHelper.lerp(Math.min(1F, dt * 8F), bounce, 0F);
                bounceVel = 0F;
                float wave = (entity.age + tickDelta) * 0.12F + entity.uniqueOffset * 6.2831855F;
                float targetPitch = 90F + MathHelper.sin(wave) * 18F;
                float targetRoll = MathHelper.cos(wave * 0.85F) * 14F;
                pitch = MathHelper.wrapDegrees(pitch + MathHelper.wrapDegrees(targetPitch - pitch) * Math.min(1F, dt * 5F));
                roll = MathHelper.wrapDegrees(roll + MathHelper.wrapDegrees(targetRoll - roll) * Math.min(1F, dt * 5F));
                yaw = MathHelper.wrapDegrees(yaw + (22F + hSpeed * 90F) * dir * dt);
            } else {
                wasGround = false;
                settle = MathHelper.clamp(settle - dt * 5.0F, 0F, 1F);
                bounce = MathHelper.lerp(Math.min(1F, dt * 10F), bounce, 0F);
                bounceVel = 0F;
                float spin = 1F + Math.min(speed * 3.2F, 4.5F);
                pitch = MathHelper.wrapDegrees(pitch + 140F * spin * dir * dt);
                yaw = MathHelper.wrapDegrees(yaw + 85F * spin * dir * dt);
                roll = MathHelper.wrapDegrees(roll - 60F * spin * dir * dt);
            }
        }
    }
}