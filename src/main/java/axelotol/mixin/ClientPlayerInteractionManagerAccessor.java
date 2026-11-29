package axelotol.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientPlayerInteractionManager.class)
public interface ClientPlayerInteractionManagerAccessor {

    @Invoker("sendSequencedPacket")
    void axelotol$sendSequencedPacket(ClientWorld world, SequencedPacketCreator packetCreator);

    @Accessor("lastSelectedSlot")
    int axelotol$syncedSlot();

    @Accessor("lastSelectedSlot")
    void axelotol$syncedSlot(int slot);
}
