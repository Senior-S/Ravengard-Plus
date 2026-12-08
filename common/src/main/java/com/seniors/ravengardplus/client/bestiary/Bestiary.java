package com.seniors.ravengardplus.client.bestiary;

import com.seniors.ravengardplus.client.ScreenCompat;
import com.seniors.ravengardplus.client.bestiary.BestiaryCatalog.Creature;
import com.seniors.ravengardplus.client.config.RavengardConfig;
import com.seniors.ravengardplus.client.minimap.MinimapReader;
import com.seniors.ravengardplus.client.mixin.ItemDisplayAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;

import java.util.List;

public final class Bestiary {
	public static final boolean ENABLED = false;
	private static final String NAMESPACE = "hypixel_ravengard";
	private static final int SCAN_INTERVAL = 10;
	private static final double SIGHT_RANGE = 32;
	private static KeyMapping key;
	private static boolean openRequested;
	private static int ticks;

	private Bestiary() {
	}

	public static void setKey(KeyMapping mapping) {
		key = mapping;
	}

	public static KeyMapping key() {
		return key;
	}

	// Commands run while the chat screen is still open, so the bestiary opens on the next tick instead
	public static void requestOpen() {
		openRequested = true;
	}

	public static boolean isFound(Creature creature) {
		return RavengardConfig.HANDLER.instance().bestiaryFound.contains(creature.id());
	}

	public static void tick(Minecraft client) {
		if (key != null) {
			while (key.consumeClick()) {
				openRequested = true;
			}
		}
		if (openRequested) {
			openRequested = false;
			if (client.player != null && !(ScreenCompat.get(client) instanceof BestiaryScreen)) {
				ScreenCompat.set(client, new BestiaryScreen());
			}
		}
		if (++ticks % SCAN_INTERVAL == 0) {
			scan(client);
		}
	}

	private static void scan(Minecraft client) {
		if (client.level == null || client.player == null || !MinimapReader.current().inGame()) {
			return;
		}
		List<String> found = RavengardConfig.HANDLER.instance().bestiaryFound;
		double range = SIGHT_RANGE * SIGHT_RANGE;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (!(entity instanceof Display.ItemDisplay display) || entity.distanceToSqr(client.player) > range) {
				continue;
			}
			Identifier model = ((ItemDisplayAccessor) display).ravengardPlus$getItemStack().get(DataComponents.ITEM_MODEL);
			if (model == null || !model.getNamespace().equals(NAMESPACE) || !model.getPath().startsWith("entity/")) {
				continue;
			}
			String[] path = model.getPath().split("/");
			Creature creature = path.length > 2 ? BestiaryCatalog.forModel(client, path[1]) : null;
			if (creature == null || found.contains(creature.id()) || !client.player.hasLineOfSight(entity)) {
				continue;
			}
			found.add(creature.id());
			RavengardConfig.HANDLER.save();
			announce(client, creature);
		}
	}

	private static void announce(Minecraft client, Creature creature) {
		if (!RavengardConfig.HANDLER.instance().bestiaryMessages || key == null) {
			return;
		}
		client.player.sendSystemMessage(Component.translatable("ravengard-plus.bestiary.found",
				Component.literal(creature.name()).withStyle(ChatFormatting.WHITE),
				key.getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY));
	}
}
