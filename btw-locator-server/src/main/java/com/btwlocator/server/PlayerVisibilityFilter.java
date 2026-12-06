package com.btwlocator.server;

import btw.block.BTWBlocks;
import btw.block.blocks.CarvedPumpkinBlock;
import btw.block.blocks.PumpkinBlock;
import net.minecraft.src.Block;
import net.minecraft.src.BlockPumpkin;
import net.minecraft.src.EntityPlayerMP;
import net.minecraft.src.Item;
import net.minecraft.src.ItemStack;

/**
 * 100% server-side target visibility & stealth filter.
 * Prevents hidden players from ever being included in BTWLoc|Sync packets.
 *
 * Checks both Vanilla 1.6.4 wearable disguises (Item.skull, Block.pumpkin, Block.pumpkinLantern)
 * and Better Than Wolves CE 3.1.1 pumpkin blocks (BTWBlocks.carvedPumpkin, BTWBlocks.freshPumpkin,
 * BTWBlocks.jackOLantern, CarvedPumpkinBlock, PumpkinBlock).
 */
public final class PlayerVisibilityFilter {
    private static final int HELMET_SLOT_INDEX = 3;

    private PlayerVisibilityFilter() {
    }

    /**
     * Returns true iff {@code target} should be visible on {@code observer}'s Locator Bar.
     */
    public static boolean isTargetVisibleTo(EntityPlayerMP observer, EntityPlayerMP target) {
        if (observer == null || target == null) {
            return false;
        }
        if (observer == target) {
            return false;
        }
        String obsName = observer.getCommandSenderName();
        String tgtName = target.getCommandSenderName();
        if (obsName != null && obsName.equals(tgtName)) {
            return false;
        }
        if (!observer.isEntityAlive() || !target.isEntityAlive()) {
            return false;
        }
        if (observer.dimension != target.dimension) {
            return false;
        }
        if (target.isSneaking()) {
            return false;
        }
        if (target.isInvisible()) {
            return false;
        }
        if (isWearingDisguiseHelmet(target)) {
            return false;
        }
        return true;
    }

    /**
     * Checks helmet armor slot (inventory.armorInventory[3]) for mob heads (Item.skull)
     * or any Vanilla / BTW CE 3.1.1 pumpkin block (carved pumpkin, fresh pumpkin, jack o' lantern).
     */
    public static boolean isWearingDisguiseHelmet(EntityPlayerMP player) {
        if (player == null || player.inventory == null || player.inventory.armorInventory == null) {
            return false;
        }
        if (player.inventory.armorInventory.length <= HELMET_SLOT_INDEX) {
            return false;
        }
        ItemStack helmet = player.inventory.armorInventory[HELMET_SLOT_INDEX];
        if (helmet == null) {
            return false;
        }

        int itemId = helmet.itemID;

        // 1. Mob skulls / player heads (Vanilla 1.6.4 Item.skull)
        if (Item.skull != null && itemId == Item.skull.itemID) {
            return true;
        }

        // 2. Vanilla 1.6.4 pumpkin & lit pumpkin blocks
        if (Block.pumpkin != null && itemId == Block.pumpkin.blockID) {
            return true;
        }
        if (Block.pumpkinLantern != null && itemId == Block.pumpkinLantern.blockID) {
            return true;
        }

        // 3. BTW CE 3.1.1 pumpkin blocks (SlotArmor in BTW CE checks BTWBlocks.carvedPumpkin)
        if (BTWBlocks.carvedPumpkin != null && itemId == BTWBlocks.carvedPumpkin.blockID) {
            return true;
        }
        if (BTWBlocks.freshPumpkin != null && itemId == BTWBlocks.freshPumpkin.blockID) {
            return true;
        }
        if (BTWBlocks.jackOLantern != null && itemId == BTWBlocks.jackOLantern.blockID) {
            return true;
        }

        // 4. Class hierarchy fallback for any custom pumpkin subclasses
        if (itemId >= 0 && itemId < Block.blocksList.length) {
            Block block = Block.blocksList[itemId];
            if (block instanceof BlockPumpkin
                    || block instanceof CarvedPumpkinBlock
                    || block instanceof PumpkinBlock) {
                return true;
            }
        }

        return false;
    }
}
