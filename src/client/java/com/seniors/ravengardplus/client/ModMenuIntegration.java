package com.seniors.ravengardplus.client;

import com.seniors.ravengardplus.client.config.RavengardConfig;
import com.seniors.ravengardplus.client.update.UpdateChecker;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import com.terraformersmc.modmenu.api.UpdateChannel;
import com.terraformersmc.modmenu.api.UpdateInfo;
import net.minecraft.network.chat.Component;

public final class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return RavengardConfig::createScreen;
	}

	@Override
	public com.terraformersmc.modmenu.api.UpdateChecker getUpdateChecker() {
		return () -> {
			String version = UpdateChecker.awaitNewerVersion();
			return version == null ? null : new UpdateInfo() {
				@Override
				public boolean isUpdateAvailable() {
					return true;
				}

				@Override
				public Component getUpdateMessage() {
					// Mod Menu's own "v%s on %s" line
					return Component.translatable("modmenu.updateText", version, "Modrinth");
				}

				@Override
				public String getDownloadLink() {
					return UpdateChecker.downloadPage();
				}

				@Override
				public UpdateChannel getUpdateChannel() {
					return UpdateChannel.RELEASE;
				}
			};
		};
	}
}
