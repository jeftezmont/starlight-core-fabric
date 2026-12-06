package dev.isnom.starlight.config;

public final class MedalEntry {
	public String name = "";
	public String icon = "";
	public String color = "#FFFFFF";
	public boolean bold = false;
	public String description = "";

	public MedalEntry() {
	}

	public MedalEntry(String name, String icon, String color, boolean bold, String description) {
		this.name = name;
		this.icon = icon;
		this.color = color;
		this.bold = bold;
		this.description = description;
	}
}
