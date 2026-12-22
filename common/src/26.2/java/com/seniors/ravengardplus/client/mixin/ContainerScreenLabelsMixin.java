package com.seniors.ravengardplus.client.mixin;

import com.seniors.ravengardplus.client.accessory.AccessorySlotHint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Chests and other containers show the accessory slots too, so the hint follows the cursor there
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenLabelsMixin {
	@Inject(method = "extractLabels", at = @At("TAIL"))
	private void ravengardPlus$drawAccessorySlotHint(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo callbackInfo) {
		// The inventory screen draws its own, after its labels
		if ((Object) this instanceof InventoryScreen) {
			return;
		}
		AccessorySlotHint.draw(graphics, ((AbstractContainerScreen<?>) (Object) this).getMenu());
	}
}
