package io.github.civinarriley.dayun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Coordinates are in blocks, +X left and +Z forward, with the origin at the drive axle. */
final class TruckRenderer extends EntityRenderer<Truck> {
    static final ResourceLocation ATLAS=Dayun.id("textures/entity/truck.png");
    TruckRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
    @Override public ResourceLocation getTextureLocation(Truck truck) { return ATLAS; }
    @Override public void render(Truck t,float yaw,float dt,PoseStack ps,MultiBufferSource buffers,int light) {
        Mesh m=new Mesh(ps,buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS)),light);
        float turn=Mth.rotLerp(dt,t.yRotO,t.getYRot());
        float roll=Mth.lerp(dt,t.rollOld,t.roll);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-turn));
        ps.mulPose(Axis.XP.rotation((float)-Math.atan(Mth.lerp(dt,t.oldCab,t.cabVisual))));
        TruckModel.cab(m,t,roll);
        var mc=net.minecraft.client.Minecraft.getInstance();
        // The automatic follow camera can also be at eye level while F5 remains in third person.
        boolean inside=mc.player!=null && mc.player.getVehicle()==t && mc.getCameraEntity()==mc.player
            && (mc.options.getCameraType().isFirstPerson()
                || mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(mc.player.getEyePosition(dt))<.01);
        if (!inside) {
            Mesh glass=new Mesh(ps,buffers.getBuffer(RenderType.entityTranslucent(ATLAS)),light);
            glass.alpha=160;
            TruckModel.glass(glass);
        }
        ps.popPose();
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(Mth.lerp(dt,t.oldBend,t.bendVisual)-turn));
        ps.mulPose(Axis.XP.rotation((float)-Math.atan(Mth.lerp(dt,t.oldBox,t.boxVisual))));
        TruckModel.trailer(new Mesh(ps,buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS)),light),t,roll,Mth.lerp(dt,t.doorOld,t.door));
        ps.popPose();
        super.render(t,yaw,dt,ps,buffers,light);
    }

    static final class Mesh {
        final PoseStack ps;
        final VertexConsumer buffer;
        final int light;
        int texture;
        int alpha=255;
        boolean lit;
        Mesh(PoseStack ps,VertexConsumer buffer,int light) { this.ps=ps; this.buffer=buffer; this.light=light; }
        void box(int rgb,double x1,double y1,double z1,double x2,double y2,double z2) {
            float a=(float)Math.min(x1,x2), b=(float)Math.min(y1,y2), c=(float)Math.min(z1,z2);
            float x=(float)Math.max(x1,x2), y=(float)Math.max(y1,y2), z=(float)Math.max(z1,z2);
            quad(rgb,0,0,1, a,b,z, x,b,z, x,y,z, a,y,z);
            quad(rgb,0,0,-1, x,b,c, a,b,c, a,y,c, x,y,c);
            quad(rgb,1,0,0, x,b,z, x,b,c, x,y,c, x,y,z);
            quad(rgb,-1,0,0, a,b,c, a,b,z, a,y,z, a,y,c);
            quad(rgb,0,1,0, a,y,z, x,y,z, x,y,c, a,y,c);
            quad(rgb,0,-1,0, a,b,c, x,b,c, x,b,z, a,b,z);
        }
        void quad(int rgb,float nx,float ny,float nz,float a,float b,float c,float d,float e,float f,
                  float g,float h,float i,float j,float k,float l) {
            float u=(texture%4)*.25F, v=(texture/4)*.25F;
            point(rgb,nx,ny,nz,a,b,c,u+.001F,v+.249F);
            point(rgb,nx,ny,nz,d,e,f,u+.249F,v+.249F);
            point(rgb,nx,ny,nz,g,h,i,u+.249F,v+.001F);
            point(rgb,nx,ny,nz,j,k,l,u+.001F,v+.001F);
        }
        void point(int rgb,float nx,float ny,float nz,float x,float y,float z,float u,float v) {
            var pose=ps.last();
            buffer.addVertex(pose,x,y,z).setColor(alpha<<24|rgb).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(lit?0xf000f0:light).setNormal(pose,nx,ny,nz);
        }
    }
}
