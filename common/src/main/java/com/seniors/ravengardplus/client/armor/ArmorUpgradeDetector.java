package com.seniors.ravengardplus.client.armor;

import com.seniors.ravengardplus.client.item.LoreValueParser;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;

public final class ArmorUpgradeDetector {
	private static final EnumMap<EquipmentSlot, ItemStack> BEST_UPGRADES = new EnumMap<>(EquipmentSlot.class);
	private static final EnumMap<EquipmentSlot, Double> BEST_DEFENSE = new EnumMap<>(EquipmentSlot.class);

	private ArmorUpgradeDetector() {
	}

	public static void update(LocalPlayer player, Iterable<ItemStack> candidates, boolean enabled) {
		BEST_UPGRADES.clear();
		BEST_DEFENSE.clear();
		if (!enabled || player == null) {
			return;
		}

		for (ItemStack candidate : candidates) {
			EquipmentSlot slot = armorSlot(candidate);
			if (slot == null) {
				continue;
			}

			double candidateDefense = LoreValueParser.find(candidate, "Defense");
			double bestDefense = BEST_DEFENSE.computeIfAbsent(slot,
					equipmentSlot -> LoreValueParser.find(player.getItemBySlot(equipmentSlot), "Defense"));
			if (candidateDefense >= 0 && candidateDefense > bestDefense) {
				BEST_UPGRADES.put(slot, candidate);
				BEST_DEFENSE.put(slot, candidateDefense);
			}
		}
	}

	// Null when the item isn't armor the player's class can wear
	public static @Nullable EquipmentSlot armorSlot(ItemStack stack) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable == null || equippable.slot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
			return null;
		}
		Identifier itemModel = stack.get(DataComponents.ITEM_MODEL);
		return itemModel != null && itemModel.getPath().endsWith("_greyed") ? null : equippable.slot();
	}

	public static boolean beatsEquipped(LocalPlayer player, ItemStack candidate, EquipmentSlot slot) {
		ItemStack equipped = player.getItemBySlot(slot);
		return equipped.isEmpty() || LoreValueParser.find(candidate, "Defense") > LoreValueParser.find(equipped, "Defense");
	}

	public static boolean isUpgrade(ItemStack candidate) {
		for (ItemStack bestUpgrade : BEST_UPGRADES.values()) {
			if (candidate == bestUpgrade) {
				return true;
			}
		}
		return false;
	}
}
