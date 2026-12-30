package io.github.civinarriley.dayun;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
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
    private static ChunkPos initialRearChunk;
    private static boolean crossedChunk, sawTake;
    private static int pages;
    private static void log(String message) { System.out.println("DAYUN SERVER "+ticks+" "+message); }
    private static void state(int next) { phase=next; elapsed=0; log("phase="+phase); }
    private static void set(ServerLevel l,int x,int y,int z,net.minecraft.world.level.block.Block block) {
        l.setBlock(new BlockPos(x,y,z),block.defaultBlockState(),2);
    }
    static void prepare(ServerLevel l) {
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,l.getServer());
        l.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,l.getServer());
        l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
        l.setWeatherParameters(50000,0,false,false); l.setDayTime(3400);
        Random r=new Random(320);
        for (int x=-22;x<=22;x++) for (int z=-39;z<=51;z++) {
            int dx=Math.abs(x);
            var ground=dx<5 ? (r.nextInt(6)==0?Blocks.STONE:Blocks.ANDESITE) : dx==5 ? Blocks.SMOOTH_STONE : Blocks.GRASS_BLOCK;
            set(l,x,Y-1,z,ground);
            if (dx>=7 && r.nextInt(11)==0) set(l,x,Y,z,r.nextInt(6)==0?Blocks.DANDELION:Blocks.SHORT_GRASS);
        }
        for (int x:new int[]{-5,5}) for (int z=-35;z<48;z+=7) {
            if (x>0 && z>=-21 && z<=0) continue; // Unobstructed inspection bay on the driver's side.
            set(l,x,Y,z,Blocks.COBBLESTONE_WALL); set(l,x,Y+1,z,Blocks.LANTERN);
        }
        for (int side:new int[]{-1,1}) for (int z=-36;z<46;z+=5) {
            int x=side*((side>0 && z>=-23 && z<=8 ? 17 : 10)+r.nextInt(5));
            spruce(l,r,x,z);
        }
        for (int x=-18;x<=18;x+=4) {
            spruce(l,r,x,46+r.nextInt(4));
            spruce(l,r,x,-35-r.nextInt(2));
        }
    }
    private static void spruce(ServerLevel l, Random r, int x, int z) {
        int height=5+r.nextInt(5);
        for (int i=0;i<height;i++) set(l,x,Y+i,z,Blocks.SPRUCE_LOG);
        for (int i=height-4;i<height+3;i++) {
            int k=i>=height+2?0:i>=height?1:i>=height-2?2:3;
            for (int u=-k;u<=k;u++) for (int v=-k;v<=k;v++) if ((u!=0 || v!=0 || i>=height) && u*u+v*v<=k*k+1)
                l.setBlock(new BlockPos(x+u,Y+i,z+v),Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
        }
    }
    private static void gotoDoor(ServerPlayer p,boolean left) {
        Vec3 d=t.body().at(2.55,left?2.5:-2.5,0,false);
        p.teleportTo(p.serverLevel(),d.x,d.y,d.z,left?90:-90,0);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (mode.equals("save-reopen") || mode.equals("return")) { reopen(event.getServer()); return; }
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
            t.freight.travel(.25,null);
            t.publicCargo=true; t.setHealth(67);
            for (int i=0;i<162;i++) t.freight.cargo.setItem(i,TruckTests.crate(i));
            t.addTag("dayun_trial");
            gotoDoor(driver,true); gotoDoor(guest,false); state(2);
        }
        if (phase==2 && t.getPassengers().size()==2 && t.isDriver(driver)) {
            initialRearChunk=t.getParts()[4].chunkPosition();
            log("seats ok; driver="+driver.getId()+" passenger="+guest.getId()); state(3);
        }
        if (phase==3) {
            var rear=t.getParts()[4].chunkPosition();
            if (!crossedChunk && t.speed()>0 && !initialRearChunk.equals(rear)) {
                crossedChunk=true;
                log("rear crossed from "+initialRearChunk+" to "+rear);
            }
            if (elapsed%20==0) log("motion z="+t.getZ()+" bend="+t.body().pose().bend()+" speed="+t.speed()+" rear="+t.getParts()[4].position());
            if (driver.isRemoved()) { disconnectSpeed=t.speed(); log("disconnect speed="+disconnectSpeed); state(4); }
        }
        if (phase==4 && elapsed>=30) {
            if (AdvancementTests.done(driver,"crew") && AdvancementTests.done(guest,"crew")
                && AdvancementTests.done(driver,"drive") && !AdvancementTests.done(guest,"drive")
                && !AdvancementTests.done(driver,"full") && !AdvancementTests.done(guest,"full"))
                log("PASS shared trip, driver credit only, no passive cargo credit");
            else log("FAIL advancement credit after disconnect");
            if (crossedChunk && disconnectSpeed>2 && t.driver()==null && t.parked() && guest.getVehicle()==t && t.getZ()>-7) log("PASS parked after driver disconnect, passenger retained, crossed chunk, z="+t.getZ());
            else log("FAIL disconnect parked="+t.parked()+" passengers="+t.getPassengers()+" crossed="+crossedChunk+" z="+t.getZ());
            state(5);
        }
        if (phase==5 && guest.isRemoved()) {
            if (t.isRemoved() || l.getEntity(t.getUUID())!=t || t.isVehicle() || !t.parked() || !intact(t) || !t.owner(driver))
                log("FAIL last passenger logout, removal="+t.getRemovalReason()+" range="+t.freight.range()+" load="+t.load()+" occupied="+t.isVehicle());
            else log("PASS truck stayed after passenger logout, 162 crates, owner="+t.owner+" id="+t.getUUID()+" bend="+t.body().pose().bend());
            l.getGameRules().getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(0,server);
            state(6);
        }
        if (phase==6 && !l.hasChunkAt(t.blockPosition()) && l.getEntity(t.getUUID())==null
            && t.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK) {
            log("chunk unloaded "+t.chunkPosition());
            l.setChunkForced(t.chunkPosition().x,t.chunkPosition().z,true);
            state(7);
        }
        if (phase==7 && l.getEntity(t.getUUID()) instanceof Truck restored) {
            if (restored!=t && intact(restored) && restored.owner(driver) && restored.parked() && !restored.isVehicle()
                && !restored.freight.locked() && restored.position().distanceTo(t.position())<.001
                && Math.abs(t.body().pose().bend()-restored.body().pose().bend())<.001)
                log("PASS chunk reload 162 crates, id="+restored.getUUID());
            else log("FAIL chunk reload");
            l.setChunkForced(t.chunkPosition().x,t.chunkPosition().z,false);
            server.halt(false);
        }
    }
    private static boolean intact(Truck truck) {
        if (!truck.getTags().contains("dayun_trial") || truck.owner==null || !truck.publicCargo || truck.publicDrive
            || truck.health()!=67 || truck.load()!=162 || Math.abs(truck.freight.range()-799.75)>.00001) return false;
        for (int i=0;i<162;i++) if (!ItemStack.matches(truck.freight.cargo.getItem(i),TruckTests.crate(i))) return false;
        return true;
    }
    private static void finishReopen(MinecraftServer server) {
        var chunk=t==null ? new ChunkPos(0,0) : t.chunkPosition();
        server.overworld().setChunkForced(chunk.x,chunk.z,false);
        server.halt(false);
    }
    /** Verify the saved truck before allowing the owner to reconnect. */
    private static void reopen(MinecraftServer server) {
        ServerLevel level=server.overworld();
        if (++ticks==1) level.setChunkForced(0,0,true);
        if (ticks>2000) {
            log("FAIL return timeout phase="+phase+" pages="+pages+" take="+sawTake+" locked="+(t!=null && t.freight.locked()));
            finishReopen(server); return;
        }
        if (phase>0) { revisit(server,level); return; }
        if (ticks<40) return;
        var trucks=level.getEntitiesOfClass(Truck.class,new AABB(pad).inflate(42));
        if (trucks.isEmpty() && ticks<240) return;
        if (trucks.size()!=1) log("FAIL restart found "+trucks.size()+" trucks");
        else {
            Truck truck=trucks.getFirst();
            if (intact(truck) && truck.parked() && truck.speed()==0 && !truck.isVehicle() && !truck.freight.locked()
                && !truck.state(Truck.RUNNING|Truck.HORN|Truck.OPEN)) {
                log("PASS restart 162 crates, 799.75 range, health 67, owner="+truck.owner+" id="+truck.getUUID()+" bend="+truck.body().pose().bend());
                if (mode.equals("return")) {
                    t=truck;
                    // Keep the truck ticking through the door's closing delay after the last player leaves.
                    var chunk=t.chunkPosition();
                    if (chunk.x!=0 || chunk.z!=0) {
                        level.setChunkForced(chunk.x,chunk.z,true);
                        level.setChunkForced(0,0,false);
                    }
                    state(1); return;
                }
            } else log("FAIL restart vehicle state");
        }
        finishReopen(server);
    }
    private static void revisit(MinecraftServer server,ServerLevel level) {
        if (phase==1) {
            driver=server.getPlayerList().getPlayerByName("Driver");
            if (driver==null) return;
            if (!t.owner(driver) || driver.isPassenger() || !intact(t)) { log("FAIL returning owner"); finishReopen(server); return; }
            if (AdvancementTests.done(driver,"drive") && AdvancementTests.done(driver,"crew") && !AdvancementTests.done(driver,"full"))
                log("PASS advancements survived restart");
            else log("FAIL advancement persistence");
            var at=t.body().at(-9.1,0,0,true);
            driver.teleportTo(level,at.x,at.y,at.z,(float)t.body().pose().trailer(),0);
            state(2);
        }
        if (driver.containerMenu instanceof TruckMenu m && m.mode==TruckMenu.CARGO) {
            pages|=1<<m.page.get();
            if (t.load()==161 && t.freight.cargo.getItem(161).isEmpty()
                && driver.getInventory().findSlotMatchingItem(TruckTests.crate(161))>=0) sawTake=true;
        }
        if (driver.isRemoved() && !t.freight.locked()) {
            if (AdvancementTests.done(driver,"full") && AdvancementTests.done(driver,"load") && !AdvancementTests.done(driver,"haul"))
                log("PASS last slot credit on reload");
            else log("FAIL advancement credit after loading");
            if (pages==7 && sawTake && intact(t) && t.parked() && !t.isVehicle() && level.getEntity(t.getUUID())==t
                && !t.state(Truck.OPEN|Truck.LOCKED|Truck.RUNNING)
                && driver.getInventory().countItem(Items.SHULKER_BOX)==0)
                log("PASS owner returned, all pages, unload and reload, door closed");
            else log("FAIL return cargo, pages="+pages+" take="+sawTake+" load="+t.load());
            finishReopen(server);
        }
    }
}
