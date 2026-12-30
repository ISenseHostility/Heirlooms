package tech.jarno.toolheirlooms.mixin;

import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemInHandRenderer.class)
public interface ClientTestHand {

    @Accessor("mainHandHeight")
    float toolheirlooms$height();
}
