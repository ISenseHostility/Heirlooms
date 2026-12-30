package tech.jarno.toolheirlooms.compat;

import net.minecraft.client.Minecraft;
import tech.jarno.toolheirlooms.mixin.ClientTestHand;

/** What the player sees in their own hand moved to another class in Minecraft 26.3. */
public final class ClientTestHands {

    private ClientTestHands() {
    }

    /** 1 when the tool is still, less while it bobs down and up. */
    public static float height(Minecraft game) {
        return ((ClientTestHand) game.player.firstPersonHandsAndItems()).toolheirlooms$height();
    }
}
