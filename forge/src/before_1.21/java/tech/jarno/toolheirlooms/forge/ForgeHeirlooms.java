package tech.jarno.toolheirlooms.forge;

import net.minecraft.core.registries.Registries;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.toolheirlooms.Heirlooms;
import tech.jarno.toolheirlooms.ModContent;
import tech.jarno.toolheirlooms.compat.Compat;

@Mod(Heirlooms.MOD_ID)
public class ForgeHeirlooms {

    // No parameter on purpose: Forge only learned to pass the context to the constructor in 47.4, and NeoForge for 1.20.1
    // (47.1) never did
    @SuppressWarnings("removal")
    public ForgeHeirlooms() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(ForgeHeirlooms::register);
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.ITEM, helper -> ModContent.registerItems((name, item) -> helper.register(Compat.id(name), item)));
        event.register(Registries.RECIPE_SERIALIZER, helper -> ModContent.registerRecipeSerializers((name, serializer) -> helper.register(Compat.id(name), serializer)));
    }
}
