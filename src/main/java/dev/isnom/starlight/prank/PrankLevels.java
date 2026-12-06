package dev.isnom.starlight.prank;

import java.util.List;

public final class PrankLevels {
	public static final String SIN_PRANKS = "sin_pranks";
	public static final String BASICAS = "basicas";
	public static final String INTERMEDIAS = "intermedias";
	public static final String ELITE = "elite";
	public static final String EXTREMAS = "extremas";

	public static final List<String> ORDER = List.of(SIN_PRANKS, BASICAS, INTERMEDIAS, ELITE, EXTREMAS);

	private PrankLevels() {
	}
}
