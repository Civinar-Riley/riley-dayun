package io.github.civinarriley.dayun;

import com.mojang.math.Axis;
import io.github.civinarriley.dayun.TruckRenderer.Mesh;
import static java.lang.Math.*;

final class Wheels {
    private static final int N=16;
    private static final float[] COS=new float[N+1], SIN=new float[N+1];
    static {
        for (int i=0;i<=N;i++) {
            COS[i]=(float)cos(i*PI*2/N); SIN[i]=(float)sin(i*PI*2/N);
        }
    }
    /** Cylinder about X. Outer and inner rings leave the contrasting rim exposed. */
    private static void drum(Mesh m,double depth,double radius,int edge,int end) {
        float a=(float)(depth*.5), r=(float)radius;
        for (int i=0;i<N;i++) {
            float y=r*COS[i], z=r*SIN[i], y2=r*COS[i+1], z2=r*SIN[i+1];
            float ny=.51F*(COS[i]+COS[i+1]),nz=.51F*(SIN[i]+SIN[i+1]);
            m.quad(edge,0,ny,nz,-a,y,z,-a,y2,z2,a,y2,z2,a,y,z);
            for (int sign:new int[]{-1,1}) {
                float x=a*sign;
                m.quad(end,sign,0,0,x,0,0,x,y,z,x,y2,z2,x,0,0);
            }
        }
    }
    static void axle(Mesh m,double z,float roll,float turn,boolean dual) {
        m.box(0x273341,-.96,.34,z-.12,.96,.59,z+.12);
        for (int sign:new int[]{-1,1}) {
            m.ps.pushPose();
            m.ps.translate(.945*sign,.48,z);
            m.ps.mulPose(Axis.YP.rotationDegrees(-turn*20));
            m.ps.mulPose(Axis.XP.rotation(roll));
            m.texture=2;
            drum(m,.355,.466,0x242f3b,0x17202d);
            if (dual) {
                m.ps.pushPose(); m.ps.translate(-sign*.36,0,0);
                drum(m,.31,.464,0x242c36,0x141c27); m.ps.popPose();
            }
            for (int i=0;i<16;i++) {
                m.ps.pushPose(); m.ps.mulPose(Axis.XP.rotationDegrees(i*22.5F));
                m.box(0x28333f,-.166,.452,-.062,.166,.48,.062);
                m.ps.popPose();
            }
            m.texture=0;
            drum(m,.367,.391,0x1d2736,0x263341);
            drum(m,.375,.334,0x111b27,0x101a27);
            drum(m,.39,.296,0x708597,0xd3e3ed);
            drum(m,.399,.241,0x657e93,0x758ba1);
            drum(m,.407,.195,0xcfdfeb,0xb6c9d6);
            drum(m,.43,.108,0x516779,0x435667);
            drum(m,.448,.071,0x899eb1,0xe5f3f8);
            for (int i=0;i<8;i++) {
                m.ps.pushPose(); m.ps.mulPose(Axis.XP.rotationDegrees(i*45F));
                m.box(0x222e3e,.197*sign,.204,-.037,.202*sign,.257,.037);
                m.box(0x394b5e,.205*sign,.12,-.017,.214*sign,.157,.017);
                m.ps.popPose();
            }
            m.ps.popPose();
        }
    }
}
