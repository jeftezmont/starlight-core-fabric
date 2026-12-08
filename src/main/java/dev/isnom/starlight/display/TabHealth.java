package dev.isnom.starlight.display;

import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.config.TabSettings;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

public final class TabHealth {
	public static final String OBJECTIVE = "starlight_vida";

	private TabHealth() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(TabHealth::apply);
	}

	public static void apply(MinecraftServer server) {
		Scoreboard scoreboard = server.getScoreboard();
		TabSettings tab = StarlightConfig.get().tab();
		Objective current = scoreboard.getDisplayObjective(DisplaySlot.LIST);
		Objective ours = ensure(scoreboard);
		if (!tab.showHealth()) {
			if (ours != null && current == ours) {
				scoreboard.setDisplayObjective(DisplaySlot.LIST, null);
			}
			return;
		}
		if (ours == null) {
			return;
		}
		if (current == null || current == ours) {
			if (current != ours) {
				scoreboard.setDisplayObjective(DisplaySlot.LIST, ours);
			}
			return;
		}
		if (tab.forceHealth()) {
			scoreboard.setDisplayObjective(DisplaySlot.LIST, ours);
			return;
		}
		StarlightCore.LOGGER.warn(
			"La lista TAB ya muestra el objetivo '{}'. Los corazones no lo sustituyen. Pon tab.forceHealth en true para forzarlo.",
			current.getName()
		);
	}

	private static Objective ensure(Scoreboard scoreboard) {
		Objective existing = scoreboard.getObjective(OBJECTIVE);
		if (existing == null) {
			return scoreboard.addObjective(
				OBJECTIVE,
				ObjectiveCriteria.HEALTH,
				Component.literal("Vida"),
				ObjectiveCriteria.RenderType.HEARTS,
				true,
				null
			);
		}
		if (existing.getCriteria() != ObjectiveCriteria.HEALTH) {
			StarlightCore.LOGGER.warn("El objetivo starlight_vida no usa el criterio health. No se sustituye.");
			return null;
		}
		if (existing.getRenderType() != ObjectiveCriteria.RenderType.HEARTS) {
			existing.setRenderType(ObjectiveCriteria.RenderType.HEARTS);
		}
		return existing;
	}
}
