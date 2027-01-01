package io.github.civinarriley.dayun;

import static java.lang.Math.*;

/** Server simulation. Angles use Minecraft yaw in degrees, distances are horizontal blocks. */
public final class Drive {
    public static final int FORWARD = 1, REVERSE = 2, LEFT = 4, RIGHT = 8, PARK = 16, HORN = 32,
        LIGHT = 64, MANUAL = 128;
    public static final double DRAWBAR = 5.1, LIMIT = 50, RADIUS = 7.5;
    public static final double MAX_FORWARD = 18, MAX_REVERSE = 5;
    private static final int PEDALS = FORWARD | REVERSE;
    private int latch;
    public double speed, steer;
    public boolean parked = true, braking, powered;

    public static double wrap(double angle) {
        angle %= 360;
        return angle < -180 ? angle + 360 : angle >= 180 ? angle - 360 : angle;
    }

    public static double approach(double a, double b, double delta) {
        return a + clamp(b - a, -delta, delta);
    }

    public void stop(int keys) {
        speed = 0;
        powered = false;
        parked = true;
        latch |= keys & PEDALS;
    }

    /** Returns signed distance requested for this tick. Pay for accepted movement only. */
    public double tick(int keys, int slots, double bend, double slope, boolean fuel, boolean locked) {
        latch &= keys;
        int pedals = keys & PEDALS;
        boolean hand = locked || (keys & PARK) != 0;
        int direction = pedals == FORWARD ? 1 : pedals == REVERSE ? -1 : 0;
        boolean opposed = speed * direction < 0;
        braking = hand || opposed || pedals == PEDALS;
        if (braking) latch |= pedals;
        double load = 1 - 0.2 * clamp(slots, 0, 162) / 162.0;
        powered = !braking && direction != 0 && (latch & pedals) == 0 && fuel;
        double old = speed;
        if (braking) {
            speed = approach(speed, 0, 0.8 * load / (hand ? 0.7 : 1));
        } else if (powered) {
            parked = false;
            double maximum = direction > 0 ? MAX_FORWARD : MAX_REVERSE;
            if (direction < 0 && abs(bend) > 35) maximum *= max(0.2, (LIMIT - abs(bend)) / 15);
            if (slope * direction > 0.04) maximum *= 0.8;
            speed = approach(speed, maximum * direction, load * (abs(speed) > maximum ? 0.3 : 0.2));
        } else {
            speed = approach(speed, 0, 0.045);
        }
        if (abs(speed) < 1e-7) speed = 0;
        if (speed == 0 && hand) parked = true;
        int turn = ((keys & RIGHT) != 0 ? 1 : 0) - ((keys & LEFT) != 0 ? 1 : 0);
        double target = turn * (1 - clamp((abs(speed) - 4) / (MAX_FORWARD - 4), 0, 1) * 0.5);
        if (speed < 0 && (keys & MANUAL) == 0) {
            // Control the articulation angle instead of the tractor heading in reverse.
            double curve = sin(toRadians(bend)) / DRAWBAR + 0.48 * toRadians(bend - turn * 27);
            target = clamp(curve * RADIUS, -1, 1);
        }
        steer = approach(steer, target, 0.14);
        return (old + speed) / 40;
    }

    public record Pose(double x, double z, double yaw, double trailer) {
        public double bend() { return wrap(yaw - trailer); }
        public double xAt(double forward, double left, boolean rear) {
            double r = toRadians(rear ? trailer : yaw);
            return x - sin(r) * forward + cos(r) * left;
        }
        public double zAt(double forward, double left, boolean rear) {
            double r = toRadians(rear ? trailer : yaw);
            return z + cos(r) * forward + sin(r) * left;
        }

        /** Midpoint integration keeps the trailer attached to the drive axle across the ±180° seam. */
        public Pose advance(double distance, double steering) {
            double heading = toRadians(yaw);
            double angle = toRadians(bend());
            double curve = steering / RADIUS;
            double half = angle + 0.5 * distance * (curve - sin(angle) / DRAWBAR);
            double dy = distance * curve;
            double dt = distance * sin(half) / DRAWBAR;
            return new Pose(x - sin(heading + dy * 0.5) * distance, z + cos(heading + dy * 0.5) * distance,
                wrap(yaw + toDegrees(dy)), wrap(trailer + toDegrees(dt)));
        }
    }
}
