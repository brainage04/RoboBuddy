package io.github.brainage04.robobuddy.item;

import io.github.brainage04.robobuddy.registry.ModTags;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.item.component.DamageResistant;

/** Builds the damage resistance of a Damaged Robot Core from the tags a connection supplies. */
public final class DamagedCoreResistance {
    private DamagedCoreResistance() {}

    /**
     * Resists the {@link ModTags#DAMAGED_CORE_RESISTANT} damage types. A client joining a server
     * without RoboBuddy's datapack receives no such tag and the item cannot exist there, so the
     * resistance is empty instead of failing the join with a missing-tag error.
     */
    public static DamageResistant of(final HolderGetter.Provider context) {
        return new DamageResistant(context.getOrThrow(ModTags.DAMAGED_CORE_RESISTANT));
    }
}
