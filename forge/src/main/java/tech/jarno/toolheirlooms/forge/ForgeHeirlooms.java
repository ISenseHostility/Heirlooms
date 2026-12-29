package tech.jarno.toolheirlooms.forge;

import net.minecraft.core.registries.Registries;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.toolheirlooms.Heirlooms;
import tech.jarno.toolheirlooms.ModContent;

@Mod(Heirlooms.MOD_ID)
public class ForgeHeirlooms {

    public ForgeHeirlooms(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(ForgeHeirlooms::register);
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.DATA_COMPONENT_TYPE, helper -> ModContent.registerComponents((name, type) -> helper.register(Heirlooms.id(name), type)));
        event.register(Registries.ITEM, helper -> ModContent.registerItems((name, item) -> helper.register(Heirlooms.id(name), item)));
        event.register(Registries.RECIPE_SERIALIZER, helper -> ModContent.registerRecipeSerializers((name, serializer) -> helper.register(Heirlooms.id(name), serializer)));
    }
}
