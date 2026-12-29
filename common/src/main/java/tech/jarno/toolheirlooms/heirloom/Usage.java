package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.Codec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Counts what a tool is used on, until it breaks. */
public record Usage(List<Memory> memories) {

    public static final Usage NONE = new Usage(List.of());

    /** Every use sends the whole list to the player, so it has to stay short. */
    private static final int MAX_MEMORIES = 16;

    public static final Codec<Usage> CODEC = Memory.CODEC.listOf().xmap(Usage::new, Usage::memories);

    public Usage {
        memories = List.copyOf(memories);
    }

    /** Counts one more use. When the list is full, the thing the tool was used on the least makes room. */
    public Usage with(Memory use) {
        List<Memory> result = new ArrayList<>(memories);
        for (int i = 0; i < result.size(); i++) {
            if (result.get(i).isAbout(use)) {
                result.set(i, result.get(i).again());
                return new Usage(result);
            }
        }
        if (result.size() >= MAX_MEMORIES) {
            result.remove(result.stream().min(Comparator.comparingInt(Memory::count)).orElseThrow());
        }
        result.add(use);
        return new Usage(result);
    }

    /** What the tool was used on the most. */
    public Optional<Memory> favorite() {
        return memories.stream().max(Comparator.comparingInt(Memory::count));
    }
}
