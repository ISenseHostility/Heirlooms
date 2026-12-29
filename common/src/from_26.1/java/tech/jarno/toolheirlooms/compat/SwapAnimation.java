package tech.jarno.toolheirlooms.compat;

import net.minecraft.core.component.DataComponentType;

final class SwapAnimation {

    private SwapAnimation() {
    }

    /** Without this, the tool would bob down and up in the player's hand every time the component changes. */
    static <T> DataComponentType.Builder<T> ignore(DataComponentType.Builder<T> component) {
        return component.ignoreSwapAnimation();
    }
}
