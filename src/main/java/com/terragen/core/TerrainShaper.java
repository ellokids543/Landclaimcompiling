package com.terragen.core;

/**
 * All terrain maths, independent of Bukkit. Everything is a pure function of
 * (seed, world x, world z[, y]) so chunks always line up seamlessly.
 *
 * Five biomes each have their own height function; they are blended by smooth
 * weights so there are no hard seams, then the dominant biome picks surface blocks.
 */
public final class TerrainShaper {
    public static final int SEA_LEVEL = 62;

    /** Biome centres in the (a, b) climate plane, same order as {@link BiomeType}. */
    private static final double[][] CENTERS = {
            {-0.05, 0.10},   // VERDANT_HILLS
            {0.60, -0.35},   // SPIRE_PEAKS
            {-0.55, -0.55},  // TERRACE_MESA
            {0.45, 0.65},    // DUNE_SEA
            {-0.55, 0.60}    // GLOW_FEN
    };
    private static final double[] SIGMA = {0.55, 0.42, 0.40, 0.40, 0.40};
    private static final double CLIMATE_GAIN = 2.2;

    public static final class Column {
        /** Top of the natural ground (solid block). */
        public int height;
        public BiomeType biome;
        /** Floating island vertical extent, or -1 when this column has none. */
        public int islandBottom = -1, islandTop = -1;
        public final double[] weights = new double[5];
    }

    private final Settings cfg;
    private final Noise warpX, warpZ, bioA, bioB, hills, hillsDetail, spireRidge, spireSpike,
            mesaBase, mesaGorge, duneN, duneBase, fenN, isleMask, isleShape, isleDetail,
            caveA, caveB, caveC, caveMouth;

    private static Noise n(long seed, int k) {
        return new Noise(seed ^ (k * 0x9E3779B97F4A7C15L));
    }

