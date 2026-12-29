package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/** The tools that can become heirlooms. They're found by their item tag, so tools from other mods work too. */
public enum ToolKind implements StringRepresentable, TooltipProvider {
    PICKAXE(ItemTags.PICKAXES, true),
    AXE(ItemTags.AXES, true),
    SHOVEL(ItemTags.SHOVELS, true),
    HOE(ItemTags.HOES, true),
    SWORD(ItemTags.SWORDS, false),
    SPEAR(ItemTags.SPEARS, false);

    public static final Codec<ToolKind> CODEC = StringRepresentable.fromEnum(ToolKind::values);
    public static final StreamCodec<ByteBuf, ToolKind> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(ToolKind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), ToolKind::ordinal);

    private final TagKey<Item> tag;
    private final boolean mines;

    ToolKind(TagKey<Item> tag, boolean mines) {
        this.tag = tag;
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
        return stack.is(tag);
    }

    /** Whether it remembers the blocks it breaks. Weapons only remember mobs, even if they cut through some leaves. */
    public boolean mines() {
        return mines;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public void addToTooltip(Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag, DataComponentGetter components) {
        consumer.accept(Component.translatable("toolheirlooms.pass_on", Component.translatable("toolheirlooms.tool." + getSerializedName()))
                .withStyle(ChatFormatting.BLUE));
    }
}
