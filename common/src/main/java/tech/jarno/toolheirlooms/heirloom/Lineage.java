package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.Codec;

import java.util.ArrayList;
import java.util.List;

/** One memory of every tool that came before, oldest first. */
public record Lineage(List<Memory> memories) {

    public static final Lineage NONE = new Lineage(List.of());

    public static final int MAX_GENERATIONS = 5;

    public static final Codec<Lineage> CODEC = Memory.CODEC.listOf().xmap(Lineage::new, Lineage::memories);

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
}
