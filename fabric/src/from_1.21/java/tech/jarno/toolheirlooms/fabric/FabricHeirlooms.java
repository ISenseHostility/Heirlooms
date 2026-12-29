package tech.jarno.toolheirlooms.fabric;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import tech.jarno.toolheirlooms.ModContent;
import tech.jarno.toolheirlooms.compat.Compat;
import tech.jarno.toolheirlooms.compat.ItemData;

public class FabricHeirlooms implements ModInitializer {

    @Override
    public void onInitialize() {
        ItemData.register((name, type) -> Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Compat.id(name), type));
        ModContent.registerItems((name, item) -> Registry.register(BuiltInRegistries.ITEM, Compat.id(name), item));
        ModContent.registerRecipeSerializers((name, serializer) -> Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Compat.id(name), serializer));
    }
}
