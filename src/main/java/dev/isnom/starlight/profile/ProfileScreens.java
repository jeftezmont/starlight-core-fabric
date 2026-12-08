package dev.isnom.starlight.profile;

import com.mojang.authlib.GameProfile;
import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.config.LevelEntry;
import dev.isnom.starlight.config.MedalEntry;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.display.NamePlate;
import dev.isnom.starlight.prank.PrankLevels;
import dev.isnom.starlight.text.ChatDecoration;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.BooleanInput;
import net.minecraft.server.dialog.input.TextInput;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ProfileScreens {
	private static final int WIDTH = 300;

	private ProfileScreens() {
	}

	public static void openEditor(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		show(player, editor(server, player.getUUID()), () -> ProfileService.sendLines(player, ProfileService.editorLines(server, player.getUUID())));
	}

	public static void openLevel(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		show(player, levelPicker(server, player.getUUID()), () -> ProfileService.sendLines(player, ProfileService.editorLines(server, player.getUUID())));
	}

	public static void openMedals(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		show(player, medallero(server, player.getUUID()), () -> ProfileService.sendLines(player, ProfileService.editorLines(server, player.getUUID())));
	}

	public static void openView(ServerPlayer player, UUID targetId, String name, boolean op) {
		MinecraftServer server = player.level().getServer();
		List<Component> lines = ProfileService.viewLines(server, targetId, name, op);
		show(player, view(name, lines), () -> ProfileService.sendLines(player, lines));
	}

	public static Dialog editor(MinecraftServer server, UUID id) {
		StarlightSavedData data = StarlightSavedData.get(server);
		StoredPlayer stored = data.getOrCreate(id);
		int notesMax = StarlightConfig.get().profileNotesMaxLength();
		String notes = ProfileText.sanitizeNotes(stored.notes, notesMax);
		String birthday = stored.birthday == null ? "" : stored.birthday;
		if (birthday.length() > 5) {
			birthday = birthday.substring(0, 5);
		}
		List<DialogBody> body = List.of(
			line("Base: " + ProfileService.spot(stored.base)),
			line("Portal: " + ProfileService.spot(stored.portal)),
			new PlainMessage(Component.literal("Nivel de Pranks: ").append(ProfileService.prankIcon(data, id)), WIDTH)
		);
		List<Input> inputs = List.of(
			new Input("notas", new TextInput(WIDTH, Component.literal("Notas"), true, notes, notesMax, Optional.of(new TextInput.MultilineOptions(Optional.of(8), Optional.of(100))))),
			new Input("cumple", new TextInput(120, Component.literal("Cumpleaños (dd/mm)"), true, birthday, 5, Optional.empty())),
			new Input("compartir", new BooleanInput(Component.literal("Compartir ubicación"), stored.shareLocation, "si", "no"))
		);
		List<ActionButton> actions = List.of(
			custom("Marcar base", "base"),
			custom("Eliminar base", "base_borrar"),
			custom("Marcar portal", "portal"),
			custom("Eliminar portal", "portal_borrar"),
			custom("Cambiar nivel de pranks", "nivel"),
			custom("Medallero", "medallero"),
			new ActionButton(new CommonButtonData(Component.literal("Hecho"), 180), Optional.of(new CustomAll(ProfileService.CLICK_ID, Optional.empty()))),
			new ActionButton(new CommonButtonData(Component.literal("Cancelar"), 180), Optional.empty())
		);
		return new MultiActionDialog(common("Editando tu perfil", ChatFormatting.YELLOW, body, inputs), actions, Optional.empty(), 2);
	}

	public static Dialog levelPicker(MinecraftServer server, UUID id) {
		StarlightSavedData data = StarlightSavedData.get(server);
		String current = data.level(id);
		List<DialogBody> body = List.of(
			new PlainMessage(Component.literal("Nivel de Pranks: ").append(ProfileService.prankIcon(data, id)), WIDTH),
			line(ProfileService.lockSentence(data, id))
		);
		List<ActionButton> actions = new ArrayList<>();
		for (var entry : StarlightConfig.get().levels.entrySet()) {
			String levelId = entry.getKey();
			LevelEntry level = entry.getValue();
			String suffix = levelId.equals(current) ? " (actual)" : "";
			Component label = Component.literal((level.icon == null ? "" : level.icon) + " " + level.name + suffix)
				.withStyle(style -> style.withColor(StarlightConfig.color(level.color, 0xFFFFFF)));
			actions.add(command(label, "/perfil nivel " + levelId));
		}
		String plus = data.pvpPlus(id) ? "Quitar +" : "Activar +";
		if (PrankLevels.SIN_PRANKS.equals(current)) {
			plus = "Sin pranks no lleva +";
		}
		actions.add(command(Component.literal(plus), "/perfil pvp"));
		actions.add(command(Component.literal("Volver"), "/perfil"));
		return new MultiActionDialog(common("Cambiar nivel de pranks", ChatFormatting.YELLOW, body, List.of()), actions, Optional.empty(), 1);
	}

	public static Dialog medallero(MinecraftServer server, UUID id) {
		StarlightSavedData data = StarlightSavedData.get(server);
		StoredPlayer stored = data.players().get(id);
		long now = System.currentTimeMillis();
		int max = StarlightConfig.get().maxVisibleMedals();
		List<MedalGrant> visible = MedalDisplay.visible(stored, now);
		String name = stored != null && stored.name != null && !stored.name.isBlank() ? stored.name : "";
		ServerPlayer online = server.getPlayerList().getPlayer(id);
		GameProfile profile = online != null ? online.getGameProfile() : new GameProfile(id, name);
		List<DialogBody> body = new ArrayList<>();
		body.add(new PlainMessage(ChatDecoration.decorateName(profile, NamePlate.line(server, id, name)), WIDTH));
		body.add(line("Visibles: " + visible.size() + "/" + max));
		body.add(line("Clic en una medalla para mostrarla u ocultarla"));
		List<ActionButton> actions = new ArrayList<>();
		for (MedalGrant grant : MedalDisplay.dialogOrder(stored, now)) {
			MedalEntry medal = StarlightConfig.get().medal(grant.id());
			String medalName = medal == null || medal.name == null || medal.name.isBlank() ? grant.id() : medal.name;
			String icon = medal == null || medal.icon == null ? "" : medal.icon;
			int position = -1;
			for (int index = 0; index < visible.size(); index++) {
				if (visible.get(index).id().equals(grant.id())) {
					position = index;
					break;
				}
			}
			boolean shown = position >= 0;
			String mark = shown ? (position + 1) + ". ✔ " : "✖ ";
			Component label = Component.literal(mark + icon + " " + medalName).withStyle(style -> {
				if (shown) {
					return style.withColor(StarlightConfig.color(medal == null ? null : medal.color, 0xFFFFFF));
				}
				return style.withColor(ChatFormatting.GRAY);
			});
			String lore = medal == null || medal.description == null ? medalName : medal.description;
			actions.add(button(label, "/perfil medalla alternar " + grant.id(), 200, Component.literal(lore)));
			boolean canUp = shown && position > 0;
			boolean canDown = shown && position < visible.size() - 1;
			actions.add(button(arrow("▲", canUp), "/perfil medalla subir " + grant.id(), 40, null));
			actions.add(button(arrow("▼", canDown), "/perfil medalla bajar " + grant.id(), 40, null));
		}
		actions.add(button(Component.literal("Ocultar todas"), "/perfil ocultar-todas", 140, null));
		actions.add(button(Component.literal("Mostrar todas"), "/perfil mostrar-todas", 140, null));
		actions.add(button(Component.literal("Listo"), "/perfil", 100, null));
		return new MultiActionDialog(common("Medallero", ChatFormatting.YELLOW, body, List.of()), actions, Optional.empty(), 3);
	}

	public static Dialog view(String name, List<Component> lines) {
		List<DialogBody> body = new ArrayList<>();
		for (Component line : lines) {
			if ("Perfil de ".concat(name).equals(line.getString()) || line.getString().startsWith("Perfil de ")) {
				continue;
			}
			body.add(new PlainMessage(line, WIDTH));
		}
		if (body.isEmpty()) {
			body.add(line("-"));
		}
		ActionButton close = new ActionButton(new CommonButtonData(Component.literal("Cerrar"), 150), Optional.empty());
		CommonDialogData common = common("Perfil de " + name, ChatFormatting.AQUA, body, List.of());
		return new NoticeDialog(common, close);
	}

	private static void show(ServerPlayer player, Dialog dialog, Runnable fallback) {
		try {
			player.openDialog(Holder.direct(dialog));
		} catch (RuntimeException error) {
			StarlightCore.LOGGER.warn("No se pudo abrir el diálogo de perfil", error);
			fallback.run();
		}
	}

	private static CommonDialogData common(String title, ChatFormatting color, List<DialogBody> body, List<Input> inputs) {
		return new CommonDialogData(
			Component.literal(title).withStyle(color),
			Optional.empty(),
			true,
			false,
			DialogAction.CLOSE,
			body,
			inputs
		);
	}

	private static PlainMessage line(String text) {
		return new PlainMessage(Component.literal(text), WIDTH);
	}

	private static Component arrow(String glyph, boolean active) {
		return Component.literal(glyph).withStyle(active ? ChatFormatting.WHITE : ChatFormatting.GRAY);
	}

	private static ActionButton button(Component label, String command, int width, Component tooltip) {
		return new ActionButton(
			new CommonButtonData(label, tooltip == null ? Optional.empty() : Optional.of(tooltip), width),
			Optional.of(new StaticAction(new ClickEvent.RunCommand(command)))
		);
	}

	private static ActionButton command(String label, String command) {
		return command(Component.literal(label), command);
	}

	private static ActionButton command(Component label, String command) {
		return new ActionButton(
			new CommonButtonData(label, 220),
			Optional.of(new StaticAction(new ClickEvent.RunCommand(command)))
		);
	}

	private static ActionButton custom(String label, String action) {
		CompoundTag extra = new CompoundTag();
		extra.putString("accion", action);
		return new ActionButton(
			new CommonButtonData(Component.literal(label), 180),
			Optional.of(new CustomAll(ProfileService.CLICK_ID, Optional.of(extra)))
		);
	}
}
