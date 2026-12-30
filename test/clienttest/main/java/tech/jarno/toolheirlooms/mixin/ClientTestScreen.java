package tech.jarno.toolheirlooms.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ClientTestScreen {

    @Accessor("leftPos")
    int toolheirlooms$left();

    @Accessor("topPos")
    int toolheirlooms$top();
}
