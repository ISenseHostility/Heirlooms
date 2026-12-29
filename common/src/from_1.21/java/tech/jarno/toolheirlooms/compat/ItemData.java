package tech.jarno.toolheirlooms.compat;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.item.ItemStack;
import tech.jarno.toolheirlooms.heirloom.Lineage;
import tech.jarno.toolheirlooms.heirloom.Memory;
import tech.jarno.toolheirlooms.heirloom.ToolKind;
import tech.jarno.toolheirlooms.heirloom.Usage;

import java.util.function.BiConsumer;

/** What the mod remembers on items. Uses data components, which exist since Minecraft 1.20.5. */
public final class ItemData {

    private static final StreamCodec<ByteBuf, Memory> MEMORY_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> i == 1 ? Memory.Subject.MOB : Memory.Subject.BLOCK, Memory.Subject::ordinal), Memory::subject,
            ByteBufCodecs.STRING_UTF8, Memory::id,
            ByteBufCodecs.VAR_INT, Memory::count,
            Memory::new);

    /** What a tool has been used on since it was made. */
    public static final DataComponentType<Usage> USAGE = SwapAnimation.ignore(DataComponentType.<Usage>builder()
            .persistent(Usage.CODEC)
            .networkSynchronized(MEMORY_STREAM_CODEC.apply(ByteBufCodecs.list()).map(Usage::new, Usage::memories))).build();

    /** What the tools before this one were used on. On an heirloom and on a keepsake. */
    public static final DataComponentType<Lineage> LINEAGE = DataComponentType.<Lineage>builder()
            .persistent(Lineage.CODEC)
            .networkSynchronized(MEMORY_STREAM_CODEC.apply(ByteBufCodecs.list()).map(Lineage::new, Lineage::memories))
            .cacheEncoding().build();

    /** The kind of tool a keepsake came from, and can be passed on to. */
    public static final DataComponentType<ToolKind> TOOL_KIND = DataComponentType.<ToolKind>builder()
            .persistent(ToolKind.CODEC)
            .networkSynchronized(ByteBufCodecs.idMapper(ByIdMap.continuous(ToolKind::ordinal, ToolKind.values(), ByIdMap.OutOfBoundsStrategy.ZERO), ToolKind::ordinal))
            .build();

    private ItemData() {
    }

    public static void register(BiConsumer<String, DataComponentType<?>> registry) {
        registry.accept("usage", USAGE);
        registry.accept("lineage", LINEAGE);
        registry.accept("tool_kind", TOOL_KIND);
    }

    public static Usage usage(ItemStack stack) {
        return stack.getOrDefault(USAGE, Usage.NONE);
    }

    public static void setUsage(ItemStack stack, Usage usage) {
        stack.set(USAGE, usage);
    }

    public static Lineage lineage(ItemStack stack) {
        return stack.getOrDefault(LINEAGE, Lineage.NONE);
    }

    public static void setLineage(ItemStack stack, Lineage lineage) {
        stack.set(LINEAGE, lineage);
    }

    /** Null on anything but a keepsake. */
    public static ToolKind toolKind(ItemStack stack) {
        return stack.get(TOOL_KIND);
    }

    public static void setToolKind(ItemStack stack, ToolKind kind) {
        stack.set(TOOL_KIND, kind);
    }

    /** Whether the only difference is what they've been used on. */
    public static boolean sameExceptUsage(ItemStack a, ItemStack b) {
        return a.is(b.getItem()) && ItemStack.matches(withoutUsage(a), withoutUsage(b));
    }

    private static ItemStack withoutUsage(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.remove(USAGE);
        return copy;
    }
}
