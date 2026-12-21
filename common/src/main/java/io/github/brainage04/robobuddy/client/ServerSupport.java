package io.github.brainage04.robobuddy.client;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.registry.ModTags;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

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

    public static boolean isRoboBuddyItem(final ItemStack stack) {
        return !stack.isEmpty()
                && BuiltInRegistries.ITEM
                        .getKey(stack.getItem())
                        .getNamespace()
                        .equals(RoboBuddy.MOD_ID);
    }

    public static boolean isUnknownToServer(final ItemStack stack) {
        return isRoboBuddyItem(stack) && !serverHasRoboBuddy();
    }
}
