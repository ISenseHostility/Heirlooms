package tech.jarno.toolheirlooms.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** The screen moved to another class in Minecraft 26.2. */
public final class ClientTestGui {

    private ClientTestGui() {
    }

    /** Null while playing. */
    public static Screen screen(Minecraft game) {
        return game.gui.screen();
    }

    public static void open(Minecraft game, Screen screen) {
        game.gui.setScreen(screen);
    }

    public static RenderTarget picture(Minecraft game) {
        return game.gameRenderer.mainRenderTarget();
    }
}
