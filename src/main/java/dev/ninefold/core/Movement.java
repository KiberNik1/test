package dev.ninefold.core;

public final class Movement {
    private Movement() {}

    /** Air control: accelerate only while the velocity along the wished direction is below the cap. Returns {vx, vz}. */
    public static double[] airAccelerate(double vx, double vz, double wishX, double wishZ, double cap, double accel) {
        double len = Math.hypot(wishX, wishZ);
        if (len < 1e-6) return new double[]{vx, vz};
        wishX /= len; wishZ /= len;
        double add = cap - (vx * wishX + vz * wishZ);
        if (add <= 0) return new double[]{vx, vz};
        double a = Math.min(add, accel);
        return new double[]{vx + wishX * a, vz + wishZ * a};
    }

    /** Impulse away from an explosion, scaled by proximity. Returns {x, y, z}. */
    public static double[] blastImpulse(double dx, double dy, double dz, double radius, double strength) {
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d >= radius) return new double[]{0, 0, 0};
        if (d < 1e-4) return new double[]{0, strength, 0};
        double s = strength * (1.0 - 0.5 * d / radius) / d;
        return new double[]{dx * s, dy * s, dz * s};
    }
}
