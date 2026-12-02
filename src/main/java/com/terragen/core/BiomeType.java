package com.terragen.core;

/** TerraGen's custom biomes. Order matters: it indexes TerrainShaper's biome centres. */
public enum BiomeType {
    VERDANT_HILLS("Verdant Hills"),
    SPIRE_PEAKS("Spire Peaks"),
    TERRACE_MESA("Terrace Mesa"),
    DUNE_SEA("Dune Sea"),
    GLOW_FEN("Glow Fen");

    private final String display;

    BiomeType(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
