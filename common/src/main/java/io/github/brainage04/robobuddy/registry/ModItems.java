package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.item.RobotCoreItem;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.DamageResistant;

public final class ModItems {
    public static final Item ROBOT_CORE =
            Registry.register(
                    BuiltInRegistries.ITEM,
                    RoboBuddy.id("robot_core"),
                    new RobotCoreItem(
                            ModBlocks.ROBOT_CORE,
                            properties("robot_core").useBlockDescriptionPrefix()));

    public static final Item DAMAGED_ROBOT_CORE =
            Registry.register(
                    BuiltInRegistries.ITEM,
                    RoboBuddy.id("damaged_robot_core"),
                    new Item(
                            properties("damaged_robot_core")
                                    .stacksTo(1)
                                    .delayedComponent(
                                            DataComponents.DAMAGE_RESISTANT,
                                            context ->
                                                    new DamageResistant(
                                                            context.getOrThrow(
                                                                    ModTags
                                                                            .DAMAGED_CORE_RESISTANT)))));

    private ModItems() {}

    private static Item.Properties properties(final String path) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, RoboBuddy.id(path)));
    }

    public static void initialize() {}
}
