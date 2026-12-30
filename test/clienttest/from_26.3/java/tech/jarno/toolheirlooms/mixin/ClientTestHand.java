package tech.jarno.toolheirlooms.mixin;

import net.minecraft.client.player.FirstPersonHandsAndItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FirstPersonHandsAndItems.class)
public interface ClientTestHand {

    @Accessor("mainHandHeight")
    float toolheirlooms$height();
}
