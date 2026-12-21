package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    /** Blocks a Robot Core assembles a companion on. */
    public static final TagKey<Block> ROBOT_CHASSIS =
            TagKey.create(Registries.BLOCK, RoboBuddy.id("robot_chassis"));

    /** Ingots that repair a Damaged Robot Core, in the crafting grid and on an anvil. */
    public static final TagKey<Item> ROBOT_REPAIR_MATERIALS =
            TagKey.create(Registries.ITEM, RoboBuddy.id("robot_repair_materials"));

    /** Damage a Damaged Robot Core item survives, so a destroyed companion is never lost to it. */
    public static final TagKey<DamageType> DAMAGED_CORE_RESISTANT =
            TagKey.create(Registries.DAMAGE_TYPE, RoboBuddy.id("damaged_core_resistant"));

    private ModTags() {}
}