    public TerrainShaper(long seed, Settings cfg) {
        this.cfg = cfg;
        warpX = n(seed, 1);
        warpZ = n(seed, 2);
        bioA = n(seed, 3);
        bioB = n(seed, 4);
        hills = n(seed, 5);
        hillsDetail = n(seed, 6);
        spireRidge = n(seed, 7);
        spireSpike = n(seed, 8);
        mesaBase = n(seed, 9);
        mesaGorge = n(seed, 10);
        duneN = n(seed, 11);
        duneBase = n(seed, 12);
        fenN = n(seed, 13);
        isleMask = n(seed, 14);
        isleShape = n(seed, 15);
        isleDetail = n(seed, 16);
        caveA = n(seed, 17);
        caveB = n(seed, 18);
        caveC = n(seed, 19);
        caveMouth = n(seed, 20);
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    public void sample(int wx, int wz, Column c) {
        double sx = wx / cfg.horizontalScale, sz = wz / cfg.horizontalScale;

        // Domain warp: bends every feature so nothing lines up on a grid.
        double x = sx + warpX.fbm2(sx / 260.0, sz / 260.0, 2) * 45;
        double z = sz + warpZ.fbm2(sx / 260.0 + 91.7, sz / 260.0 - 33.1, 2) * 45;

        // Climate -> biome weights.
        double a = clamp(bioA.fbm2(x / 900.0, z / 900.0, 3) * CLIMATE_GAIN, -1.2, 1.2);
        double b = clamp(bioB.fbm2(x / 900.0 + 500, z / 900.0 - 250, 3) * CLIMATE_GAIN, -1.2, 1.2);
        double sum = 0;
        for (int i = 0; i < 5; i++) {
            double da = a - CENTERS[i][0], db = b - CENTERS[i][1];
            double w = Math.exp(-(da * da + db * db) / (2 * SIGMA[i] * SIGMA[i]));
            c.weights[i] = w;
            sum += w;
        }
        int best = 0;
        for (int i = 0; i < 5; i++) {
            c.weights[i] /= sum;
            if (c.weights[i] > c.weights[best]) best = i;
        }
        c.biome = BiomeType.values()[best];

        double h = 0;
        for (int i = 0; i < 5; i++) {
            double w = c.weights[i];
            if (w < 0.003) continue;
            h += w * heightFor(i, x, z);
        }
        h = SEA_LEVEL + (h - SEA_LEVEL) * cfg.heightScale;
        c.height = (int) clamp(Math.round(h), 4, 245);

        c.islandBottom = -1;
        c.islandTop = -1;
        if (cfg.floatingIslands) {
            double m = isleMask.noise2(sx / 230.0 + 300, sz / 230.0);
            double thr = 0.50;
            if (m > thr) {
                double t = clamp((m - thr) / 0.30, 0, 1);
                double top = cfg.islandBaseY + isleShape.fbm2(sx / 45.0, sz / 45.0, 2) * 8 + t * 6;
                double thick = 3 + Math.pow(t, 0.8) * 30 + isleDetail.noise2(sx / 12.0, sz / 12.0) * 3;
                int tp = (int) top, bt = (int) (top - thick);
                if (bt > c.height + 4 && tp < 250) {
                    c.islandTop = tp;
                    c.islandBottom = bt;
                }
            }
        }
    }

    public BiomeType biomeAt(int wx, int wz) {
        Column c = new Column();
        sample(wx, wz, c);
        return c.biome;
    }

    private double heightFor(int biome, double x, double z) {
        switch (biome) {
            case 0: return verdant(x, z);
            case 1: return spire(x, z);
            case 2: return mesa(x, z);
            case 3: return dunes(x, z);
            default: return fen(x, z);
        }
    }

    /** Big smooth rolling hills. */
    private double verdant(double x, double z) {
        return 71 + hills.fbm2(x / 150.0, z / 150.0, 3) * 24 + hillsDetail.fbm2(x / 40.0, z / 40.0, 2) * 3.5;
    }

    /** Sharp ridge lines with needle-like spires on top. */
    private double spire(double x, double z) {
        double r = 1 - Math.abs(spireRidge.fbm2(x / 130.0, z / 130.0, 3));
        r = r * r * r;
        double s = spireSpike.fbm2(x / 34.0, z / 34.0, 2);
        s = Math.min(1, Math.max(0, s - 0.10) / 0.55);
        return 76 + r * 72 + Math.pow(s, 1.4) * 62;
    }

    /** Stepped plateaus cut by narrow gorges. */
    private double mesa(double x, double z) {
        double h0 = 72 + mesaBase.fbm2(x / 200.0, z / 200.0, 3) * 42;
        double step = 7;
        double q = Math.floor(h0 / step);
        double f = h0 / step - q;
        double t = smooth(clamp((f - 0.7) / 0.3, 0, 1));
        double h = (q + t) * step;
        double g = Math.abs(mesaGorge.fbm2(x / 170.0 + 40, z / 170.0, 2));
        double gorge = g < 0.07 ? smooth(1 - g / 0.07) : 0;
        return h - gorge * 32;
    }

    /** Long sharp-crested dunes lying at an angle. */
    private double dunes(double x, double z) {
        double u = x * 0.6 + z * 0.8, v = -x * 0.8 + z * 0.6;
        double crest = 1 - Math.abs(duneN.noise2(u / 48.0, v / 150.0));
        crest = crest * crest;
        return 66 + duneBase.fbm2(x / 260.0, z / 260.0, 2) * 12 + crest * 15;
    }

    /** Low, wet, pocked with pools. */
    private double fen(double x, double z) {
        return 60.5 + fenN.fbm2(x / 75.0, z / 75.0, 3) * 8;
    }

    /**
     * True when (x, y, z) is carved out by a cave.
     * Spaghetti tunnels everywhere underground plus big caverns below y=52.
     */
    public boolean isCave(int x, int y, int z, int surface) {
        if (!cfg.caves || y < 5) return false;
        int ceiling = surface - 4;
        if (surface > SEA_LEVEL + 1 && caveMouth.noise2(x / 60.0, z / 60.0) > 0.45) ceiling = surface;
        if (y > ceiling) return false;
        double a = caveA.noise3(x / 38.0, y / 26.0, z / 38.0);
        double b = caveB.noise3(x / 38.0 + 211, y / 26.0, z / 38.0 - 97);
        if (a * a + b * b < 0.006) return true;
        if (y < 52) {
            double cc = caveC.noise3(x / 80.0, y / 36.0, z / 80.0);
            if (cc > 0.55) return true;
        }
        return false;
    }
}
