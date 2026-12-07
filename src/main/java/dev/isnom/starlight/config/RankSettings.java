package dev.isnom.starlight.config;

import java.util.LinkedHashMap;
import java.util.Map;

public final class RankSettings {
	public Boolean useTeams = Boolean.TRUE;
	public String teamColor = "";
	public Integer opLevel = 2;
	public String defaultRank = "miembro";
	public String opRank = "admin";
	public Map<String, RankEntry> entries = new LinkedHashMap<>();

	public boolean useTeams() {
		return useTeams == null || useTeams;
	}

	public int opLevel() {
		if (opLevel == null) {
			return 2;
		}
		return Math.max(0, Math.min(4, opLevel));
	}

	public String defaultRank() {
		return defaultRank == null || defaultRank.isBlank() ? "miembro" : defaultRank;
	}

	public String opRank() {
		return opRank == null || opRank.isBlank() ? "admin" : opRank;
	}

	public String teamColor() {
		return teamColor == null ? "" : teamColor.trim();
	}

	public static RankSettings createDefault() {
		RankSettings ranks = new RankSettings();
		ranks.entries = new LinkedHashMap<>();
		ranks.entries.put("admin", new RankEntry("[Admin]", "#AA0000", true, ""));
		ranks.entries.put("mod", new RankEntry("[MOD]", "#00AA00", true, ""));
		ranks.entries.put("miembro", new RankEntry("[Miembro]", "#55FF55", true, ""));
		ranks.entries.put("invitado", new RankEntry("[Invitado+]", "#FFFF55", true, ""));
		return ranks;
	}
}
