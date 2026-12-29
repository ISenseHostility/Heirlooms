package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

import java.util.Locale;

/**
 * Something a tool was used on, and how often. Keeps the id instead of the block or mob itself: an unknown one, from a mod
 * that has been removed, would make the game throw away the whole tool.
 */
public record Memory(Subject subject, Identifier id, int count) {

    public static final Codec<Memory> CODEC = RecordCodecBuilder.create(i -> i.group(
            Subject.CODEC.fieldOf("subject").forGetter(Memory::subject),
            Identifier.CODEC.fieldOf("id").forGetter(Memory::id),
            Codec.INT.fieldOf("count").forGetter(Memory::count)
    ).apply(i, Memory::new));

    public static final StreamCodec<ByteBuf, Memory> STREAM_CODEC = StreamCodec.composite(
            Subject.STREAM_CODEC, Memory::subject,
            Identifier.STREAM_CODEC, Memory::id,
            ByteBufCodecs.VAR_INT, Memory::count,
            Memory::new);

    public static Memory of(Block block) {
        return new Memory(Subject.BLOCK, BuiltInRegistries.BLOCK.getKey(block), 1);
    }

    public static Memory of(EntityType<?> mob) {
        return new Memory(Subject.MOB, BuiltInRegistries.ENTITY_TYPE.getKey(mob), 1);
    }

    /** Whether both are about the same block or mob. */
    public boolean isAbout(Memory other) {
        return subject == other.subject && id.equals(other.id);
    }

    public Memory again() {
        return count == Integer.MAX_VALUE ? this : new Memory(subject, id, count + 1);
    }

    public Component name() {
        return switch (subject) {
            case BLOCK -> BuiltInRegistries.BLOCK.getOptional(id).<Component>map(Block::getName).orElseGet(this::unknownName);
            case MOB -> BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(EntityType::getDescription).orElseGet(this::unknownName);
        };
    }

    private Component unknownName() {
        return Component.literal(id.toString());
    }

    public String formattedCount() {
        return String.format(Locale.ROOT, "%,d", count);
    }

    /** Such as "+5% Mining Speed". */
    public Component bonus() {
        if (subject == Subject.MOB) {
            return Component.translatable("toolheirlooms.bonus.damage", Bonuses.DAMAGE).withStyle(ChatFormatting.DARK_GREEN);
        }
        boolean crop = BuiltInRegistries.BLOCK.getOptional(id).filter(Bonuses::isCrop).isPresent();
        return Component.translatable(crop ? "toolheirlooms.bonus.crops" : "toolheirlooms.bonus.speed",
                Math.round(100 * (crop ? Bonuses.CROP_CHANCE : Bonuses.MINING_SPEED))).withStyle(ChatFormatting.DARK_GREEN);
    }

    public enum Subject implements StringRepresentable {
        BLOCK, MOB;

        public static final Codec<Subject> CODEC = StringRepresentable.fromEnum(Subject::values);
        public static final StreamCodec<ByteBuf, Subject> STREAM_CODEC = ByteBufCodecs.idMapper(i -> i == 1 ? MOB : BLOCK, Subject::ordinal);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
