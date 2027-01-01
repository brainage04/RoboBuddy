package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;
import org.jetbrains.annotations.NotNull;

/** Custom statistics shown in the Statistics screen under General. */
public final class ModStats {
    public static final Identifier ROBOTS_ASSEMBLED = register("robots_assembled");
    public static final Identifier ORES_FED = register("ores_fed");
    public static final Identifier ITEMS_FETCHED = register("items_fetched");
    public static final Identifier ITEMS_DELIVERED = register("items_delivered");
    public static final Identifier ITEMS_COLLECTED = register("items_collected");
    public static final Identifier CROPS_HARVESTED = register("crops_harvested");
    public static final Identifier MOBS_DEFEATED = register("mobs_defeated");
    public static final Identifier ROBOTS_DYED = register("robots_dyed");

    private ModStats() {}

    private static @NotNull Identifier register(final @NotNull String path) {
        final Identifier id = RoboBuddy.id(path);
        Registry.register(BuiltInRegistries.CUSTOM_STAT, id, id);
        Stats.CUSTOM.get(id, StatFormatter.DEFAULT);
        return id;
    }

    public static void initialize() {}
}
