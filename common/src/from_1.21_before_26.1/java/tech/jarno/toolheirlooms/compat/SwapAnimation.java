package tech.jarno.toolheirlooms.compat;

import net.minecraft.core.component.DataComponentType;

final class SwapAnimation {

    private SwapAnimation() {
    }

    /** This version has no setting for it: ItemInHandRendererMixin does the same. */
    static <T> DataComponentType.Builder<T> ignore(DataComponentType.Builder<T> component) {
        return component;
    }
}
