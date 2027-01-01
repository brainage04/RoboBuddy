package io.github.brainage04.robobuddy;

import io.github.brainage04.minecraftmodconventions.VanillaServerClientGameTests;
import io.github.brainage04.robobuddy.client.ServerSupport;
import io.github.brainage04.robobuddy.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.inventory.Hotbar;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Joins a plain vanilla server, which has no RoboBuddy. First the client takes RoboBuddy items
 * inside a bundle and a shulker box, drops them and restores them from a saved hotbar, and must
 * stay connected. Then the conventions' creative-item checks run: no RoboBuddy item is offered in
 * creative, taking one does not kick the player, and the unguarded packet does. Runs only under
 * {@code :fabric:runVanillaServerClientGameTest}, which starts that server.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is marked unstable
public final class RoboBuddyVanillaServerClientGameTest implements FabricClientGameTest {
    private static final int SETTLE_TICKS = 60;

    @Override
    public void runTest(final ClientGameTestContext context) {
        VanillaServerClientGameTests.withVanillaServer(
                context,
                test -> {
                    test.runOnClient(RoboBuddyVanillaServerClientGameTest::checkNestedItems);
                    test.waitTicks(SETTLE_TICKS);
                });
        VanillaServerClientGameTests.checkCreativeItems(
                context,
                VanillaServerClientGameTests.CreativeItems.of(
                        "RoboBuddy",
                        ServerSupport::serverHasRoboBuddy,
                        ServerSupport::isRoboBuddyItem,
                        () -> new ItemStack(ModItems.ROBOT_CORE)));
    }

    private static void checkNestedItems(final Minecraft client) {
        final ItemStack robotBundle = bundleOf(new ItemStack(ModItems.ROBOT_CORE));
        final ItemStack robotShulker = shulkerOf(new ItemStack(ModItems.DAMAGED_ROBOT_CORE));
        final ItemStack plainBundle = bundleOf(new ItemStack(Items.APPLE));
        require(ServerSupport.carriesRoboBuddyItem(robotBundle), "a bundle holding a Robot Core");
        require(ServerSupport.carriesRoboBuddyItem(robotShulker), "a shulker box holding one");
        require(!ServerSupport.carriesRoboBuddyItem(plainBundle), "a bundle of vanilla items");

        final int slot = VanillaServerClientGameTests.HOTBAR_MENU_SLOT;
        for (final ItemStack held : List.of(robotBundle, robotShulker)) {
            client.player.getInventory().setItem(0, held.copy());
            final Hotbar hotbar = new Hotbar();
            hotbar.storeFrom(client.player.getInventory(), client.level.registryAccess());
            client.player.getInventory().setItem(0, ItemStack.EMPTY);
            if (!hotbar.load(client.level.registryAccess()).getFirst().isEmpty()) {
                throw new AssertionError("A saved hotbar must load " + held + " empty here");
            }

            client.player.inventoryMenu.getSlot(slot).set(held.copy());
            client.gameMode.handleCreativeModeItemAdd(held.copy(), slot);
            if (!client.player.inventoryMenu.getSlot(slot).getItem().isEmpty()) {
                throw new AssertionError("Taking " + held + " must empty the slot it was put in");
            }
            // A drop that is not cancelled sends a packet the server cannot decode, which the
            // wait after this check turns into a disconnect.
            client.gameMode.handleCreativeModeItemDrop(held.copy());
        }

        client.player.getInventory().setItem(0, plainBundle.copy());
        final Hotbar hotbar = new Hotbar();
        hotbar.storeFrom(client.player.getInventory(), client.level.registryAccess());
        client.player.getInventory().setItem(0, ItemStack.EMPTY);
        if (hotbar.load(client.level.registryAccess()).getFirst().isEmpty()) {
            throw new AssertionError("A saved hotbar must keep a bundle of vanilla items");
        }
        // The packet of a bundle the server can decode must still be sent: the wait after this
        // check shows whether the server kept the connection.
        client.gameMode.handleCreativeModeItemAdd(plainBundle.copy(), slot);
    }

    private static ItemStack bundleOf(final ItemStack inside) {
        final ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(
                DataComponents.BUNDLE_CONTENTS,
                new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(inside))));
        return bundle;
    }

    private static ItemStack shulkerOf(final ItemStack inside) {
        final ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
        shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(inside)));
        return shulker;
    }

    private static void require(final boolean condition, final String what) {
        if (!condition) {
            throw new AssertionError("Unexpected ServerSupport verdict for " + what);
        }
    }
}
