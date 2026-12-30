package io.github.civinarriley.dayun;

import com.mojang.math.Axis;
import io.github.civinarriley.dayun.TruckRenderer.Mesh;

final class Tail {
    private static final int STEEL=0x8ba1b4, WHITE=0xf4f9ff, DARK=0x243446;
    static int segments(int slots) { return slots==0?0:slots<=40?1:slots<=81?2:slots<=121?3:4; }
    static void render(Mesh m,Truck t,float door) {
        int n=segments(t.load());
        m.box(DARK,-1.127,.51,-6.99,1.127,1.099,-6.79);
        m.box(STEEL,-1.149,.204,-6.992,1.149,.381,-6.758);
        m.box(0xd9e2ed,-1.156,.344,-7.011,1.156,.401,-6.759);
        m.box(0x192838,-.404,.652,-7.01,.404,.928,-6.96);
        m.box(0x657786,-.282,.697,-7.02,.282,.863,-7.01);
        for (int side:new int[]{-1,1}) {
            m.box(DARK,side*1.051,1.227,-7.006,side*1.159,3.61,-6.873);
            m.box(STEEL,side*1.106,1.188,-7.018,side*1.174,3.59,-6.931);
            m.box(0x192634,side*.502,.602,-7.017,side*1.095,.99,-6.961);
            m.lit=t.state(Truck.BRAKE) || t.state(Truck.LIGHTS);
            m.box(t.state(Truck.BRAKE)?0xff5340:0xc62b27,side*.868,.687,-7.032,side*1.048,.927,-7.013);
            m.lit=t.speed()<0;
            m.box(m.lit?0xfffdef:0xb1c4d2,side*.557,.687,-7.032,side*.663,.927,-7.013);
            m.lit=false;
            m.box(0xff9926,side*.696,.687,-7.032,side*.834,.927,-7.013);
            m.box(0xe24b39,side*.83,.254,-7.016,side*1.12,.341,-6.978);
            m.ps.pushPose();
            m.ps.translate(side*1.069,0,-6.934);
            // Hinge at the outside post. Both doors swing clear of the load.
            m.ps.mulPose(Axis.YP.rotationDegrees(-side*door*110));
            m.box(WHITE,0,1.256,-.049,-side*1.058,3.552,.014);
            m.box(STEEL,0,1.288,-.061,-side*1.054,1.342,-.049);
            m.box(STEEL,0,3.458,-.061,-side*1.054,3.512,-.049);
            m.box(0xb8cbd6,-side*1.024,1.31,-.063,-side*1.057,3.5,-.048);
            for (double x:new double[]{.262,.826}) {
                m.box(STEEL,-side*x,1.326,-.083,-side*(x+.055),3.494,-.052);
                m.box(0xd2dce1,-side*x,1.33,-.089,-side*(x+.017),3.489,-.078);
                for (double y:new double[]{1.347,2.243,3.35})
                    m.box(DARK,-side*(x-.019),y,-.098,-side*(x+.073),y+.076,-.068);
                m.box(DARK,-side*x,1.86,-.106,-side*(x+.217),1.921,-.078);
            }
            for (double y:new double[]{1.474,2.32,3.147}) m.box(STEEL,0,y,-.090,-side*.175,y+.09,-.049);
            m.box(0xb92d28,-side*.042,3.473,-.094,-side*.242,3.538,-.06);
            m.ps.popPose();
        }
        m.box(DARK,-1.198,1.348,-7.036,-1.069,2.108,-6.916);
        for (int i=0;i<4;i++) {
            m.lit=i<n;
            m.box(m.lit?0xffb429:0x4c5863,-1.18,1.394+i*.171,-7.049,-1.081,1.511+i*.171,-7.025);
        }
        m.lit=false;
        if (door>0) for (int i=0;i<n;i++) {
            m.ps.pushPose(); m.ps.translate(i%2==0?-.519:.519,1.272+i/2*.852,-6.274);
            m.texture=4;
            m.box(0xbb8047,-.471,0,-.469,.471,.824,.469);
            m.texture=0;
            for (int side:new int[]{-1,1}) {
                m.box(0x815131,-.46,side==1?.71:.024,-.489,.46,side==1?.797:.099,-.466);
                m.box(0x714931,.326*side,.018,-.499,.408*side,.811,.474);
                m.box(0x815131,.039*side,.021,-.504,.112*side,.826,.48);
            }
            m.box(0xffe5b5,-.253,.388,-.493,-.039,.551,-.467);
            m.box(0x744b31,-.225,.449,-.498,-.065,.471,-.49);
            m.ps.popPose();
        }
    }
}
