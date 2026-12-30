package tech.jarno.toolheirlooms.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.heirloom.ClientTest;

/** Starts the test. Only in the copy of the mod that clienttest.py makes. */
@Mixin(Minecraft.class)
abstract class ClientTestMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void toolheirlooms$clientTest(CallbackInfo info) {
        ClientTest.tick((Minecraft) (Object) this);
    }
}
