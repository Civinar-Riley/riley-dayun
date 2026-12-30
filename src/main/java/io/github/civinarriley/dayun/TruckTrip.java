package io.github.civinarriley.dayun;

import io.github.civinarriley.dayun.TruckTrigger.Action;
import net.minecraft.world.entity.player.Player;

/** One driver's stint. Only vanilla advancement progress persists after a dismount. */
final class TruckTrip {
    private static final double SHORT_TRIP=5, FULL_HAUL=200, REVERSE_LENGTH=11;
    private double driven, together, full, reversed;
    private boolean night;

    void driverLeft() {
        driven=together=full=reversed=0;
        night=false;
    }
    void guestLeft() { together=0; }
    void unloaded() { full=0; }
    void blocked() { reversed=0; }

    private static boolean crosses(double before,double delta,double target) {
        return before<target && before+delta>=target;
    }

    // Use only distance accepted by the road solver, never requested speed or rescue displacement.
    void moved(Player driver,Player guest,double signed,boolean loaded,boolean lights) {
        double distance=Math.abs(signed);
        if (crosses(driven,distance,SHORT_TRIP)) Action.DRIVE.fire(driver);
        driven+=distance;
        if (guest!=null && crosses(together,distance,SHORT_TRIP)) {
            Action.CREW.fire(driver);
            Action.CREW.fire(guest);
        }
        together=guest==null ? 0 : together+distance;
        if (loaded && crosses(full,distance,FULL_HAUL)) Action.HAUL.fire(driver);
        full=loaded ? full+distance : 0;
        if (!night && lights && driver.level().isNight()) {
            night=true;
            Action.NIGHT.fire(driver);
        }
        reversed=signed<0 ? reversed+distance : 0;
    }

    void parked(Player driver,boolean handbrake,double bend) {
        if (handbrake && reversed>=REVERSE_LENGTH && Math.abs(bend)<=5) Action.REVERSE.fire(driver);
        reversed=0;
    }
}
