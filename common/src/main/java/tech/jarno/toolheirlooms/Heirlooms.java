package tech.jarno.toolheirlooms;

import net.minecraft.resources.Identifier;

public final class Heirlooms {

    public static final String MOD_ID = "toolheirlooms";

    private Heirlooms() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
