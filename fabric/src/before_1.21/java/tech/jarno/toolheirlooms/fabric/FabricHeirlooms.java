package tech.jarno.toolheirlooms.fabric;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import tech.jarno.toolheirlooms.ModContent;
import tech.jarno.toolheirlooms.compat.Compat;

public class FabricHeirlooms implements ModInitializer {

    @Override
    public void onInitialize() {
        ModContent.registerItems((name, item) -> Registry.register(BuiltInRegistries.ITEM, Compat.id(name), item));
        ModContent.registerRecipeSerializers((name, serializer) -> Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Compat.id(name), serializer));
    }
}
