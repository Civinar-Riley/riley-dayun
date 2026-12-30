package io.github.civinarriley.dayun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import java.util.Locale;

@Mod(value=Dayun.ID,dist=Dist.CLIENT)
public final class Client {
    static final KeyMapping HORN = key("horn",GLFW.GLFW_KEY_H), LAMP = key("lamp",GLFW.GLFW_KEY_L),
        ASSIST = key("assist",GLFW.GLFW_KEY_V), CAMERA = key("camera",GLFW.GLFW_KEY_K);
    private static KeyMapping key(String name,int code) { return new KeyMapping("key.dayun."+name,code,"key.categories.dayun"); }
    private Truck riding, lampPress;
    private CameraType original;
    private boolean automatic=true, assist=true, hasShown;
    private int previous=-1, heartbeat, hint;
    private float reversing, followDistance;
    private TruckItem.Placement preview;

    public Client(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(Dayun.TYPE.get(),TruckRenderer::new));
        bus.addListener((RegisterMenuScreensEvent e) -> e.register(Dayun.MENU.get(),TruckScreen::new));
        bus.addListener((RegisterKeyMappingsEvent e) -> { e.register(HORN);e.register(LAMP);e.register(ASSIST);e.register(CAMERA); });
        bus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(Dayun.id("dash"),(g,tick) -> dash(g)));
        var game=NeoForge.EVENT_BUS;
        new TruckAudio(game);
        game.addListener(this::readLamp);
        game.addListener(this::tick);
        game.addListener(this::angles);
        game.addListener(this::distance);
        game.addListener(this::placement);
        game.addListener((RenderHandEvent e) -> { if (riding!=null) e.setCanceled(true); });
        game.addListener((RenderPlayerEvent.Pre e) -> {
            if (riding!=null && e.getEntity()==Minecraft.getInstance().player && follow() && followDistance==0)
                e.setCanceled(true);
        });
    }
    private void readLamp(ClientTickEvent.Pre e) {
        // A tap can start and finish between ticks. Read it before vanilla opens Advancements.
        Minecraft mc=Minecraft.getInstance();
        lampPress=null;
        while (LAMP.consumeClick()) {
            if (mc.screen!=null || mc.player==null || !(mc.player.getVehicle() instanceof Truck t) || !t.isDriver(mc.player)) continue;
            lampPress=t;
            KeyMapping advancements=mc.options.keyAdvancements;
            if (LAMP.getKey().equals(advancements.getKey()) && LAMP.getKeyModifier()==advancements.getKeyModifier())
                advancements.consumeClick();
        }
    }
    private void tick(ClientTickEvent.Post e) {
        Minecraft mc=Minecraft.getInstance();
        var p=mc.player;
        var o=mc.options;
        Truck truck=p!=null && p.getVehicle() instanceof Truck t ? t:null;
        if (riding!=truck) {
            if (original!=null) o.setCameraType(original);
            original=null;
            riding=truck;
            previous=-1; reversing=0;
            if (truck!=null) {
                original=o.getCameraType();
                if (automatic) o.setCameraType(CameraType.THIRD_PERSON_BACK);
                p.setYRot(truck.getYRot()); p.yRotO=truck.getYRot(); p.setXRot(6); p.xRotO=6;
                hint=hasShown?0:140; hasShown=true;
            }
        }
        preview=null;
        if (truck==null) {
            if (p!=null && mc.screen==null && (p.getMainHandItem().is(Dayun.TRUCK.get()) || p.getOffhandItem().is(Dayun.TRUCK.get()))
                && mc.hitResult instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK && hit.getDirection()==Direction.UP)
                preview=TruckItem.plan(p.level(),p,hit);
            while (ASSIST.consumeClick() || CAMERA.consumeClick()) { }
            return;
        }
        if (hint>0) hint--;
        while (CAMERA.consumeClick()) {
            automatic=!automatic;
            p.displayClientMessage(Component.translatable(automatic?"dayun.auto":"dayun.free"),true);
        }
        reversing=(float)Drive.approach(reversing,automatic && truck.speed()<-.02 ? 1:0,.085);
        while (ASSIST.consumeClick()) if (truck.isDriver(p)) {
            assist=!assist;
            p.displayClientMessage(Component.translatable(assist?"dayun.assist":"dayun.manual"),true);
        }
        if (!truck.isDriver(p)) return;
        int keys=mc.screen!=null ? 0 : (o.keyUp.isDown()?Drive.FORWARD:0) | (o.keyDown.isDown()?Drive.REVERSE:0)
            | (o.keyLeft.isDown()?Drive.LEFT:0) | (o.keyRight.isDown()?Drive.RIGHT:0) | (o.keyJump.isDown()?Drive.PARK:0)
            | (HORN.isDown()?Drive.HORN:0) | (lampPress==truck || LAMP.isDown()?Drive.LIGHT:0) | (assist?0:Drive.MANUAL);
        if (previous!=keys || ++heartbeat>=4) {
            PacketDistributor.sendToServer(new Dayun.Input(truck.getId(),keys));
            heartbeat=0; previous=keys;
        }
    }
    private boolean follow() {
        Minecraft mc=Minecraft.getInstance();
        return automatic && riding!=null && mc.player!=null && mc.getCameraEntity()==mc.player && riding.isDriver(mc.player)
            && mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK;
    }
    private boolean obstructed(Vec3 eye,float pitch,float yaw) {
        // Closer than the back of the trailer, vanilla zoom can put the camera inside the body.
        var end=eye.subtract(Vec3.directionFromRotation(pitch,yaw).scale(12));
        return riding.level().clip(new ClipContext(eye,end,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,riding))
            .getType()!=HitResult.Type.MISS;
    }
    private void angles(ViewportEvent.ComputeCameraAngles e) {
        if (!follow()) return;
        float dt=(float)e.getPartialTick();
        float yaw=Mth.rotLerp(dt,riding.yRotO,riding.getYRot());
        float fold=Mth.lerp(dt,riding.oldBend,riding.bendVisual);
        float direction=yaw-fold*(.42F+.5F*reversing), offset=20*(1-reversing);
        float view=direction+offset, pitch=21F+8*reversing;
        followDistance=19F+2*reversing;
        Vec3 eye=Minecraft.getInstance().player.getEyePosition(dt);
        if (obstructed(eye,pitch,view)) {
            if (reversing>.5F) {
                // Look along the trailer under a low roof, correcting for the left-hand seat.
                view=yaw-fold*.82F-2.3F; pitch=4; followDistance=14;
            } else if (!obstructed(eye,pitch,direction-offset)) {
                view=direction-offset;
            } else {
                // Use the driver's eye without changing the player's F5 selection.
                view=yaw; pitch=8; followDistance=0;
            }
        }
        e.setYaw(view);
        e.setPitch(pitch);
    }
    private void distance(CalculateDetachedCameraDistanceEvent e) {
        if (follow()) e.setDistance(followDistance);
        else if (riding!=null && !e.isCameraFlipped()) e.setDistance(14F);
    }
    private void dash(GuiGraphics g) {
        Minecraft mc=Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen!=null || mc.player==null) return;
        if (preview!=null && preview.issue()!=Road.Obstacle.CLEAR)
            g.drawCenteredString(mc.font,TruckItem.message(preview.issue()),g.guiWidth()/2,g.guiHeight()-76,0xffffc575);
        if (riding==null) return;
        int cx=g.guiWidth()/2, y=hint>0 ? 32 : 12;
        String dir=riding.state(Truck.PARKED)?"P":riding.speed()<0?"R":riding.speed()>0?"D":"N";
        String range=mc.player.hasInfiniteMaterials() && riding.isDriver(mc.player)?"∞":String.valueOf(riding.range());
        Component text=Component.translatable("dayun.hud",dir,String.format(Locale.ROOT,"%.1f",Math.abs(riding.speed())),range,riding.load(),riding.health());
        int w=mc.font.width(text)/2+9;
        g.fill(cx-w,y-4,cx+w,y+13,0xd1101e2a);
        g.fill(cx-w,y-4,cx-w+2,y+13,riding.health()<=25?0xfff05949:0xffffb449);
        g.drawCenteredString(mc.font,text,cx,y,0xffe8f5ff);
        if (riding.state(Truck.LOCKED)) g.drawCenteredString(mc.font,Component.translatable("dayun.loading"),cx,y-16,0xffffc25d);
        else if (hint>0 && riding.isDriver(mc.player)) {
            var help=Component.translatable("dayun.hint",mc.options.keyJump.getTranslatedKeyMessage(),HORN.getTranslatedKeyMessage(),LAMP.getTranslatedKeyMessage(),ASSIST.getTranslatedKeyMessage(),CAMERA.getTranslatedKeyMessage());
            g.drawCenteredString(mc.font,help,cx,13,0xffffe7a3);
        }
    }
    private void placement(RenderLevelStageEvent e) {
        if (preview==null || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || Minecraft.getInstance().options.hideGui) return;
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var lines=buffers.getBuffer(RenderType.lines());
        PoseStack ps=e.getPoseStack();
        Vec3 c=e.getCamera().getPosition();
        Road.Body b=preview.target();
        boolean free=preview.issue()==Road.Obstacle.CLEAR;
        ps.pushPose(); ps.translate(-c.x,-c.y,-c.z);
        if (preview.blocked()!=null) LevelRenderer.renderLineBox(ps,lines,new AABB(preview.blocked()).inflate(.008),1,.13F,.08F,1);
        ps.translate(b.pose().x(),b.y()+.01,b.pose().z());
        ps.mulPose(Axis.YP.rotationDegrees(-(float)b.pose().yaw()));
        LevelRenderer.renderLineBox(ps,lines,new AABB(-1.3,0,-7.05,1.3,3.65,3.55),free?.2F:1,free?.98F:.35F,.39F,.93F);
        LevelRenderer.renderLineBox(ps,lines,new AABB(-1.18,.4,1.45,1.18,3.45,3.56),1,.78F,.28F,1);
        for (int i=0;i<4;i++) {
            double a=.62-i*.15;
            LevelRenderer.renderLineBox(ps,lines,new AABB(-a,.03,2.6+i*.21,a,.08,2.8+i*.21),1,.84F,.18F,1);
        }
        ps.popPose(); buffers.endBatch(RenderType.lines());
    }
}
