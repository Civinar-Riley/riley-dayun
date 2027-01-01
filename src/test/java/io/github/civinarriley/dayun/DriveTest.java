package io.github.civinarriley.dayun;

import static io.github.civinarriley.dayun.Drive.*;
import static java.lang.Math.*;

public final class DriveTest {
    static void check(boolean ok, String name) { if (!ok) throw new AssertionError(name); }
    static void near(double value, double expected, double tolerance) {
        check(abs(value - expected) < tolerance, value + " != " + expected);
    }
    static double tick(Drive d, int keys, int slots) { return d.tick(keys, slots, 0, 0, true, false); }
    static void measure(int slots, int brake) {
        Drive d = new Drive();
        int ticks = 0;
        while (d.speed < 17.9999 && ticks < 200) { tick(d, FORWARD, slots); ticks++; }
        near(d.speed, 18, 0.00001);
        near(ticks, slots == 0 ? 90 : 113, 0.1);
        double distance = 0;
        for (int i = 0; i < 80; i++) distance += tick(d, brake, slots);
        near(distance, (slots == 0 ? 10.125 : 12.65625) * (brake == PARK ? 0.7 : 1), 0.01);
        check(d.speed == 0, "no gear change under braking");
        if (brake == REVERSE) {
            tick(d, 0, slots);
            check(tick(d, REVERSE, slots) < 0, "new reverse press");
            for (int i = 0; i < 40; i++) tick(d, REVERSE, slots);
            near(d.speed, -5, 0.00001);
            for (int i = 0; i < 30; i++) tick(d, FORWARD, slots);
            check(d.speed == 0, "reverse to forward latch");
        }
        System.out.printf("slots=%d brake=%d acceleration=%.2fs stop=%.4fm%n", slots, brake, ticks / 20.0, distance);
    }
    public static void main(String[] args) {
        for (int slots : new int[]{0, 162}) for (int brake : new int[]{REVERSE, PARK}) measure(slots, brake);
        Drive d = new Drive();
        d.tick(FORWARD, 0, 0, 0, true, true);
        check(tick(d, FORWARD, 0) == 0 && d.parked, "loading lock");
        tick(d, 0, 0);
        check(tick(d, FORWARD, 0) > 0, "release after loading");
        for (int slots : new int[]{0,162}) for (int direction : new int[]{FORWARD,REVERSE}) {
            d=new Drive();
            for (int i=0;i<200;i++) d.tick(direction,slots,0,direction==FORWARD?1:-1,true,false);
            near(d.speed,direction==FORWARD?14.4:-4,0.00001);
        }
        Pose p = new Pose(0,0,0,0);
        for (int i = 0; i < 2200; i++) p = p.advance(0.05, 1);
        double radius = hypot(p.xAt(-DRAWBAR, 0, true) + RADIUS, p.zAt(-DRAWBAR, 0, true));
        near(radius, sqrt(RADIUS * RADIUS - DRAWBAR * DRAWBAR), 0.002);
        System.out.printf("steady circle r=%.3f rear=%.3f bend=%.2f%n", RADIUS, radius, p.bend());
        for (int key : new int[]{LEFT, RIGHT}) {
            d = new Drive();
            p = new Pose(0, 0, 0, 0);
            for (int i=0; i<72; i++) {
                double step = d.tick(REVERSE | key, 0, p.bend(), 0, true, false);
                p = p.advance(step, d.steer);
                check(abs(p.bend()) < 32, "reverse control");
            }
            check(p.xAt(-7.05, 0, true) * (key == LEFT ? 1 : -1) > 2, "rear direction");
            for (int i=0; i<100; i++) p = p.advance(d.tick(REVERSE, 0, p.bend(), 0, true, false), d.steer);
            near(p.bend(), 0, 0.1);
        }
        System.out.println("DriveTest PASS");
    }
}
