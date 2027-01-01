package tech.jarno.toolheirlooms.compat;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import tech.jarno.toolheirlooms.Heirlooms;
import tech.jarno.toolheirlooms.heirloom.Lineage;
import tech.jarno.toolheirlooms.heirloom.ToolKind;
import tech.jarno.toolheirlooms.heirloom.Usage;

import java.util.Optional;

/** What the mod remembers on items. Uses NBT, because this version has no data components yet. */
public final class ItemData {

    /** What a tool has been used on since it was made. */
    private static final String USAGE = Heirlooms.MOD_ID + ":usage";
    /** What the tools before this one were used on. On an heirloom and on a keepsake. */
    private static final String LINEAGE = Heirlooms.MOD_ID + ":lineage";
    /** The kind of tool a keepsake came from, and can be passed on to. */
    private static final String TOOL_KIND = Heirlooms.MOD_ID + ":tool_kind";

    private ItemData() {
    }

    public static Usage usage(ItemStack stack) {
        return get(stack, USAGE, Usage.CODEC, Usage.NONE);
    }

    public static void setUsage(ItemStack stack, Usage usage) {
        set(stack, USAGE, Usage.CODEC, usage);
    }

    public static Lineage lineage(ItemStack stack) {
        return get(stack, LINEAGE, Lineage.CODEC, Lineage.NONE);
    }

    public static void setLineage(ItemStack stack, Lineage lineage) {
        set(stack, LINEAGE, Lineage.CODEC, lineage);
    }

    /** Null on anything but a keepsake. */
    public static ToolKind toolKind(ItemStack stack) {
        return get(stack, TOOL_KIND, ToolKind.CODEC, null);
    }

    public static void setToolKind(ItemStack stack, ToolKind kind) {
        set(stack, TOOL_KIND, ToolKind.CODEC, kind);
    }

    /** The name it got in an anvil. Empty if it's just called what it is. */
    public static Optional<String> customName(ItemStack stack) {
        return stack.hasCustomHoverName() ? Optional.of(stack.getHoverName().getString()).filter(name -> !name.isBlank()) : Optional.empty();
    }

    /** Whether the only difference is what they've been used on. */
    public static boolean sameExceptUsage(ItemStack a, ItemStack b) {
        return a.is(b.getItem()) && ItemStack.matches(withoutUsage(a), withoutUsage(b));
    }

    private static ItemStack withoutUsage(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.removeTagKey(USAGE);
        return copy;
    }

    private static <T> T get(ItemStack stack, String key, Codec<T> codec, T otherwise) {
        CompoundTag tag = stack.getTag();
        Tag value = tag == null ? null : tag.get(key);
        return value == null ? otherwise : codec.parse(NbtOps.INSTANCE, value).result().orElse(otherwise);
    }

    private static <T> void set(ItemStack stack, String key, Codec<T> codec, T value) {
        codec.encodeStart(NbtOps.INSTANCE, value).result().ifPresent(tag -> stack.addTagElement(key, tag));
    }
}
