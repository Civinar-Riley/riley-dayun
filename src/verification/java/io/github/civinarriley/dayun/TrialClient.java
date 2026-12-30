package io.github.civinarriley.dayun;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid=Dayun.ID,value=Dist.CLIENT)
public final class TrialClient {
    private static final String mode=System.getProperty("dayun.capture","off");
    private static int ticks,progress,seated,parked;
    private static long since;
    private static boolean done;
    static void log(String s) { System.out.println("DAYUN CLIENT "+ticks+" "+s); }
    static void shot(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),c -> log("captured "+name));
    }
    static void close(Minecraft mc) {
        if (done) return;
        done=true;
        if (mc.level!=null) { mc.level.disconnect(); mc.disconnect(); }
        mc.stop();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (mode.equals("off") || done) return;
        Minecraft mc=Minecraft.getInstance();
        if (since==0) since=System.currentTimeMillis();
        if (System.currentTimeMillis()-since>170000) { log("FAIL timeout progress="+progress+" screen="+mc.screen); close(mc); return; }
        ticks++;
        if (mode.equals("solo")) { solo(mc); return; }
        if (!mode.equals("duo")) return;
        var p=mc.player;
        boolean pilot=mc.getUser().getName().equals("Driver");
        if (mc.level==null || p==null || mc.screen!=null) {
            if (seated>0 && mc.level==null) { log("disconnected"); close(mc); }
            return;
        }
        if (progress==0 && pilot && p.getMainHandItem().is(Dayun.TRUCK.get()) && p.getZ()<-19) {
            if (ticks%15==0) {
                var pos=TrialServer.pad;
                log("place "+mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos.above()),Direction.UP,pos,false)));
                progress=1;
            }
            return;
        }
        var trucks=mc.level.getEntitiesOfClass(Truck.class,new AABB(TrialServer.pad).inflate(50));
        if (trucks.isEmpty()) return;
        var t=trucks.getFirst();
        if (!p.isPassenger() && ticks%8==0 && progress<2) {
            TruckPart part=t.getParts()[pilot?0:1];
            if (part.distanceTo(p)<3 && Math.abs(p.getX()-.5)<3.15) {
                var ray=new EntityHitResult(part,part.getBoundingBox().getCenter());
                log("door "+part.getId()+" "+mc.gameMode.interactAt(p,part,ray,InteractionHand.MAIN_HAND));
                progress=1;
            }
        }
        if (t.getPassengers().size()==2 && p.isPassenger()) {
            progress=2; seated++;
            if (seated%20==0) log("seat="+t.isDriver(p)+" speed="+t.speed()+" bend="+t.body().pose().bend()+" rear="+t.getParts()[4].position()+" fps="+mc.getFps());
            if (pilot) {
                mc.options.keyUp.setDown(seated>=32);
                mc.options.keyRight.setDown(seated>=48 && seated<56);
                if (seated==28) shot(mc,"seats");
                if (seated==78) { shot(mc,"driving"); mc.options.setCameraType(CameraType.FIRST_PERSON); }
                if (seated==97) shot(mc,"cockpit");
                if (seated>102 && t.speed()>4) { log("leaving moving truck at "+t.speed()); close(mc); }
            } else {
                mc.options.keyDown.setDown(true);
                mc.options.keyLeft.setDown(true);
                if (seated==65) shot(mc,"guest");
            }
        } else if (!pilot && progress==2 && t.state(Truck.PARKED) && t.getPassengers().size()==1) {
            if (++parked==50) { log("observed stop, driver="+t.isDriver(p)+" rear="+t.getParts()[4].position()); close(mc); }
        }
    }
    private static void solo(Minecraft mc) {
        if (progress==0 && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            progress=1;
            var settings=new LevelSettings("Dayun trial",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("trial-"+System.currentTimeMillis(),settings,new WorldOptions(320,false,false),
                reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),mc.screen);
            return;
        }
        var p=mc.player;
        var server=mc.getSingleplayerServer();
        if (p==null || server==null || mc.level==null || mc.getOverlay()!=null) return;
        if (progress==1 && mc.screen==null) {
            progress=2;
            mc.options.fov().set(52); mc.options.hideGui=true; mc.options.setCameraType(CameraType.FIRST_PERSON);
            server.execute(() -> {
                var l=server.overworld();
                var host=server.getPlayerList().getPlayers().getFirst();
                TrialServer.prepare(l);
                host.getAbilities().flying=true; host.onUpdateAbilities();
                host.teleportTo(l,.5,TrialServer.Y,-19.85,0,38);
                host.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(Dayun.TRUCK.get()));
            });
            return;
        }
        if (progress==2 && p.getZ()<-19 && p.getMainHandItem().is(Dayun.TRUCK.get()) && mc.screen==null) {
            if (++seated==18) {
                var pos=TrialServer.pad;
                log("solo placement "+mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos.above()),Direction.UP,pos,false)));
                progress=3; seated=0;
            }
            return;
        }
        var trucks=mc.level.getEntitiesOfClass(Truck.class,new AABB(TrialServer.pad).inflate(50));
        if (progress!=3 || trucks.isEmpty()) return;
        var t=trucks.getFirst();
        ++seated;
        if (seated==1) {
            server.execute(() -> {
                var host=server.getPlayerList().getPlayers().getFirst();
                host.getInventory().clearContent();
                Truck real=(Truck)server.overworld().getEntity(t.getId());
                real.freight.fuel.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL,16));
                net.minecraft.world.item.Item[] fill={net.minecraft.world.item.Items.RAW_IRON,net.minecraft.world.item.Items.DIAMOND,
                    net.minecraft.world.item.Items.RAW_GOLD,net.minecraft.world.item.Items.COAL,net.minecraft.world.item.Items.REDSTONE,
                    net.minecraft.world.item.Items.EMERALD,net.minecraft.world.item.Items.AMETHYST_SHARD,net.minecraft.world.item.Items.LAPIS_LAZULI,net.minecraft.world.item.Items.COPPER_INGOT};
                for (int i=0;i<81;i++) real.freight.cargo.setItem(i,new net.minecraft.world.item.ItemStack(fill[i/3%9],64));
            });
            camera(mc,t,7.9,4.34,5.06,-1.81,1.67);
        }
        if (seated==85) shot(mc,"front");
        if (seated==92) camera(mc,t,9.13,2.52,-2.9,-1.8,1.80);
        if (seated==119) shot(mc,"side");
        if (seated==126) camera(mc,t,-6.08,3.46,-10.57,-2.63,1.6);
        if (seated==154) shot(mc,"rear");
        if (seated==161) camera(mc,t,0,2.1,-10.06,-6.99,1.94);
        if (seated==177) click(mc,t,4);
        if (seated==201) {
            if (p.containerMenu instanceof TruckMenu menu) {
                log("cargo first page "+menu.used.get()+" items, door="+t.door);
                mc.gameMode.handleInventoryButtonClick(menu.containerId,1);
            } else log("FAIL cargo menu");
        }
        if (seated==214 && p.containerMenu instanceof TruckMenu menu) {
            log("page="+menu.page.get()+" first="+menu.getSlot(0).getItem()+" last="+menu.getSlot(53).getItem());
            shot(mc,"cargo");
        }
        if (seated==218) {
            if (mc.screen!=null) p.closeContainer();
            camera(mc,t,2.47,1.91,1.03,1.02,.78);
        }
        if (seated==237) click(mc,t,2);
        if (seated==252) { log("fuel screen="+mc.screen); shot(mc,"fuel"); }
        if (seated==257) { if (mc.screen!=null) p.closeContainer(); camera(mc,t,2.67,1.7,2.48,2.48,1.66); }
        if (seated==280) {
            mc.options.fov().set(70); mc.options.hideGui=false;
            click(mc,t,0);
        }
        if (seated==305) { log("mounted="+t.isDriver(p)); mc.options.setCameraType(CameraType.FIRST_PERSON); p.setXRot(10); }
        if (seated==330) { mc.options.hideGui=true; }
        if (seated==338) shot(mc,"interior");
        if (seated==345) { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); mc.options.keyUp.setDown(true); }
        if (seated==376) mc.options.keyRight.setDown(true);
        if (seated==387) mc.options.keyRight.setDown(false);
        if (seated==397) shot(mc,"drive");
        if (seated==405) { mc.options.keyUp.setDown(false); mc.options.keyDown.setDown(true); }
        if (seated==439) mc.options.keyDown.setDown(false);
        if (seated==444) { mc.options.keyDown.setDown(true); mc.options.hideGui=false; }
        if (seated==476) { log("reverse="+t.speed()+" fps="+mc.getFps()); shot(mc,"reverse"); }
        if (seated==485) { mc.options.keyDown.setDown(false); mc.options.keyJump.setDown(true); }
        if (seated==510) { log("solo end "+t.position()); close(mc); }
    }
    static void camera(Minecraft mc,Truck t,double x,double y,double z,double aimZ,double aimY) {
        var server=mc.getSingleplayerServer();
        Vec3 at=t.body().at(z,x,y-1.62,false);
        Vec3 look=t.body().at(aimZ,0,aimY,false).subtract(at.add(0,1.62,0));
        float yaw=(float)Math.toDegrees(Math.atan2(-look.x,look.z));
        float pitch=(float)Math.toDegrees(Math.atan2(-look.y,look.horizontalDistance()));
        server.execute(() -> {
            var host=server.getPlayerList().getPlayers().getFirst();
            host.getAbilities().flying=true; host.onUpdateAbilities();
            host.teleportTo(server.overworld(),at.x,at.y,at.z,yaw,pitch);
        });
    }
    static void click(Minecraft mc,Truck t,int i) {
        var part=t.getParts()[i];
        log("interact "+part.zone+" "+mc.gameMode.interactAt(mc.player,part,new EntityHitResult(part,part.getBoundingBox().getCenter()),InteractionHand.MAIN_HAND));
    }
}
