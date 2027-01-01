package tech.jarno.toolheirlooms.compat;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import tech.jarno.toolheirlooms.Heirlooms;
import tech.jarno.toolheirlooms.heirloom.Lineage;
import tech.jarno.toolheirlooms.heirloom.Memory;
import tech.jarno.toolheirlooms.heirloom.ToolKind;
import tech.jarno.toolheirlooms.heirloom.Usage;

import java.util.Optional;
import java.util.function.BiConsumer;

/** What the mod remembers on items. Uses data components, which exist since Minecraft 1.20.5. */
public final class ItemData {

    private static final StreamCodec<ByteBuf, Memory> MEMORY_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> i == 1 ? Memory.Subject.MOB : Memory.Subject.BLOCK, Memory.Subject::ordinal), Memory::subject,
            ByteBufCodecs.STRING_UTF8, Memory::id,
            ByteBufCodecs.VAR_INT, Memory::count,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Memory::toolName,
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

    /** The name it got in an anvil. Empty if it's just called what it is. */
    public static Optional<String> customName(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponents.CUSTOM_NAME)).map(Component::getString).filter(name -> !name.isBlank());
    }

    /**
     * When a world from Minecraft 1.20.1 is updated, the game moves everything it doesn't know to the custom data of the item.
     * This moves it on to where the mod looks.
     */
    public static void findOldMemories(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return;
        }
        CompoundTag tag = data.copyTag();
        int size = tag.size();
        // Release 1 didn't look here, so the tool may have been used since
        take(tag, "usage", Usage.CODEC).ifPresent(old -> setUsage(stack, old.plus(usage(stack))));
        // And it may be an heirloom of another tool by now. A tool only inherits once, so the old memories stay where they are.
        if (lineage(stack).isEmpty()) {
            take(tag, "lineage", Lineage.CODEC).ifPresent(old -> setLineage(stack, old));
        }
        if (toolKind(stack) == null) {
            take(tag, "tool_kind", ToolKind.CODEC).ifPresent(old -> setToolKind(stack, old));
        }
        if (tag.size() != size) {
            CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        }
    }

    /** Leaves it in the tag if it can't be read. */
    private static <T> Optional<T> take(CompoundTag tag, String name, Codec<T> codec) {
        String key = Heirlooms.MOD_ID + ":" + name;
        Tag value = tag.get(key);
        Optional<T> result = value == null ? Optional.empty() : codec.parse(NbtOps.INSTANCE, value).result();
        result.ifPresent(found -> tag.remove(key));
        return result;
    }

    /** Whether the only difference is what they've been used on. */
    public static boolean sameExceptUsage(ItemStack a, ItemStack b) {
        return a.is(b.getItem()) && ItemStack.matches(withoutUsage(a), withoutUsage(b));
    }

    public static ItemStack withoutUsage(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.remove(USAGE);
        return copy;
    }
}
