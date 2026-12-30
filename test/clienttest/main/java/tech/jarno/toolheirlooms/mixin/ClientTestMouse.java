package tech.jarno.toolheirlooms.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The game only lets a player play with a mouse in its window, and the test has none. */
@Mixin(MouseHandler.class)
public interface ClientTestMouse {

    @Accessor("mouseGrabbed")
    void toolheirlooms$setGrabbed(boolean grabbed);

    @Accessor("xpos")
    void toolheirlooms$setX(double x);

    @Accessor("ypos")
    void toolheirlooms$setY(double y);
}
