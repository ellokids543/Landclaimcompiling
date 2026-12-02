package com.terragen.core;

/** Plain generator settings (filled from config.yml by the plugin). */
public final class Settings {
    /** 0.5 = flatter, 1.5 = more dramatic. */
    public double heightScale = 1.0;
    /** Bigger = wider terrain features. */
    public double horizontalScale = 1.0;
    public boolean floatingIslands = true;
    public int islandBaseY = 150;
    public boolean caves = true;
    public double treeDensity = 1.0;
    public boolean decorations = true;
    public boolean ores = true;
}
