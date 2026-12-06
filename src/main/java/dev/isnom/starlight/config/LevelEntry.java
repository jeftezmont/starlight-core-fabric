package dev.isnom.starlight.config;

public final class LevelEntry {
	public String name = "";
	public String icon = "☠";
	public String color = "#FFFFFF";
	public String description = "";

	public LevelEntry() {
	}

	public LevelEntry(String name, String icon, String color, String description) {
		this.name = name;
		this.icon = icon;
		this.color = color;
		this.description = description;
	}
}
