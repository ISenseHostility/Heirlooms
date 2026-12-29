package tech.jarno.toolheirlooms.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.heirloom.SelfTest;

/** Starts the self-test. Only in the copy of the mod that servertest.py makes. */
@Mixin(MinecraftServer.class)
abstract class SelfTestMixin {

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void toolheirlooms$selfTest(CallbackInfo info) {
        SelfTest.tick((MinecraftServer) (Object) this);
    }
}
