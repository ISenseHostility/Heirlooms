package tech.jarno.toolheirlooms.fabric;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import tech.jarno.toolheirlooms.Heirlooms;
import tech.jarno.toolheirlooms.ModContent;

public class FabricHeirlooms implements ModInitializer {

    @Override
    public void onInitialize() {
        ModContent.registerComponents((name, type) -> Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Heirlooms.id(name), type));
        ModContent.registerItems((name, item) -> Registry.register(BuiltInRegistries.ITEM, Heirlooms.id(name), item));
        ModContent.registerRecipeSerializers((name, serializer) -> Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Heirlooms.id(name), serializer));
    }
}
