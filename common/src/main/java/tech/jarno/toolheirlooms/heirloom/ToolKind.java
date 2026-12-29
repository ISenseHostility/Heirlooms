package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.Codec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import tech.jarno.toolheirlooms.compat.Compat;
import tech.jarno.toolheirlooms.compat.ToolClasses;

import java.util.Locale;
import java.util.Optional;

/** The tools that can become heirlooms. They're found by their item tag, so tools from other mods work too. */
public enum ToolKind implements StringRepresentable {
    PICKAXE("minecraft:pickaxes", true),
    AXE("minecraft:axes", true),
    SHOVEL("minecraft:shovels", true),
    HOE("minecraft:hoes", true),
    SWORD("minecraft:swords", false),
    /** Older versions of Minecraft have no spears. Then nothing is in this tag, unless another mod adds them. */
    SPEAR("minecraft:spears", false);

    public static final Codec<ToolKind> CODEC = StringRepresentable.fromEnum(ToolKind::values);

    private final TagKey<Item> tag;
    private final boolean mines;

    ToolKind(String tag, boolean mines) {
        this.tag = Compat.itemTag(tag);
        this.mines = mines;
    }

    public static Optional<ToolKind> of(ItemStack stack) {
        for (ToolKind kind : values()) {
            if (kind.includes(stack)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }

    public boolean includes(ItemStack stack) {
        return stack.is(tag) || ToolClasses.matches(stack.getItem(), this);
    }

    /** Whether it remembers the blocks it breaks. Weapons only remember mobs, even if they cut through some leaves. */
    public boolean mines() {
        return mines;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
