package dev.isnom.starlight.config;

public final class TabSettings {
	public Boolean showHealth = Boolean.TRUE;
	public Boolean forceHealth = Boolean.FALSE;

	public boolean showHealth() {
		return showHealth == null || showHealth;
	}

	public boolean forceHealth() {
		return forceHealth != null && forceHealth;
	}
}
