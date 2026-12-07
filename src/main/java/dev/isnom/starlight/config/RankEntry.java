package dev.isnom.starlight.config;

public final class RankEntry {
	public String label = "";
	public String color = "#FFFFFF";
	public Boolean bold = Boolean.TRUE;
	public String existingTeam = "";

	public RankEntry() {
	}

	public RankEntry(String label, String color, boolean bold, String existingTeam) {
		this.label = label;
		this.color = color;
		this.bold = bold;
		this.existingTeam = existingTeam == null ? "" : existingTeam;
	}

	public boolean bold() {
		return bold == null || bold;
	}

	public String existingTeam() {
		return existingTeam == null ? "" : existingTeam.trim();
	}
}
