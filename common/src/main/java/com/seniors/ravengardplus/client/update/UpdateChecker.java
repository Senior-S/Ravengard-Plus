package com.seniors.ravengardplus.client.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.seniors.ravengardplus.client.ScreenCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UpdateChecker {
	private static final URI DOWNLOAD_PAGE = URI.create("https://modrinth.com/mod/ravengardplus");
	private static final String MODRINTH_VERSIONS = "https://api.modrinth.com/v2/project/ravengardplus/version";
	// The website's own API. The official CurseForge API needs a key, which can't stay secret in a mod.
	private static final String CURSEFORGE_FILES = "https://www.curseforge.com/api/v1/mods/1635875/files?pageIndex=0&pageSize=50&sort=dateCreated&sortDescending=true";
	private static final Pattern CURSEFORGE_FILE_VERSION = Pattern.compile("^ravengard-plus-(\\d+(?:\\.\\d+)*)");
	private static final Duration TIMEOUT = Duration.ofSeconds(5);
	private static final Logger LOGGER = LogUtils.getLogger();
	private static volatile String newerVersion;
	private static volatile String installedVersion;
	private static final CompletableFuture<String> RESULT = new CompletableFuture<>();
	private static boolean announced;

	private UpdateChecker() {
	}

	// Blocks on the network, so it runs on the telemetry thread
	public static void check(String telemetryLatest, String modVersion, String loader, String minecraftVersion) {
		HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
		String userAgent = "RavengardPlus/" + modVersion;
		String latest = telemetryLatest;
		if (latest == null) {
			latest = fromModrinth(client, userAgent, loader, minecraftVersion);
		}
		if (latest == null) {
			latest = fromCurseForge(client, userAgent, loader, minecraftVersion);
		}
		if (latest == null) {
			LOGGER.info("Ravengard Plus couldn't check for updates");
		} else if (compare(baseVersion(latest), baseVersion(modVersion)) > 0) {
			installedVersion = baseVersion(modVersion);
			newerVersion = baseVersion(latest);
		}
		RESULT.complete(newerVersion);
	}

	// Mod Menu asks on its own thread at launch, often before our check is done
	public static String awaitNewerVersion() {
		try {
			return RESULT.get(30, TimeUnit.SECONDS);
		} catch (ExecutionException | TimeoutException e) {
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}

	public static String downloadPage() {
		return DOWNLOAD_PAGE.toString();
	}

	// Server join messages bury a chat line, so the title screen gets a popup. Chat is the fallback when the game goes straight into a world.
	public static void tick(Minecraft client) {
		String version = newerVersion;
		if (announced || version == null) {
			return;
		}
		Screen screen = ScreenCompat.get(client);
		if (screen instanceof TitleScreen) {
			announced = true;
			ScreenCompat.set(client, new ConfirmScreen(download -> {
				if (download) {
					ConfirmLinkScreen.confirmLinkNow(screen, DOWNLOAD_PAGE);
				} else {
					ScreenCompat.set(client, screen);
				}
			}, Component.translatable("ravengard-plus.update.title", version),
					Component.translatable("ravengard-plus.update.message", installedVersion),
					Component.translatable("ravengard-plus.update.download"),
					Component.translatable("ravengard-plus.update.later")));
		} else if (client.player != null) {
			announced = true;
			client.player.sendSystemMessage(Component.translatable("ravengard-plus.update.available",
					Component.literal(version).withStyle(ChatFormatting.WHITE))
					.withStyle(style -> style.withColor(ChatFormatting.GRAY).withClickEvent(new ClickEvent.OpenUrl(DOWNLOAD_PAGE))));
		}
	}

	private static String fromModrinth(HttpClient client, String userAgent, String loader, String minecraftVersion) {
		String query = "?loaders=" + encode("[\"" + loader + "\"]")
				+ "&game_versions=" + encode("[\"" + minecraftVersion + "\"]")
				+ "&include_changelog=false";
		try {
			String latest = null;
			for (JsonElement element : JsonParser.parseString(get(client, userAgent, MODRINTH_VERSIONS + query)).getAsJsonArray()) {
				JsonObject version = element.getAsJsonObject();
				if ("release".equals(version.get("version_type").getAsString())) {
					latest = newer(latest, baseVersion(version.get("version_number").getAsString()));
				}
			}
			return latest;
		} catch (IOException | RuntimeException e) {
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}

	private static String fromCurseForge(HttpClient client, String userAgent, String loader, String minecraftVersion) {
		try {
			String latest = null;
			JsonObject response = JsonParser.parseString(get(client, userAgent, CURSEFORGE_FILES)).getAsJsonObject();
			for (JsonElement element : response.getAsJsonArray("data")) {
				JsonObject file = element.getAsJsonObject();
				Matcher matcher = CURSEFORGE_FILE_VERSION.matcher(file.get("fileName").getAsString());
				// Release type 1 is a release, as opposed to a beta or alpha
				if (file.get("releaseType").getAsInt() != 1 || !matcher.find()) {
					continue;
				}
				boolean loaderMatches = false;
				boolean minecraftMatches = false;
				for (JsonElement gameVersion : file.getAsJsonArray("gameVersions")) {
					loaderMatches |= gameVersion.getAsString().equalsIgnoreCase(loader);
					minecraftMatches |= gameVersion.getAsString().equals(minecraftVersion);
				}
				if (loaderMatches && minecraftMatches) {
					latest = newer(latest, matcher.group(1));
				}
			}
			return latest;
		} catch (IOException | RuntimeException e) {
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}

	private static String get(HttpClient client, String userAgent, String url) throws IOException, InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(TIMEOUT)
				.header("User-Agent", userAgent)
				.GET()
				.build();
		HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
		if (response.statusCode() / 100 != 2) {
			throw new IOException("HTTP " + response.statusCode() + " from " + url);
		}
		return response.body();
	}

	private static String encode(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8);
	}

	// Published versions carry a "+mc26.3-neoforge" style suffix
	private static String baseVersion(String version) {
		return version.split("\\+", 2)[0];
	}

	private static String newer(String current, String candidate) {
		return current == null || compare(candidate, current) > 0 ? candidate : current;
	}

	private static int compare(String left, String right) {
		String[] leftParts = left.split("\\.");
		String[] rightParts = right.split("\\.");
		for (int index = 0; index < Math.max(leftParts.length, rightParts.length); index++) {
			int difference = number(leftParts, index) - number(rightParts, index);
			if (difference != 0) {
				return difference;
			}
		}
		return 0;
	}

	private static int number(String[] parts, int index) {
		if (index >= parts.length) {
			return 0;
		}
		try {
			return Integer.parseInt(parts[index]);
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
