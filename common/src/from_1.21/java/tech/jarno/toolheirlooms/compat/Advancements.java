package tech.jarno.toolheirlooms.compat;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;

public final class Advancements {

    private Advancements() {
    }

    /** For the ones that the game can't check by itself. Does nothing if a data pack took it away, or if the player already has it. */
    public static void award(ServerPlayer player, String name) {
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(Compat.id(name));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "crafted");
        }
    }
}
