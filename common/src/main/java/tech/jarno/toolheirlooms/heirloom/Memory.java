package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import tech.jarno.toolheirlooms.compat.Compat;

import java.util.Locale;
import java.util.Optional;

/**
 * Something a tool was used on, and how often. Keeps the id instead of the block or mob itself: an unknown one, from a mod
 * that has been removed, would make the game throw away the whole tool.
 *
 * @param toolName what the tool was called, if it got a name in an anvil. Only in a lineage.
 */
public record Memory(Subject subject, String id, int count, Optional<String> toolName) {

    /** As long as a name from an anvil can be. Commands can make longer ones, and every memory goes to the players. */
    private static final int MAX_NAME_LENGTH = 50;

    public static final Codec<Memory> CODEC = RecordCodecBuilder.create(i -> i.group(
            Subject.CODEC.fieldOf("subject").forGetter(Memory::subject),
            Codec.STRING.xmap(Compat::currentId, id -> id).fieldOf("id").forGetter(Memory::id),
            Codec.INT.fieldOf("count").forGetter(Memory::count),
            Codec.STRING.optionalFieldOf("name").forGetter(Memory::toolName)
    ).apply(i, Memory::new));

    public Memory(Subject subject, String id, int count) {
        this(subject, id, count, Optional.empty());
    }

    public static Memory of(Block block) {
        return new Memory(Subject.BLOCK, BuiltInRegistries.BLOCK.getKey(block).toString(), 1);
    }

    public static Memory of(EntityType<?> mob) {
        return new Memory(Subject.MOB, BuiltInRegistries.ENTITY_TYPE.getKey(mob).toString(), 1);
    }

    /** Whether both are about the same block or mob. */
    public boolean isAbout(Memory other) {
        return subject == other.subject && id.equals(other.id);
    }

    public Memory again() {
        return count == Integer.MAX_VALUE ? this : new Memory(subject, id, count + 1, toolName);
    }

    /** The same memory, from a tool with this name. */
    public Memory ofTool(String name) {
        int length = name.codePointCount(0, name.length());
        return new Memory(subject, id, count, Optional.of(length > MAX_NAME_LENGTH ? name.substring(0, name.offsetByCodePoints(0, MAX_NAME_LENGTH)) : name));
    }

    public boolean isCrop() {
        return subject == Subject.BLOCK && Compat.block(id).filter(Bonuses::isCrop).isPresent();
    }

    public Component name() {
        return subject == Subject.BLOCK
                ? Compat.block(id).<Component>map(Block::getName).orElseGet(this::unknownName)
                : Compat.mob(id).map(EntityType::getDescription).orElseGet(this::unknownName);
    }

    private Component unknownName() {
        return Component.literal(id);
    }

    public enum Subject implements StringRepresentable {
        BLOCK, MOB;

        public static final Codec<Subject> CODEC = StringRepresentable.fromEnum(Subject::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
