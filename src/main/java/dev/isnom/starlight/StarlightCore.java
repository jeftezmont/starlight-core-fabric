package dev.isnom.starlight;

import dev.isnom.starlight.command.MedalCommands;
import dev.isnom.starlight.command.ProfileCommands;
import dev.isnom.starlight.command.RankCommands;
import dev.isnom.starlight.command.StarlightAdminCommands;
import dev.isnom.starlight.command.StarlightCommands;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.display.TabHealth;
import dev.isnom.starlight.pvp.PvpGuard;
import dev.isnom.starlight.skin.SkinService;
import dev.isnom.starlight.test.StarlightDevTest;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StarlightCore implements ModInitializer {
	public static final String MOD_ID = "starlight_core";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		StarlightConfig.load();
		SkinService.load();
		StarlightCommands.register();
		ProfileCommands.register();
		MedalCommands.register();
		RankCommands.register();
		StarlightAdminCommands.register();
		PvpGuard.register();
		DisplayTeams.register();
		TabHealth.register();
		ServerLifecycleEvents.SERVER_STARTED.register(StarlightDevTest::onServerStarted);
		LOGGER.info("Starlight Core listo (solo servidor). Marca: {}", StarlightConfig.get().brand());
	}
}
