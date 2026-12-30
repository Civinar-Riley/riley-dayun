package io.github.civinarriley.dayun;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.Random;

/** Verification only. Build a private test road in a disposable flat test world. */
@EventBusSubscriber(modid=Dayun.ID)
public final class TrialServer {
    static final String mode=System.getProperty("dayun.verify","off");
    static final int Y=-59;
    static final BlockPos pad=new BlockPos(0,Y-1,-18);
    private static int ticks,phase,elapsed;
    private static double disconnectSpeed;
    private static Truck t;
    private static ServerPlayer driver,guest;
    private static boolean road;
    private static void log(String message) { System.out.println("DAYUN SERVER "+ticks+" "+message); }
    private static void state(int next) { phase=next; elapsed=0; log("phase="+phase); }
    private static void set(ServerLevel l,int x,int y,int z,net.minecraft.world.level.block.Block block) {
        l.setBlock(new BlockPos(x,y,z),block.defaultBlockState(),2);
    }
    static void prepare(ServerLevel l) {
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,l.getServer());
        l.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,l.getServer());
        l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
        l.setWeatherParameters(50000,0,false,false); l.setDayTime(1800);
        Random r=new Random(320);
        for (int x=-22;x<=22;x++) for (int z=-39;z<=51;z++) {
            int dx=Math.abs(x);
            var ground=dx<5 ? (r.nextInt(6)==0?Blocks.STONE:Blocks.ANDESITE) : dx==5 ? Blocks.SMOOTH_STONE : Blocks.GRASS_BLOCK;
            set(l,x,Y-1,z,ground);
            if (dx>=7 && r.nextInt(11)==0) set(l,x,Y,z,r.nextInt(6)==0?Blocks.DANDELION:Blocks.SHORT_GRASS);
        }
        for (int x:new int[]{-5,5}) for (int z=-35;z<48;z+=7) {
            set(l,x,Y,z,Blocks.COBBLESTONE_WALL); set(l,x,Y+1,z,Blocks.LANTERN);
        }
        for (int side:new int[]{-1,1}) for (int z=-36;z<46;z+=5) {
            int x=side*(9+r.nextInt(7));
            int height=4+r.nextInt(5);
            for (int i=0;i<height;i++) set(l,x,Y+i,z,Blocks.SPRUCE_LOG);
            for (int i=height-3;i<height+3;i++) {
                int k=i>=height+1?1:i>=height-1?2:3;
                for (int u=-k;u<=k;u++) for (int v=-k;v<=k;v++) if ((u!=0 || v!=0 || i>=height) && u*u+v*v<=k*k+1)
                    l.setBlock(new BlockPos(x+u,Y+i,z+v),Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
            }
        }
    }
    private static void gotoDoor(ServerPlayer p,boolean left) {
        Vec3 d=t.body().at(2.55,left?2.5:-2.5,0,false);
        p.teleportTo(p.serverLevel(),d.x,d.y,d.z,left?90:-90,0);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!mode.equals("duo")) return;
        MinecraftServer server=event.getServer();
        ServerLevel l=server.overworld(); ticks++; elapsed++;
        if (ticks>4000) { log("FAIL timeout phase="+phase); server.halt(false); return; }
        if (!road) { road=true; prepare(l); log("pad ready"); }
        if (phase==0) {
            driver=server.getPlayerList().getPlayerByName("Driver"); guest=server.getPlayerList().getPlayerByName("Guest");
            if (driver==null || guest==null) return;
            driver.teleportTo(l,.5,Y,-19.85,0,38);
            guest.teleportTo(l,-3.5,Y,-8.35,-90,0);
            driver.getInventory().setItem(0,new ItemStack(Dayun.TRUCK.get()));
            state(1);
        }
        if (phase==1) {
            var trucks=l.getEntitiesOfClass(Truck.class,new AABB(pad).inflate(15));
            if (trucks.isEmpty()) return;
            t=trucks.getFirst(); t.freight.fuel.setItem(0,new ItemStack(Items.COAL,4));
            gotoDoor(driver,true); gotoDoor(guest,false); state(2);
        }
        if (phase==2 && t.getPassengers().size()==2 && t.isDriver(driver)) {
            log("seats ok; driver="+driver.getId()+" passenger="+guest.getId()); state(3);
        }
        if (phase==3) {
            if (elapsed%20==0) log("motion z="+t.getZ()+" bend="+t.body().pose().bend()+" speed="+t.speed()+" rear="+t.getParts()[4].position());
            if (driver.isRemoved()) { disconnectSpeed=t.speed(); log("disconnect speed="+disconnectSpeed); state(4); }
        }
        if (phase==4 && elapsed>=30) {
            if (disconnectSpeed>2 && t.driver()==null && t.parked() && guest.getVehicle()==t && t.getZ()>-7) log("PASS parked after driver disconnect, passenger retained, z="+t.getZ());
            else log("FAIL disconnect parked="+t.parked()+" passengers="+t.getPassengers()+" z="+t.getZ());
            state(5);
        }
        if (phase==5 && elapsed>60) server.halt(false);
    }
}
