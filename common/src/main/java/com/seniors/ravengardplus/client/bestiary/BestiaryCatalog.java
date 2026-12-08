package com.seniors.ravengardplus.client.bestiary;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class BestiaryCatalog {
	private static final Identifier DATA = Identifier.fromNamespaceAndPath("ravengard-plus", "bestiary/creatures.json");
	private static List<Creature> creatures;
	private static Map<String, Creature> byModel = Map.of();
	private static boolean sample;

	private BestiaryCatalog() {
	}

	public enum Type {
		MOB, ELITE, MINIBOSS, BOSS;

		public String key() {
			return "ravengard-plus.bestiary.type." + name().toLowerCase(Locale.ROOT);
		}
	}

	public record Ability(String name, String text) {
	}

	public record Creature(String id, String name, Type type, String portrait, String location, String description,
						   List<Ability> abilities, List<String> tips, List<String> models) {
		public String model() {
			return models.getFirst();
		}
	}

	public static List<Creature> all(Minecraft client) {
		if (creatures == null) {
			load(client);
		}
		return creatures;
	}

	public static Creature forModel(Minecraft client, String folder) {
		all(client);
		return byModel.get(folder);
	}

	public static boolean isSample(Minecraft client) {
		all(client);
		return sample;
	}

	public static void reload(Minecraft client) {
		creatures = null;
		load(client);
	}

	private static void load(Minecraft client) {
		List<Creature> loaded = new ArrayList<>();
		Map<String, Creature> models = new HashMap<>();
		boolean loadedSample = false;
		Optional<Resource> resource = client.getResourceManager().getResource(DATA);
		if (resource.isPresent()) {
			try (Reader reader = resource.get().openAsReader()) {
				JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
				loadedSample = root.has("sample") && root.get("sample").getAsBoolean();
				for (JsonElement element : root.getAsJsonArray("creatures")) {
					Creature creature = parse(element.getAsJsonObject());
					loaded.add(creature);
					for (String model : creature.models()) {
						models.put(model, creature);
					}
				}
			} catch (Exception exception) {
				loaded.clear();
				models.clear();
			}
		}
		creatures = List.copyOf(loaded);
		byModel = models;
		sample = loadedSample;
	}

	private static Creature parse(JsonObject json) {
		String id = json.get("id").getAsString();
		List<Ability> abilities = new ArrayList<>();
		for (JsonElement element : array(json, "abilities")) {
			JsonObject ability = element.getAsJsonObject();
			abilities.add(new Ability(ability.get("name").getAsString(), ability.get("text").getAsString()));
		}
		List<String> tips = new ArrayList<>();
		for (JsonElement element : array(json, "tips")) {
			tips.add(element.getAsString());
		}
		// Creatures with several looks, like the bottle mimics, list every model folder as an alias
		List<String> models = new ArrayList<>();
		for (JsonElement element : array(json, "aliases")) {
			models.add(element.getAsString());
		}
		if (models.isEmpty()) {
			models.add(id);
		}
		return new Creature(
				id,
				json.get("name").getAsString(),
				Type.valueOf(json.get("type").getAsString().toUpperCase(Locale.ROOT)),
				string(json, "portrait", "head"),
				string(json, "location", ""),
				string(json, "description", ""),
				List.copyOf(abilities),
				List.copyOf(tips),
				List.copyOf(models)
		);
	}

	private static JsonArray array(JsonObject json, String key) {
		return json.has(key) ? json.getAsJsonArray(key) : new JsonArray();
	}

	private static String string(JsonObject json, String key, String fallback) {
		return json.has(key) ? json.get(key).getAsString() : fallback;
	}
}
