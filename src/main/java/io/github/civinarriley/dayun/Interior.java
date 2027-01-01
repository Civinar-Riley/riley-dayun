package io.github.civinarriley.dayun;

import com.mojang.math.Axis;
import io.github.civinarriley.dayun.TruckRenderer.Mesh;

final class Interior {
    private static final int PAD=0x354354, BLACK=0x14202b, STEEL=0x879cae, TEAL=0x57deb9;
    static void seats(Mesh m) {
        for (int side:new int[]{-1,1}) {
            double x=side*.56;
            m.box(BLACK,x-.29,1.02,2.12,x+.29,1.32,2.72);
            m.box(PAD,x-.34,1.26,2.12,x+.34,1.43,2.78);
            m.box(PAD,x-.35,1.4,2.04,x+.35,2.23,2.21);
            m.box(0x495971,x-.25,1.5,2.18,x+.25,2.12,2.24);
            m.box(BLACK,x-.16,2.18,2.08,x+.16,2.41,2.14);
            m.box(PAD,x-.25,2.30,2.02,x+.25,2.54,2.21);
            m.box(0xb6422f,x-side*.35,1.36,2.45,x-side*.42,1.48,2.55);
        }
        m.box(0x26394a,-.18,1.04,2.15,.18,1.51,2.91);
        m.box(BLACK,-.07,1.5,2.7,.07,1.7,2.79);
        m.box(STEEL,-.09,1.68,2.66,.09,1.78,2.78);
        m.box(PAD,-1.08,2.98,1.69,1.08,3.15,2.19);
    }
    static void dashboard(Mesh m,Truck t) {
        m.box(0x202e40,-1.08,1.4,3.05,1.08,2.003,3.41);
        m.box(0x44566a,-1.06,1.94,2.98,1.06,2.058,3.40);
        m.box(BLACK,-1.04,1.78,3.013,1.04,1.91,3.05);
        for (double x:new double[]{-.94,-.48,.12,.94}) {
            m.box(STEEL,x-.047,1.86,2.974,x+.047,1.995,3.012);
            for (int i=0;i<3;i++) m.box(BLACK,x-.042,1.88+i*.038,2.97,x+.042,1.898+i*.038,2.985);
        }
        m.box(BLACK,-.28,1.79,2.924,.025,2.014,3.05);
        m.box(0x1e3742,-.26,1.816,2.92,.006,1.998,2.93);
        m.lit=true;
        for (int j=0;j<5;j++) m.box(j==3?0xffb556:TEAL,-.225+j*.043,1.84,2.915,-.20+j*.043,1.86+.018*(j%3),2.923);
        m.lit=false;
        m.box(BLACK,.253,1.94,3.044,.867,2.199,3.294);
        m.box(0x27394c,.267,2.18,3.01,.853,2.217,3.265);
        for (int side:new int[]{-1,1}) {
            double x=.56+.146*side;
            double f=side==1?Math.min(1,Math.abs(t.speed())/Drive.MAX_FORWARD):Math.min(1,t.range()/3200.0);
            m.ps.pushPose();m.ps.translate(x,2.089,3.035);
            m.lit=true;
            for (int j=0;j<=10;j++) {
                m.ps.pushPose(); m.ps.mulPose(Axis.ZP.rotationDegrees(j*22-110));
                m.box(j>8?0xff8b62:0xb5e7ff,-.006,.073,-.004,.006,.092,.009);m.ps.popPose();
            }
            m.ps.mulPose(Axis.ZP.rotationDegrees(-110+(float)f*220));
            m.box(0xff733f,-.005,-.016,-.009,.005,.071,.004);
            m.lit=false;m.ps.popPose();
        }
        m.box(BLACK,.52,1.75,2.88,.60,2,3.17);
        m.ps.pushPose(); m.ps.translate(.56,1.98,2.923);
        m.ps.mulPose(Axis.XP.rotationDegrees(32));
        m.ps.mulPose(Axis.ZP.rotationDegrees(122*t.steer()));
        for (int i=0;i<16;i++) {
            m.ps.pushPose();m.ps.mulPose(Axis.ZP.rotationDegrees(22.5F*i));
            m.box(BLACK,-.049,.181,-.022,.049,.222,.022);
            if (i==0) m.box(0xffb83d,-.015,.185,-.024,.015,.221,.023);
            m.ps.popPose();
        }
        m.box(PAD,-.188,-.033,-.015,.188,.035,.018);
        m.box(PAD,-.024,-.197,-.013,.024,0,.02);
        m.box(BLACK,-.084,-.057,-.033,.084,.056,.023);
        m.box(STEEL,-.04,-.009,-.035,.04,.003,-.029);
        m.ps.popPose();
    }
}
