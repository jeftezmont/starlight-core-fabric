package dev.isnom.starlight.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.isnom.starlight.prank.PrankLevels;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class StoredPlayer {
	public static final Codec<StoredPlayer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.STRING.optionalFieldOf("name", "").forGetter(player -> player.name),
		Codec.STRING.optionalFieldOf("level", PrankLevels.SIN_PRANKS).forGetter(player -> player.level),
		Codec.STRING.optionalFieldOf("logical_team", "").forGetter(player -> player.logicalTeam == null ? "" : player.logicalTeam),
		MedalGrant.CODEC.listOf().optionalFieldOf("medals", List.of()).forGetter(player -> player.medals),
		Codec.BOOL.optionalFieldOf("pvp_plus", false).forGetter(player -> player.pvpPlus),
		Codec.LONG.optionalFieldOf("level_changed_at", 0L).forGetter(player -> player.levelChangedAt)
	).apply(instance, StoredPlayer::new));

	public String name;
	public String level;
	public String logicalTeam;
	public final List<MedalGrant> medals;
	public boolean pvpPlus;
	public long levelChangedAt;

	public StoredPlayer() {
		this("", PrankLevels.SIN_PRANKS, "", List.of(), false, 0L);
	}

	public StoredPlayer(String name, String level, String logicalTeam, List<MedalGrant> medals, boolean pvpPlus, long levelChangedAt) {
		this.name = name == null ? "" : name;
		this.level = level == null || level.isBlank() ? PrankLevels.SIN_PRANKS : level;
		this.logicalTeam = logicalTeam == null || logicalTeam.isBlank() ? null : logicalTeam;
		this.medals = new ArrayList<>(medals == null ? List.of() : medals);
		this.pvpPlus = pvpPlus && !PrankLevels.SIN_PRANKS.equals(this.level);
		this.levelChangedAt = Math.max(0L, levelChangedAt);
	}

	public Optional<MedalGrant> medal(String id) {
		for (MedalGrant medal : medals) {
			if (medal.id().equals(id)) {
				return Optional.of(medal);
			}
		}
		return Optional.empty();
	}
}
