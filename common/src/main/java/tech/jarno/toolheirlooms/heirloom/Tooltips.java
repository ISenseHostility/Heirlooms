package tech.jarno.toolheirlooms.heirloom;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import tech.jarno.toolheirlooms.compat.ItemData;

import java.util.Locale;
import java.util.function.Consumer;

/** The lines on tools, heirlooms and keepsakes, in the order they're in here. */
public final class Tooltips {

    private Tooltips() {
    }

    /** The generation of an heirloom, and what it or the keepsake remembers. */
    public static void addLineage(ItemStack stack, Consumer<Component> lines) {
        Lineage lineage = ItemData.lineage(stack);
        if (lineage.isEmpty()) {
            return;
        }
        if (ItemData.toolKind(stack) == null) {
            lines.accept(Component.translatable("toolheirlooms.generation." + lineage.generation()).withStyle(ChatFormatting.GOLD));
        }
        for (Memory memory : lineage.memories()) {
            lines.accept(remembers(memory).withStyle(ChatFormatting.GRAY));
            lines.accept(Component.literal(" ").append(bonus(memory)));
        }
    }

    /** What the tool is used on the most, and whether it has done enough to retire. */
    public static void addUsage(ItemStack stack, Consumer<Component> lines) {
        ItemData.usage(stack).favorite().ifPresent(memory -> lines.accept(
                Component.translatable("toolheirlooms.mostly_used", memory.name(), count(memory)).withStyle(ChatFormatting.DARK_GRAY)));
        if (ToolLife.canRetire(stack)) {
            lines.accept(Component.translatable("toolheirlooms.retire").withStyle(ChatFormatting.BLUE));
        }
    }

    public static void addToolKind(ItemStack stack, Consumer<Component> lines) {
        ToolKind kind = ItemData.toolKind(stack);
        if (kind != null) {
            lines.accept(Component.translatable("toolheirlooms.pass_on", Component.translatable("toolheirlooms.tool." + kind.getSerializedName()))
                    .withStyle(ChatFormatting.BLUE));
        }
    }

    /** Such as "Remembers 812 × Deepslate", or "Old Faithful remembers 812 × Deepslate" if that tool had a name. */
    private static MutableComponent remembers(Memory memory) {
        return memory.toolName()
                .map(name -> Component.translatable("toolheirlooms.remembers.named", count(memory), memory.name(), Component.literal(name).withStyle(ChatFormatting.ITALIC)))
                .orElseGet(() -> Component.translatable("toolheirlooms.remembers", count(memory), memory.name()));
    }

    private static String count(Memory memory) {
        return String.format(Locale.ROOT, "%,d", memory.count());
    }

    /** Such as "+5% Mining Speed". */
    private static Component bonus(Memory memory) {
        if (memory.subject() == Memory.Subject.MOB) {
            return Component.translatable("toolheirlooms.bonus.damage", Bonuses.DAMAGE).withStyle(ChatFormatting.DARK_GREEN);
        }
        boolean crop = memory.isCrop();
        return Component.translatable(crop ? "toolheirlooms.bonus.crops" : "toolheirlooms.bonus.speed",
                Math.round(100 * (crop ? Bonuses.CROP_CHANCE : Bonuses.MINING_SPEED))).withStyle(ChatFormatting.DARK_GREEN);
    }
}
