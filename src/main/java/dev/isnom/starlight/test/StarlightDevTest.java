package dev.isnom.starlight.test;

import com.google.common.collect.ArrayListMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.auth.EasyAuthGate;
import dev.isnom.starlight.identity.PlayerIdentity;
import dev.isnom.starlight.skin.SkinService;
import dev.isnom.starlight.skin.SkinTextures;
import dev.isnom.starlight.command.DurationParser;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.pvp.PvpGuard;
import dev.isnom.starlight.pvp.PvpToggle;
import dev.isnom.starlight.prank.PrankLevels;
import dev.isnom.starlight.text.BadgeRenderer;
import dev.isnom.starlight.text.ChatDecoration;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.component.ResolvableProfile;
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
		check("§6§lStarlight Core (ISNOM) 26.3§r".equals(server.getServerModName()), "marca F3/getServerModName=" + server.getServerModName());
		check("§6§lHola§r".equals(StarlightConfig.legacyCodes("&6&lHola&r")), "los códigos & se traducen a §");
		Path config = FabricLoader.getInstance().getConfigDir().resolve("starlight_core.json");
		String json = Files.readString(config);
		check(json.contains("&6&lStarlight Core (ISNOM) 26.3&r"), "la config guarda la marca con códigos &");
		check(json.contains("\"chatHead\": true"), "chatHead activo");
		check(json.contains("sessionserver.mojang.com"), "proveedor de Mojang");
		check(json.contains("api.minetools.eu"), "proveedor MineTools");
		check(json.contains("api.ashcon.app"), "proveedor Ashcon");
		check(EasyAuthGate.allowsBadges(null), "sin EasyAuth las insignias se muestran");
		check(json.contains("\"filantropia\""), "la config incluye filantropia");
		check(json.contains("Filantropía"), "nombre Filantropía");
		check(json.contains("❤") || json.contains("\\u2764"), "icono corazón");
		check(json.contains("#AA0000"), "color de filantropia");
		check(json.contains("\"leyenda\""), "la config incluye leyenda");
		check(StarlightConfig.get().medal("leyenda").bold, "leyenda va en negrita");
		check("\u2605".equals(StarlightConfig.get().medal("leyenda").icon), "icono estrella de leyenda");
		check(json.contains("\"levelLockDays\": 7"), "bloqueo de nivel de 7 días");
		check(json.contains("\"pvpToggleCooldownSeconds\": 60"), "cooldown de pvp");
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
		check(PvpGuard.blocksPvp(false, false, false), "sin + no hay PvP");
		check(PvpGuard.blocksPvp(true, false, false), "hace falta + en los dos");
		check(!PvpGuard.blocksPvp(true, true, false), "los dos con + pueden pelear");
		check(!PvpGuard.blocksPvp(false, false, true), "el daño propio no se bloquea");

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

		MutableComponent badges = BadgeRenderer.badges(PrankLevels.EXTREMAS, true, java.util.List.of(new MedalGrant("configurador", Optional.empty()), new MedalGrant("serendipia", Optional.of(System.currentTimeMillis() + 1000))));
		check(badges.getString().contains("☠+") && !badges.getString().contains("☠ +"), "el + va pegado a la calavera");
		HoverEvent plusHover = find(badges, "☠+").getStyle().getHoverEvent();
		check(plusHover instanceof HoverEvent.ShowText && ((HoverEvent.ShowText) plusHover).value().getString().contains("+ PvP activado"), "el hover del nivel explica el +");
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
		Component suffix = DisplayTeams.composeSuffix(badges, Component.literal(" ★"));
		String suffixText = suffix.getString();
		check(suffixText.startsWith(" ☠"), "hay un espacio antes del icono");
		int skull = suffixText.indexOf('☠');
		int medal = suffixText.indexOf("{ }");
		int star = suffixText.lastIndexOf('★');
		check(skull > 0 && skull < medal && medal < star, "orden: espacio, nivel, medallas, sufijo vanilla (" + suffixText + ")");
		check(!suffixText.contains("[Rojo]"), "el rango no va en el sufijo");

		StarlightConfig.get().skinFetch().providers.clear();
		UUID offlineId = UUIDUtil.createOfflinePlayerUUID("CrackedGuy");
		check(!PlayerIdentity.isPremiumUuid(offlineId, "CrackedGuy"), "UUID offline");
		UUID premiumId = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
		check(PlayerIdentity.isPremiumUuid(premiumId, "NotchLocal"), "UUID premium no se recalcula");
		check(!premiumId.equals(UUIDUtil.createOfflinePlayerUUID("NotchLocal")), "el UUID premium no es el offline del nombre");
		data.setLevel(premiumId, "NotchLocal", PrankLevels.BASICAS);
		runCommand(server, "prank get NotchLocal");
		check(PrankLevels.BASICAS.equals(data.level(premiumId)), "el nombre resuelve al UUID guardado");
		check(data.players().get(UUIDUtil.createOfflinePlayerUUID("NotchLocal")) == null, "no se crea un UUID offline a partir del nombre");
		check(SkinTextures.parse("{\"properties\":[{\"name\":\"textures\",\"value\":\"abc\",\"signature\":\"sig\"}]}").orElseThrow().value().equals("abc"), "json de Mojang");
		check(SkinTextures.parse("{\"raw\":{\"properties\":[{\"name\":\"textures\",\"value\":\"mine\",\"signature\":\"s\"}]}}").orElseThrow().value().equals("mine"), "json de MineTools");
		check(SkinTextures.parse("{\"textures\":{\"raw\":[{\"name\":\"textures\",\"value\":\"ash\",\"signature\":\"s\"}]}}").orElseThrow().value().equals("ash"), "json de Ashcon");
		var properties = ArrayListMultimap.<String, Property>create();
		properties.put("textures", new Property("textures", "tailor-value", "tailor-sig"));
		GameProfile tailored = new GameProfile(offlineId, "CrackedGuy", new PropertyMap(properties));
		ResolvableProfile tailoredProfile = SkinService.profileFor(tailored);
		check(tailoredProfile instanceof ResolvableProfile.Static, "la cabeza con texturas no se resuelve por nombre");
		check(tailoredProfile.partialProfile().properties().get("textures").iterator().next().value().equals("tailor-value"), "FabricTailor tiene prioridad");
		ResolvableProfile fallback = SkinService.profileFor(new GameProfile(offlineId, "CrackedGuy"));
		check(fallback.partialProfile().properties().get("textures").isEmpty(), "sin texturas, skin por defecto");
		check(fallback.partialProfile().name().isEmpty(), "la skin por defecto no lleva el nombre");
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

		runCommand(server, "medalla dar TestPlayer filantropia");
		check(data.players().get(PLAYER_ID).medal("filantropia").orElseThrow().permanent(), "filantropia permanente");
		runCommand(server, "prank pvp TestPlayer on");
		check(data.pvpPlus(PLAYER_ID), "el operador activa +");
		runCommand(server, "prank set TestPlayer sin_pranks");
		check(!data.pvpPlus(PLAYER_ID), "sin pranks quita el +");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, true, true) == PvpToggle.Result.NEEDS_LEVEL, "sin pranks no puede llevar +");
		runCommand(server, "prank set TestPlayer elite");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, true, false) == PvpToggle.Result.OK, "autocambio de +");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, false) == PvpToggle.Result.COOLDOWN, "cooldown de autocambio");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, true) == PvpToggle.Result.OK, "el operador ignora el cooldown");
		PvpGuard.tagCombat(PLAYER_ID);
		data.setPvpPlus(PLAYER_ID, PLAYER_NAME, true);
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, false) == PvpToggle.Result.COMBAT || PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, false) == PvpToggle.Result.COOLDOWN, "el combate o el cooldown impiden quitar +");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, true) == PvpToggle.Result.OK, "el operador ignora el combate");

		long now = System.currentTimeMillis();
		data.clearLevelLock(PLAYER_ID);
		check(data.selfSetLevel(PLAYER_ID, PLAYER_NAME, PrankLevels.BASICAS, now) == StarlightSavedData.SelfLevelResult.OK, "el primer autocambio de nivel es libre");
		check(data.pvpPlus(PLAYER_ID) || !PrankLevels.SIN_PRANKS.equals(data.level(PLAYER_ID)), "sigue en un nivel con pranks");
		check(data.selfSetLevel(PLAYER_ID, PLAYER_NAME, PrankLevels.ELITE, now) == StarlightSavedData.SelfLevelResult.LOCKED, "el autocambio queda bloqueado");
		long stamp = data.levelChangedAt(PLAYER_ID);
		runCommand(server, "prank set TestPlayer intermedias");
		check(data.levelChangedAt(PLAYER_ID) == stamp, "el set de operador no reinicia el bloqueo");
		runCommand(server, "prank unlock TestPlayer");
		check(data.levelChangedAt(PLAYER_ID) == 0L, "unlock quita el bloqueo");
		check(data.selfSetLevel(PLAYER_ID, PLAYER_NAME, PrankLevels.SIN_PRANKS, now) == StarlightSavedData.SelfLevelResult.OK, "puede volver a sin pranks");
		check(!data.pvpPlus(PLAYER_ID), "volver a sin pranks quita el +");
		runCommand(server, "prank set TestPlayer elite reiniciar");
		check(data.levelChangedAt(PLAYER_ID) > 0L, "reiniciar empieza el bloqueo");
		check(data.levelLockRemainingMillis(PLAYER_ID, System.currentTimeMillis()) > 6L * 86_400_000L, "quedan casi 7 días");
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
