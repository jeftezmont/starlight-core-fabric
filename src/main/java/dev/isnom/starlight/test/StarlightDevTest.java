package dev.isnom.starlight.test;

import com.mojang.authlib.GameProfile;
import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.command.DurationParser;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.pvp.PvpGuard;
import dev.isnom.starlight.prank.PrankLevels;
import dev.isnom.starlight.text.BadgeRenderer;
import dev.isnom.starlight.text.ChatDecoration;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.scores.PlayerTeam;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

public final class StarlightDevTest {
	public static final UUID PLAYER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
	public static final String PLAYER_NAME = "TestPlayer";

	private StarlightDevTest() {
	}

	public static void onServerStarted(MinecraftServer server) {
		if (!enabled()) {
			return;
		}
		try {
			run(server);
			write(server, "PASS\n");
			StarlightCore.LOGGER.info("STARLIGHT_TEST PASS");
			server.halt(false);
		} catch (Throwable error) {
			StarlightCore.LOGGER.error("STARLIGHT_TEST FAIL", error);
			try {
				write(server, "FAIL\n" + error + "\n");
			} catch (IOException ignored) {
				StarlightCore.LOGGER.error("No se pudo escribir el resultado de la prueba", ignored);
			}
			Runtime.getRuntime().halt(1);
		}
	}

	private static boolean enabled() {
		return "1".equals(System.getenv("STARLIGHT_TEST")) || Boolean.getBoolean("starlight.test");
	}

