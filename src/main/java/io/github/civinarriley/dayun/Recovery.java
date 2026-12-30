package io.github.civinarriley.dayun;

import net.minecraft.world.entity.player.Player;
import java.util.ArrayList;
import java.util.Comparator;
import static java.lang.Math.*;

/** Resolve a fold in place first. Every intermediate pose must fit the world. */
final class Recovery {
    private record Offset(int dx,int dz) { int square() { return dx*dx+dz*dz; } }
    static void attempt(Truck t,Player p) {
        if (!t.freight.ready(p)) return;
        if (t.recoveryDelay>0) { t.hint(p,"cooldown"); return; }
        Road.Body from=t.body();
        var pose=from.pose();
        var choices=new ArrayList<Offset>();
        for (int dx=-4;dx<=4;dx++) for (int dz=-4;dz<=4;dz++) {
            Offset o=new Offset(dx,dz);
            if (o.square()<=16 && (o.square()!=0 || abs(pose.bend())>.05)) choices.add(o);
        }
        choices.sort(Comparator.comparingInt(Offset::square));
        Road road=new Road(t.level(),t,t.position(),true);
        Road.Obstacle failure=Road.Obstacle.GROUND;
        for (Offset offset:choices) {
            int n=max(1,(int)ceil((sqrt(offset.square())+abs(toRadians(pose.bend()))*7.1)/.13));
            Road.Body at=from;
            for (int i=1;i<=n;i++) {
                double f=(double)i/n;
                var next=new Drive.Pose(pose.x()+offset.dx*f,pose.z()+offset.dz*f,pose.yaw(),pose.trailer()+pose.bend()*f);
                at=road.fit(next,at,false);
                if (at==null || abs(at.y()-from.y())>2) {
                    if (road.problem!=Road.Obstacle.CLEAR) failure=road.problem;
                    at=null;
                    break;
                }
            }
            if (at==null) continue;
            t.position(at);
            t.drive.stop(0);
            t.recoveryDelay=600;
            t.hint(p,"rescued");
            return;
        }
        p.displayClientMessage(TruckItem.message(failure),true);
    }
}
