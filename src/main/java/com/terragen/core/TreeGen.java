package com.terragen.core;

import java.util.Random;

/**
 * TerraGen's five custom tree species. Shapes only: every block goes through a
 * {@link Sink}, so this class has no Bukkit dependency and can be unit-tested.
 * (x, y, z) is always the first free block above the ground.
 * No tree reaches more than ~9 blocks horizontally from its trunk.
 */
public final class TreeGen {
    public enum Wood { OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK }

    public enum Species { TWISTED, PARASOL, WILLOW, SPIRE_PINE, BAOBAB }

    public static final int AXIS_Y = 0, AXIS_X = 1, AXIS_Z = 2;

    public interface Sink {
        void log(int x, int y, int z, Wood wood, int axis);

        void leaf(int x, int y, int z, Wood wood);
    }

    private TreeGen() {
    }

    public static void grow(Species s, Sink k, Random r, int x, int y, int z) {
        switch (s) {
            case TWISTED: twisted(k, r, x, y, z); break;
            case PARASOL: parasol(k, r, x, y, z); break;
            case WILLOW: willow(k, r, x, y, z); break;
            case SPIRE_PINE: spirePine(k, r, x, y, z); break;
            default: baobab(k, r, x, y, z); break;
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void blob(Sink k, Random r, Wood w, double cx, double cy, double cz,
                             double rx, double ry, double rz) {
        int x0 = (int) Math.floor(cx - rx - 1), x1 = (int) Math.ceil(cx + rx + 1);
        int y0 = (int) Math.floor(cy - ry - 1), y1 = (int) Math.ceil(cy + ry + 1);
        int z0 = (int) Math.floor(cz - rz - 1), z1 = (int) Math.ceil(cz + rz + 1);
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                for (int z = z0; z <= z1; z++) {
                    double dx = (x - cx) / rx, dy = (y - cy) / ry, dz = (z - cz) / rz;
                    double d = dx * dx + dy * dy + dz * dz;
                    if (d <= 1.0 + (r.nextDouble() - 0.5) * 0.4) k.leaf(x, y, z, w);
                }
    }

    private static void disc(Sink k, Random r, Wood w, int cx, int y, int cz, double rad, double skip) {
        int ir = (int) Math.ceil(rad);
        for (int dx = -ir; dx <= ir; dx++)
            for (int dz = -ir; dz <= ir; dz++) {
                double d2 = dx * dx + dz * dz;
                if (d2 > rad * rad + rad * 0.5) continue;
                if (skip > 0 && d2 > (rad - 1.2) * (rad - 1.2) && r.nextDouble() < skip) continue;
                k.leaf(cx + dx, y, cz + dz, w);
            }
    }

    private static int axisFor(double angle) {
        return Math.abs(Math.cos(angle)) >= Math.abs(Math.sin(angle)) ? AXIS_X : AXIS_Z;
    }

    // ------------------------------------------------------------------ species

    /** Gnarled, snaking trunk with arching side branches and a big rounded crown. */
    private static void twisted(Sink k, Random r, int x, int y, int z) {
        Wood w = r.nextInt(10) < 3 ? Wood.DARK_OAK : Wood.OAK;
        int h = 10 + r.nextInt(6);
        double lean = r.nextDouble() * Math.PI * 2;
        double phase = r.nextDouble() * Math.PI * 2;
        double leanAmt = 0.12 + r.nextDouble() * 0.10;
        double wob = 0.9 + r.nextDouble() * 0.5;
        int[] bx = new int[h], bz = new int[h];
        int px = x, pz = z;
        for (int i = 0; i < h; i++) {
            double ramp = Math.min(1.0, i / 4.0);
            double along = leanAmt * i;
            double side = Math.sin(i * 0.7 + phase) * wob * ramp;
            double fx = x + Math.cos(lean) * along - Math.sin(lean) * side;
            double fz = z + Math.sin(lean) * along + Math.cos(lean) * side;
            int nx = (int) Math.round(fx), nz = (int) Math.round(fz);
            if (nx != px && nz != pz) k.log(nx, y + i, pz, w, AXIS_Y);
            if (nx != px || nz != pz) k.log(px, y + i, pz, w, AXIS_Y);
            k.log(nx, y + i, nz, w, AXIS_Y);
            bx[i] = nx;
            bz[i] = nz;
            px = nx;
            pz = nz;
        }
        // surface roots
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs)
            if (r.nextInt(100) < 55) k.log(x + d[0], y, z + d[1], w, d[0] != 0 ? AXIS_X : AXIS_Z);
        // branches
        int nb = 2 + r.nextInt(3);
        for (int b = 0; b < nb; b++) {
            int by = (int) (h * (0.5 + r.nextDouble() * 0.35));
            double a = r.nextDouble() * Math.PI * 2;
            int len = 3 + r.nextInt(2);
            int sx = bx[by], sz = bz[by], sy = y + by;
            for (int s = 1; s <= len; s++) {
                int ex = sx + (int) Math.round(Math.cos(a) * s);
                int ez = sz + (int) Math.round(Math.sin(a) * s);
                int ey = sy + s / 2;
                k.log(ex, ey, ez, w, axisFor(a));
                if (s == len) blob(k, r, w, ex, ey + 1, ez, 2.6, 2.0, 2.6);
            }
        }
        blob(k, r, w, bx[h - 1], y + h, bz[h - 1], 4.0, 3.0, 4.0);
    }

    /** Tall bare jungle trunk crowned by a wide flat disc, like an umbrella. */
    private static void parasol(Sink k, Random r, int x, int y, int z) {
        Wood w = Wood.JUNGLE;
        int h = 11 + r.nextInt(6);
        for (int i = 0; i < h; i++) k.log(x, y + i, z, w, AXIS_Y);
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            k.log(x + d[0], y, z + d[1], w, d[0] != 0 ? AXIS_X : AXIS_Z);
            if (r.nextBoolean()) k.log(x + d[0], y + 1, z + d[1], w, AXIS_Y);
        }
        int top = y + h;
        for (int[] d : dirs)
            for (int s = 1; s <= 3; s++)
                k.log(x + d[0] * s, top - 1, z + d[1] * s, w, d[0] != 0 ? AXIS_X : AXIS_Z);
        int rad = 5 + r.nextInt(2);
        disc(k, r, w, x, top, z, rad, 0.25);
        disc(k, r, w, x, top + 1, z, rad - 2, 0.0);
        disc(k, r, w, x, top + 2, z, 1.2, 0.0);
        // drooping rim
        for (int dx = -rad; dx <= rad; dx++)
            for (int dz = -rad; dz <= rad; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= rad - 1 && d <= rad + 0.3 && r.nextInt(100) < 70) k.leaf(x + dx, top - 1, z + dz, w);
            }
    }

    /** Pale trunk with arching branches and long curtains of hanging leaves. */
    private static void willow(Sink k, Random r, int x, int y, int z) {
        Wood w = Wood.BIRCH;
        int h = 8 + r.nextInt(5);
        double lean = r.nextDouble() * Math.PI * 2;
        int[] bx = new int[h], bz = new int[h];
        for (int i = 0; i < h; i++) {
            bx[i] = x + (int) Math.round(Math.cos(lean) * 0.12 * i);
            bz[i] = z + (int) Math.round(Math.sin(lean) * 0.12 * i);
            k.log(bx[i], y + i, bz[i], w, AXIS_Y);
        }
        int tx = bx[h - 1], tz = bz[h - 1], ty = y + h;
        blob(k, r, w, tx, ty, tz, 3.2, 2.2, 3.2);
        hang(k, r, w, tx, ty, tz, 3.2, 2.2, 3.2);
        int nb = 3 + r.nextInt(2);
        for (int b = 0; b < nb; b++) {
            int by = (int) (h * (0.55 + r.nextDouble() * 0.25));
            double a = r.nextDouble() * Math.PI * 2;
            int sx = bx[by], sz = bz[by], sy = y + by;
            int len = 3;
            for (int s = 1; s <= len; s++) {
                int ex = sx + (int) Math.round(Math.cos(a) * s);
                int ez = sz + (int) Math.round(Math.sin(a) * s);
                int ey = sy + (s == 1 ? 0 : 1);
                k.log(ex, ey, ez, w, axisFor(a));
                if (s == len) {
                    blob(k, r, w, ex, ey + 1, ez, 2.6, 1.8, 2.6);
                    hang(k, r, w, ex, ey + 1, ez, 2.6, 1.8, 2.6);
                }
            }
        }
    }

    private static void hang(Sink k, Random r, Wood w, int cx, int cy, int cz, double rx, double ry, double rz) {
        int irx = (int) Math.ceil(rx), irz = (int) Math.ceil(rz);
        for (int dx = -irx; dx <= irx; dx++)
            for (int dz = -irz; dz <= irz; dz++) {
                double q = dx * dx / (rx * rx) + dz * dz / (rz * rz);
                if (q > 1 || q < 0.30 || r.nextDouble() > 0.55) continue;
                int low = cy - (int) Math.floor(ry * Math.sqrt(1 - q));
                int len = 2 + r.nextInt(5);
                for (int s = 1; s <= len; s++) k.leaf(cx + dx, low - s, cz + dz, w);
            }
    }

    /** Tall narrow spruce spire with a jagged alternating-radius cone. */
    private static void spirePine(Sink k, Random r, int x, int y, int z) {
        Wood w = Wood.SPRUCE;
        int h = 15 + r.nextInt(11);
        for (int i = 0; i < h; i++) k.log(x, y + i, z, w, AXIS_Y);
        int maxR = h >= 20 ? 4 : 3;
        int topY = y + h;
        for (int d = 0; d <= h - 5; d++) {
            int rad = Math.min(maxR, (int) Math.round(d * 0.30));
            if (d % 2 == 1 && rad < maxR) rad++;
            int ly = topY - d;
            for (int dx = -rad; dx <= rad; dx++)
                for (int dz = -rad; dz <= rad; dz++)
                    if (dx * dx + dz * dz <= rad * rad + rad * 0.5) k.leaf(x + dx, ly, z + dz, w);
        }
    }

    /** Fat tapering trunk that splays into flat acacia-style canopies. */
    private static void baobab(Sink k, Random r, int x, int y, int z) {
        Wood w = Wood.ACACIA;
        int h = 9 + r.nextInt(5);
        int t1 = (int) (h * 0.55), t2 = (int) (h * 0.85);
        for (int i = 0; i < t1; i++) {
            boolean taper = i >= t1 - 2;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    if (taper && dx != 0 && dz != 0) continue;
                    k.log(x + dx, y + i, z + dz, w, AXIS_Y);
                }
        }
        for (int i = t1; i < t2; i++)
            for (int dx = 0; dx <= 1; dx++)
                for (int dz = 0; dz <= 1; dz++) k.log(x + dx, y + i, z + dz, w, AXIS_Y);
        int topY = y + t2;
        k.log(x, topY, z, w, AXIS_Y);
        int arms = 4 + r.nextInt(2);
        for (int a = 0; a < arms; a++) {
            double ang = a * Math.PI * 2 / arms + (r.nextDouble() - 0.5) * 0.5;
            int len = 4;
            int ex = x, ey = topY, ez = z;
            for (int s = 1; s <= len; s++) {
                ex = x + (int) Math.round(Math.cos(ang) * s);
                ez = z + (int) Math.round(Math.sin(ang) * s);
                ey = topY + s / 2;
                k.log(ex, ey, ez, w, axisFor(ang));
            }
            disc(k, r, w, ex, ey + 1, ez, 3.0, 0.2);
            disc(k, r, w, ex, ey + 2, ez, 1.5, 0.0);
        }
    }
}