	private static void run(MinecraftServer server) throws Exception {
		check("Starlight Core (ISNOM) 26.3".equals(server.getServerModName()), "marca F3/getServerModName=" + server.getServerModName());
		Path config = FabricLoader.getInstance().getConfigDir().resolve("starlight_core.json");
		String json = Files.readString(config);
		check(json.contains("\"configurador\""), "la config incluye configurador");
		check(json.contains("{ }"), "el icono del configurador es { }");
		check(json.contains("\"bold\": true"), "el configurador tiene bold");
		check(json.contains("Configurador del servidor"), "nombre de la medalla");
		check(json.contains("#55FFFF"), "color aqua");
		check(StarlightConfig.get().medal("configurador").bold, "flag bold en memoria");
		check(!StarlightConfig.get().medal("serendipia").bold, "serendipia no va en negrita");

		OptionalLong week = DurationParser.parseMillis("7d");
		check(week.isPresent() && week.getAsLong() == 7L * 86_400_000L, "7d");
		check(DurationParser.parseMillis("12h").orElse(0L) == 12L * 3_600_000L, "12h");
		check(DurationParser.parseMillis("1d2h30m5s").isPresent(), "combinación");
		check(DurationParser.parseMillis("7").isEmpty(), "duración inválida");
		check(PvpGuard.blocksPvp(true, false, false), "sin pranks no daña");
		check(PvpGuard.blocksPvp(false, true, false), "sin pranks no recibe");
		check(!PvpGuard.blocksPvp(false, false, false), "otros niveles tienen PvP");
		check(!PvpGuard.blocksPvp(true, true, true), "el daño propio no se bloquea");

		server.services().nameToIdCache().add(new NameAndId(PLAYER_ID, PLAYER_NAME));
		runCommand(server, "prank list");
		runCommand(server, "medalla lista");
		runCommand(server, "prank");
		runCommand(server, "prank set TestPlayer elite");
		StarlightSavedData data = StarlightSavedData.get(server);
		check(PrankLevels.ELITE.equals(data.level(PLAYER_ID)), "nivel elite");
		runCommand(server, "prank set TestPlayer noexiste");
		check(PrankLevels.ELITE.equals(data.level(PLAYER_ID)), "un nivel inválido no pisa el anterior");
		runCommand(server, "prank get TestPlayer");
		runCommand(server, "medalla dar TestPlayer configurador");
		MedalGrant configurador = data.players().get(PLAYER_ID).medal("configurador").orElseThrow();
		check(configurador.permanent(), "configurador permanente");
		runCommand(server, "medalla dar TestPlayer serendipia 7d");
		MedalGrant serendipia = data.players().get(PLAYER_ID).medal("serendipia").orElseThrow();
		long left = serendipia.expiresAt().orElseThrow() - System.currentTimeMillis();
		check(Math.abs(left - 7L * 86_400_000L) < 120_000L, "serendipia caduca en 7 días");
		runCommand(server, "medalla lista TestPlayer");
		runCommand(server, "medalla quitar TestPlayer serendipia");
		check(data.players().get(PLAYER_ID).medal("serendipia").isEmpty(), "serendipia retirada");
		check(data.players().get(PLAYER_ID).medal("configurador").isPresent(), "configurador se mantiene");

		MutableComponent badges = BadgeRenderer.badges(PrankLevels.EXTREMAS, java.util.List.of(new MedalGrant("configurador", Optional.empty()), new MedalGrant("serendipia", Optional.of(System.currentTimeMillis() + 1000))));
		Component configuradorIcon = find(badges, "{ }");
		check(configuradorIcon != null && configuradorIcon.getStyle().isBold(), "icono configurador en negrita");
		check(configuradorIcon.getStyle().getColor() != null && configuradorIcon.getStyle().getColor().getValue() == 0x55FFFF, "color del icono");
		HoverEvent hover = configuradorIcon.getStyle().getHoverEvent();
		check(hover instanceof HoverEvent.ShowText, "hover del configurador");
		String hoverText = ((HoverEvent.ShowText) hover).value().getString();
		check(hoverText.contains("Configurador del servidor"), "hover con el nombre");
		check(hoverText.contains("tras bambalinas"), "hover con la descripción");
		Component serendipiaIcon = find(badges, "✪");
		check(serendipiaIcon != null && !serendipiaIcon.getStyle().isBold(), "serendipia sin negrita");
		Component prefix = DisplayTeams.composePrefix(badges, Component.literal("[Rojo] "));
		check(prefix.getString().contains("☠") && prefix.getString().contains("{ }") && prefix.getString().contains("[Rojo] "), "el prefijo conserva el del equipo");

		Component decorated = ChatDecoration.decorateName(new GameProfile(PLAYER_ID, PLAYER_NAME), Component.literal("Nombre"));
		check(!decorated.getSiblings().isEmpty() && decorated.getSiblings().getFirst().getContents() instanceof ObjectContents contents
			&& contents.contents() instanceof PlayerSprite, "la cabeza es un componente object");
		check(decorated.getString().contains("Nombre"), "el nombre firmado no se sustituye");

		PlayerTeam red = server.getScoreboard().addPlayerTeam("rojo_test");
		red.setAllowFriendlyFire(false);
		UUID other = UUID.fromString("22222222-3333-4444-5555-666666666666");
		data.setLogicalTeam(PLAYER_ID, "rojo_test");
		data.setLogicalTeam(other, "rojo_test");
		check(DisplayTeams.sameLogicalTeamBlocksDamage(server, PLAYER_ID, other), "fuego amigo del equipo lógico");
		red.setAllowFriendlyFire(true);
		check(!DisplayTeams.sameLogicalTeamBlocksDamage(server, PLAYER_ID, other), "fuego amigo permitido");
		data.setLogicalTeam(PLAYER_ID, null);
		data.setLogicalTeam(other, null);

		data.grantMedal(PLAYER_ID, PLAYER_NAME, "serendipia", Optional.of(System.currentTimeMillis() - 5_000L));
		check(data.purgeExpired(System.currentTimeMillis()).contains(PLAYER_ID), "la medalla caducada se elimina");
		check(data.players().get(PLAYER_ID).medal("serendipia").isEmpty(), "serendipia caducada");
		check(data.players().get(PLAYER_ID).medal("configurador").isPresent(), "la permanente no caduca");

		data.setDirty();
		server.getDataStorage().saveAndJoin();
		Path dataDir = server.getWorldPath(LevelResource.DATA);
		boolean saved = Files.walk(dataDir).anyMatch(path -> path.getFileName().toString().contains("starlight_core"));
		check(saved, "datos guardados en el mundo: " + dataDir);
		StoredPlayer stored = data.players().get(PLAYER_ID);
		check(stored != null && PrankLevels.ELITE.equals(stored.level), "el nivel sigue en el estado persistente");
	}

	private static Component find(Component root, String text) {
		if (text.equals(root.getString())) {
			return root;
		}
		for (Component sibling : root.getSiblings()) {
			Component found = find(sibling, text);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static void runCommand(MinecraftServer server, String command) {
		StarlightCore.LOGGER.info("STARLIGHT_TEST comando /{}", command);
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new IllegalStateException(message);
		}
		StarlightCore.LOGGER.info("STARLIGHT_TEST OK {}", message);
	}

	private static void write(MinecraftServer server, String text) throws IOException {
		Path path = server.getServerDirectory().resolve("starlight-test-result.txt");
		Files.writeString(path, text);
	}
}
