package io.github.brainage04.robobuddy.mixin;

import io.github.brainage04.robobuddy.item.RobotCoreRepair;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets an anvil repair a Damaged Robot Core with iron or copper ingots. Vanilla returns no repair
 * result for an item that is neither damageable nor enchantable, so this injects the result after
 * vanilla's own logic ran.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    private static final int REPAIR_LEVEL_COST = 1;

    @Shadow @Final private DataSlot cost;

    @Shadow private int repairItemCountCost;

    @Inject(method = "createResult", at = @At("RETURN"))
    private void createResult$repairRobotCore(final CallbackInfo ci) {
        final AnvilMenu menu = (AnvilMenu) (Object) this;
        final ItemStack input = menu.getSlot(0).getItem();
        if (RobotCoreRepair.isDamagedCore(input)
                && RobotCoreRepair.isRepairMaterial(menu.getSlot(1).getItem())) {
            menu.getSlot(2).set(RobotCoreRepair.repaired(input));
            this.cost.set(REPAIR_LEVEL_COST);
            this.repairItemCountCost = RobotCoreRepair.MATERIAL_COUNT;
        }
    }
}
