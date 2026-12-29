package com.seniors.ravengardplus.client.item;

import com.seniors.ravengardplus.client.GuiQuads;
import com.seniors.ravengardplus.client.Ravengard;
import com.seniors.ravengardplus.client.accessory.AccessoryUpgradeDetector;
import com.seniors.ravengardplus.client.armor.ArmorUpgradeDetector;
import com.seniors.ravengardplus.client.config.RavengardConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

// Outlines the slot that the armor or accessory on the cursor goes in.
// An empty slot draws no item for the item overlays to hook into, so this draws with the screen's labels instead
public final class EquipSlotHint {
	private static final int TINT_ALPHA = 0x50000000;
	private static final int OUTLINE_ALPHA = 0xFF000000;

	private EquipSlotHint() {
	}

	// Coordinates are the screen's own, like the slots'
	public static void draw(GuiGraphicsExtractor graphics, AbstractContainerMenu menu) {
		RavengardConfig config = RavengardConfig.HANDLER.instance();
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !Ravengard.inside()) {
			return;
		}
		Inventory inventory = client.player.getInventory();
		ItemStack carried = menu.getCarried();
		int target;
		int color;
		// A worse item isn't pointed at, so a hurried click doesn't swap out the better one
		int accessorySlot = AccessoryUpgradeDetector.accessorySlot(carried);
		if (accessorySlot >= 0) {
			if (!config.accessorySlotHintEnabled || !AccessoryUpgradeDetector.beatsEquipped(inventory, carried, accessorySlot)) {
				return;
			}
			target = accessorySlot;
			color = config.accessoryUpgradeColor.getRGB() & 0x00FFFFFF;
		} else {
			EquipmentSlot armorSlot = ArmorUpgradeDetector.armorSlot(carried);
			if (!config.armorSlotHintEnabled || armorSlot == null || !ArmorUpgradeDetector.beatsEquipped(client.player, carried, armorSlot)) {
				return;
			}
			target = armorSlot.getIndex(Inventory.INVENTORY_SIZE);
			color = config.armorUpgradeColor.getRGB() & 0x00FFFFFF;
		}
		for (Slot slot : menu.slots) {
			if (slot.container == inventory && slot.getContainerSlot() == target) {
				GuiQuads.fill(graphics, slot.x, slot.y, slot.x + 16, slot.y + 16, color | TINT_ALPHA);
				// One pixel outside the slot, so an equipped item drawn on top can't hide it
				GuiQuads.outline(graphics, slot.x - 1, slot.y - 1, 18, 18, color | OUTLINE_ALPHA);
				return;
			}
		}
	}
}
