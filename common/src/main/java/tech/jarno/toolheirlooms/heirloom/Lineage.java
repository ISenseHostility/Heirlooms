package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;
import tech.jarno.toolheirlooms.ModContent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** One memory of every tool that came before, oldest first. */
public record Lineage(List<Memory> memories) implements TooltipProvider {

    public static final Lineage NONE = new Lineage(List.of());

    public static final int MAX_GENERATIONS = 5;

    public static final Codec<Lineage> CODEC = Memory.CODEC.listOf().xmap(Lineage::new, Lineage::memories);
    public static final StreamCodec<ByteBuf, Lineage> STREAM_CODEC =
            Memory.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Lineage::new, Lineage::memories);

    /** Forgets the oldest memories when there are too many. */
    public Lineage {
        memories = List.copyOf(memories.subList(Math.max(0, memories.size() - (MAX_GENERATIONS - 1)), memories.size()));
    }

    public Lineage with(Memory memory) {
        List<Memory> result = new ArrayList<>(memories);
        result.add(memory);
        return new Lineage(result);
    }

    public boolean isEmpty() {
        return memories.isEmpty();
    }

    /** 2 for a tool made with the keepsake of a first tool. */
    public int generation() {
        return memories.size() + 1;
    }

    /** How many of the earlier tools were mostly used on this. Each one adds its bonus. */
    public int count(Memory subject) {
        int count = 0;
        for (Memory memory : memories) {
            if (memory.isAbout(subject)) {
                count++;
            }
        }
        return count;
    }

    @Override
    public void addToTooltip(Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag, DataComponentGetter components) {
        if (isEmpty()) {
            return;
        }
        if (components.get(ModContent.TOOL_KIND) == null) {
            consumer.accept(Component.translatable("toolheirlooms.generation." + generation()).withStyle(ChatFormatting.GOLD));
        }
        for (Memory memory : memories) {
            consumer.accept(Component.translatable("toolheirlooms.remembers", memory.formattedCount(), memory.name()).withStyle(ChatFormatting.GRAY));
            consumer.accept(CommonComponents.space().append(memory.bonus()));
        }
    }
}
