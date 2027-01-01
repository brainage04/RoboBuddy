package io.github.brainage04.robobuddy.client;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.registry.ModTags;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ContainerComponent;
import net.minecraft.world.level.ItemLike;

/**
 * Whether the server the client is connected to has RoboBuddy.
 *
 * <p>Fabric's registry sync does nothing against a vanilla server, so a client with RoboBuddy joins
 * one and keeps its own item ids. A creative-mode packet that carries a RoboBuddy item then has an
 * id the server does not know, which fails to decode and drops the connection.
 *
 * <p>The signal is the server's item tags: every server sends all its item tags to the client while
 * it joins, before the player can open an inventory, and a server with RoboBuddy always has the
 * mod's own {@code robobuddy:robot_repair_materials} tag from the mod's data. In singleplayer the
 * client shares the integrated server's registries, tags included.
 */
public final class ServerSupport {
    private ServerSupport() {}

    public static boolean serverHasRoboBuddy() {
        // Without a connection there is no server to send an item to.
        if (Minecraft.getInstance().getConnection() == null) {
            return true;
        }
        return BuiltInRegistries.ITEM.get(ModTags.ROBOT_REPAIR_MATERIALS).isPresent();
    }

    /**
     * Passes the mod's creative tab items to {@code output}. The tabs are rebuilt for every
     * connection, so on a server without RoboBuddy neither the tabs nor the search show them.
     */
    public static void addCreativeItems(final Consumer<ItemLike> output) {
        if (serverHasRoboBuddy()) {
            output.accept(ModItems.ROBOT_CORE);
            output.accept(ModItems.DAMAGED_ROBOT_CORE);
        }
    }

    public static boolean isRoboBuddyItem(final ItemStack stack) {
        return !stack.isEmpty()
                && BuiltInRegistries.ITEM
                        .getKey(stack.getItem())
                        .getNamespace()
                        .equals(RoboBuddy.MOD_ID);
    }

    /** A RoboBuddy item, or a stack that holds one in a bundle, a container or a crossbow. */
    public static boolean carriesRoboBuddyItem(final ItemStack stack) {
        if (isRoboBuddyItem(stack)) {
            return true;
        }
        if (stack.isEmpty()) {
            return false;
        }
        for (final TypedDataComponent<?> component : stack.getComponents()) {
            if (component.value() instanceof ContainerComponent<?> container
                    && container.itemCopies().anyMatch(ServerSupport::carriesRoboBuddyItem)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isUnknownToServer(final ItemStack stack) {
        return carriesRoboBuddyItem(stack) && !serverHasRoboBuddy();
    }
}
