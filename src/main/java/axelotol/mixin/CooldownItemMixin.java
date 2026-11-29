package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.World;
import axelotol.screens.hud.CoolDowns;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemStack.class)
public class CooldownItemMixin {
    @WrapMethod(method = "finishUsing")
    private ItemStack consumed(World world, LivingEntity user, Operation<ItemStack> original) {
        ItemStack stack = (ItemStack) (Object) this;
        boolean track = world.isClient() && user == MinecraftClient.getInstance().player
                && (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE) || stack.isOf(Items.CHORUS_FRUIT));
        ItemStack sample = track ? stack.copyWithCount(1) : ItemStack.EMPTY;
        ItemStack result = original.call(world, user);
        if (track) CoolDowns.consumed(sample);
        return result;
    }
}
