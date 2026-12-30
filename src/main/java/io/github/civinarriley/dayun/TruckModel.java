package io.github.civinarriley.dayun;

import com.mojang.math.Axis;
import io.github.civinarriley.dayun.TruckRenderer.Mesh;

/** Five-axle high-roof day cab and a permanently coupled dry van. */
final class TruckModel {
    private static final int PAINT=0xf5f9ff, SNOW=0xffffff, SIDE=0xe8f1f8, EDGE=0xb9cbd9, TRIM=0x8195a8,
        FRAME=0x233043, RUBBER=0x121c27, CHROME=0xcad8e2, AMBER=0xffa32c, RED=0xe34637;
    private static final int[] BOTH={-1,1};

    static void cab(Mesh m,Truck t,float roll) {
        m.box(RUBBER,-.72,.49,-.59,.72,.81,3.32);
        for (int s:BOTH) {
            m.box(FRAME,s*.54,.63,-.62,s*.71,.93,3.24);
            m.box(TRIM,.72*s,.996,-.53,1.16*s,1.074,.51);
            m.box(RUBBER,.75*s,.13,-.56,1.13*s,.96,-.51);
        }
        Wheels.axle(m,0,roll,0,true);
        Wheels.axle(m,2.70,roll,t.steer(),false);
        m.box(FRAME,-.7,.85,-.5,.7,1.042,.55);
        m.box(0x415261,-.47,1.035,-.43,.47,1.13,.42);
        m.box(EDGE,-1.10,.986,1.5,1.10,1.15,3.39);
        m.box(PAINT,-1.12,1.12,1.5,1.12,3.18,1.64);
        m.box(PAINT,-1.115,1.06,3.28,1.115,2.012,3.443);
        m.box(FRAME,-1.132,1.995,3.33,1.132,2.074,3.47);
        // Raised sleeper roof and rain visor, stepped toward the windshield.
        m.box(EDGE,-1.139,3.083,1.48,1.139,3.207,3.49);
        m.box(PAINT,-1.129,3.209,1.50,1.129,3.383,3.43);
        m.box(PAINT,-1.096,3.376,1.55,1.096,3.49,3.21);
        m.box(SNOW,-1.052,3.489,1.60,1.052,3.565,2.97);
        m.box(SNOW,-.96,3.561,1.63,.96,3.615,2.74);
        m.box(FRAME,-1.144,3.036,3.364,1.144,3.108,3.531);
        m.box(PAINT,-1.146,3.106,3.399,1.146,3.181,3.528);
        for (int i:new int[]{-5,-1,0,1,5}) {
            m.lit=t.state(Truck.LIGHTS);
            m.box(AMBER,i*.19-.046,3.13,3.522,i*.19+.046,3.176,3.541);
            m.lit=false;
        }
        for (int s:BOTH) {
            // Door seams, glass surrounds, sill, handle and mirrors.
            m.box(EDGE,s*1.042,1.107,1.62,s*1.121,2.028,3.35);
            m.box(FRAME,s*1.04,1.986,1.794,s*1.137,2.061,3.385);
            m.box(FRAME,s*1.04,3.009,1.794,s*1.137,3.106,3.385);
            m.box(SIDE,s*1.117,1.166,1.707,s*1.144,2.015,3.29);
            m.box(PAINT,s*1.109,2.0,1.667,s*1.143,3.064,1.85);
            m.box(FRAME,s*1.035,2.012,3.33,s*1.136,3.07,3.46);
            m.box(EDGE,s*1.127,1.163,1.642,s*1.16,1.236,3.25);
            m.box(RUBBER,s*1.14,1.81,1.885,s*1.173,1.89,2.145);
            m.box(TRIM,s*1.17,1.873,1.91,s*1.179,1.894,2.113);
            for (double y:new double[]{2.154,2.957}) m.box(RUBBER,s*1.087,y,3.17,s*1.279,y+.041,3.232);
            m.box(FRAME,s*1.235,2.152,3.093,s*1.285,2.977,3.22);
            m.box(RUBBER,s*1.154,2.256,3.049,s*1.298,2.856,3.131);
            m.box(0x8db0c5,s*1.172,2.279,3.04,s*1.283,2.83,3.05);
            m.box(TRIM,s*1.172,2.402,3.035,s*1.287,2.423,3.05);
            m.box(PAINT,s*.70,.957,2.096,s*1.176,1.17,3.345);
            m.box(PAINT,s*.86,.65,3.226,s*1.157,1.103,3.40);
            m.box(TRIM,s*.8,.68,2.047,s*1.153,1.061,2.193);
            m.box(RUBBER,s*.72,.247,1.518,s*1.083,1.057,2.117);
            for (int j=0;j<3;j++) {
                m.box(EDGE,s*.862,.324+j*.243,1.563,s*1.171,.395+j*.243,2.106);
                m.box(0x55697d,s*1.03,.392+j*.243,1.579,s*1.154,.407+j*.243,2.063);
            }
            // Alloy tank with contrasting straps and a filler cap.
            m.box(TRIM,.69*s,.28,.547,s*1.102,1.011,1.503);
            m.box(0xabc0ce,.91*s,.346,.554,s*1.117,.91,1.497);
            m.box(0xd4e2eb,.94*s,.834,.557,s*1.125,.94,1.494);
            for (double z:new double[]{.711,1.274}) m.box(FRAME,s*.724,.268,z,s*1.137,1.024,z+.064);
            m.box(RUBBER,.924*s,1.01,1.058,1.082*s,1.046,1.204);
            m.box(AMBER,.934*s,1.044,1.059,1.075*s,1.062,1.20);
        }
        nose(m,t);
        Interior.seats(m); Interior.dashboard(m,t);
    }
    static void glass(Mesh m) {
        m.texture=1;
        m.quad(0x40728f,0,0,1,-1.048F,2.049F,3.399F,1.048F,2.049F,3.399F,1.048F,3.063F,3.399F,-1.048F,3.063F,3.399F);
        for (int s:BOTH) {
            float x=1.125F*s;
            m.quad(0x345f7a,s,0,0,x,2.036F,3.348F,x,2.036F,1.856F,x,3.055F,1.856F,x,3.055F,3.348F);
        }
    }
    private static void nose(Mesh m,Truck t) {
        m.box(PAINT,-1.12,.509,3.232,1.12,1.895,3.458);
        m.box(EDGE,-1.116,1.736,3.445,1.116,1.784,3.471);
        m.box(PAINT,-1.117,1.788,3.445,1.117,1.98,3.475);
        for (int i=0;i<5;i++) {
            double w=.61+i*.058, y=.553+i*.225;
            m.box(RUBBER,-w,y,3.457,w,y+.228,3.498);
            m.box(0x6e8094,-w+.03,y+.148,3.492,w-.03,y+.201,3.515);
            m.box(CHROME,-w+.031,y+.187,3.509,w-.031,y+.222,3.527);
        }
        m.box(0x202f40,-1.103,.106,3.17,1.103,.54,3.492);
        m.box(SNOW,-1.16,.43,3.197,1.16,.582,3.55);
        m.box(EDGE,-1.14,.107,3.177,1.14,.196,3.537);
        m.box(0x546576,-.319,.201,3.484,.319,.368,3.506);
        for (int s:BOTH) {
            m.box(PAINT,s*.676,.162,3.415,s*1.16,.486,3.543);
            m.box(FRAME,s*.852,.232,3.526,s*1.108,.397,3.548);
            m.box(FRAME,s*.816,.579,3.454,s*1.103,1.329,3.49);
            m.lit=t.state(Truck.LIGHTS);
            m.box(m.lit?0xfffbd8:0xd9edf4,s*.851,.814,3.488,s*1.075,1.226,3.504);
            m.box(m.lit?0xfffbe4:0xa4bdcb,s*.879,.251,3.54,s*1.068,.35,3.55);
            m.box(AMBER,s*.85,.64,3.482,s*1.078,.78,3.51);
            m.box(AMBER,s*1.116,1.413,3.29,s*1.136,1.475,3.43);
            m.lit=false;
            m.box(TRIM,s*.862,1.014,3.495,s*1.076,1.041,3.512);
            // Wiper arms sit outside the windscreen and below the driver's eye line.
            m.box(RUBBER,s*.933,2.103,3.45,s*.214,2.133,3.471);
            m.ps.pushPose();m.ps.translate(s*.708,2.02,3.448);
            m.ps.mulPose(Axis.ZP.rotationDegrees(s*54));
            m.box(FRAME,-.02,0,0,.02,.185,.032);m.ps.popPose();
        }
    }
    static void trailer(Mesh m,Truck t,float roll,float door) {
        m.box(FRAME,-.813,.676,-6.78,.813,.965,-.335);
        m.box(TRIM,-1.178,1.099,-7.004,1.178,1.237,-.035);
        m.box(0x846954,-1.123,1.225,-6.918,1.123,1.267,-.10);
        m.box(SIDE,-1.155,1.212,-.179,1.155,3.591,-.041);
        m.box(SNOW,-1.173,3.555,-6.999,1.173,3.643,-.034);
        for (int s:BOTH) {
            m.texture=3;
            m.box(PAINT,s*1.105,1.22,-6.951,s*1.156,3.582,-.065);
            m.texture=0;
            m.box(CHROME,s*1.147,3.565,-7.011,s*1.188,3.647,-.025);
            m.box(EDGE,s*1.151,1.208,-7.007,s*1.186,1.28,-.031);
            m.box(FRAME,s*1.061,1.013,-7.007,s*1.186,1.117,-.045);
            for (double z:new double[]{-6.987,-.148}) m.box(EDGE,s*1.07,1.227,z,s*1.185,3.587,z+.117);
            for (int i=1;i<12;i++) {
                double z=-.07-.573*i;
                m.box(0xd1dfe9,s*1.152,1.291,z,s*1.162,3.546,z+.015);
            }
            for (int i=0;i<26;i++) {
                double z=-6.91+.263*i;
                m.box(i%2==0?0xf2ede2:RED,1.18*s,1.043,z,1.194*s,1.107,z+.21);
            }
            for (double z:new double[]{-.24,-3.27,-6.81}) {
                m.lit=t.state(Truck.LIGHTS);
                m.box(AMBER,s*1.18,1.126,z,s*1.2,1.199,z+.125);m.lit=false;
            }
            for (double z:new double[]{-3.49,-2.31,-1.212}) m.box(FRAME,s*.82,.286,z,s*1.028,1.084,z+.088);
            for (double y:new double[]{.335,.646}) {
                m.box(CHROME,s*1.014,y,-3.514,s*1.103,y+.135,-1.04);
                m.box(TRIM,s*1.031,y,-3.516,s*1.111,y+.035,-1.055);
            }
            m.box(FRAME,s*.619,.938,-6.66,s*1.187,1.013,-3.538);
            m.box(RUBBER,s*.625,.116,-6.701,s*1.149,.956,-6.641);
            m.box(FRAME,s*.817,.23,-6.85,s*.922,1.096,-6.732);
        }
        for (double z:new double[]{-4.1,-5.1,-6.1}) Wheels.axle(m,z,roll,0,true);
        Tail.render(m,t,door);
    }
}
