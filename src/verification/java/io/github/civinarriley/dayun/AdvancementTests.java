package io.github.civinarriley.dayun;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.Objects;
import java.util.UUID;

import static io.github.civinarriley.dayun.Drive.*;
import static io.github.civinarriley.dayun.TruckTests.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

@GameTestHolder(Dayun.ID)
@PrefixGameTestTemplate(false)
public class AdvancementTests {
    // NeoForge FakePlayer intentionally disables advancements. Give each test player a real tracker.
    static ServerPlayer player(GameTestHelper h) {
        var level=h.getLevel();
        var profile=new GameProfile(UUID.randomUUID(),"dayun-test");
        var p=new ServerPlayer(level.getServer(),level,profile,ClientInformation.createDefault());
        new ServerGamePacketListenerImpl(level.getServer(),new Connection(PacketFlow.SERVERBOUND),p,
            CommonListenerCookie.createInitial(profile,false));
        p.initInventoryMenu();
        return p;
    }
    static boolean done(ServerPlayer p,String name) {
        var id=Dayun.id("road/"+name);
        var holder=Objects.requireNonNull(p.serverLevel().getServer().getAdvancements().get(id),id::toString);
        return p.getAdvancements().getOrStartProgress(holder).isDone();
    }
    @GameTest(template="pad") public static void serviceProgress(GameTestHelper h) {
        var p=player(h);
        var base=pad(h);
        var beam=base.offset(0,2,8);
        h.getLevel().setBlock(beam,Blocks.STONE.defaultBlockState(),2);
        p.moveTo(base.getX()+.5,base.getY()+1,base.getZ()-1.5,0,0);
        p.setItemInHand(MAIN_HAND,new ItemStack(Dayun.TRUCK.get()));
        h.assertTrue(!place(p,base) && !done(p,"root"),"failed use counted as a successful placement");
        h.getLevel().setBlock(beam,Blocks.AIR.defaultBlockState(),2);
        Rig r=rig(h,p);
        var t=r.t();
        h.assertTrue(done(p,"root") && !done(p,"assembly"),"using a truck counted as crafting it");
        p.stopRiding();
        t.freight.fuel.clearContent();
        var tank=view(r,p,TruckMenu.TANK);
        p.getInventory().setItem(9,new ItemStack(Items.COAL_BLOCK));
        tank.clicked(1,0,ClickType.QUICK_MOVE,p);
        h.assertTrue(!done(p,"fuel") && t.range()==0,"rejected fuel");
        p.getInventory().setItem(9,new ItemStack(Items.CHARCOAL));
        tank.clicked(1,0,ClickType.QUICK_MOVE,p);
        h.assertTrue(done(p,"fuel") && t.range()==200,"missing fuel progress");
        p.closeContainer();
        p.setShiftKeyDown(true);
        p.setItemInHand(MAIN_HAND,new ItemStack(Items.IRON_INGOT));
        t.getParts()[2].interact(p,MAIN_HAND);
        h.assertTrue(!done(p,"repair"),"repair at full health");
        t.setHealth(80);
        t.getParts()[2].interact(p,MAIN_HAND);
        h.assertTrue(t.health()==100 && done(p,"repair"),"missing real repair");
        t.freight.cargo.setItem(0,crate(0));
        t.freight.pack(p);
        h.assertTrue(!done(p,"pack"),"packed with freight");
        t.freight.cargo.clearContent();
        t.freight.pack(p);
        h.assertTrue(t.isRemoved() && done(p,"pack"),"missing pack");
        h.succeed();
    }
    @GameTest(template="pad") public static void loadingCredit(GameTestHelper h) {
        var owner=player(h); var helper=player(h);
        Rig r=rig(h,owner); owner.stopRiding();
        var t=r.t();
        var rear=t.getParts()[4];
        helper.setPos(rear.position());
        rear.interact(helper,MAIN_HAND);
        h.assertTrue(!done(helper,"root"),"private access opened the tab");
        t.publicCargo=true;
        var watching=view(r,owner,TruckMenu.CARGO);
        var loading=view(r,helper,TruckMenu.CARGO);
        for (int i=0;i<161;i++) t.freight.cargo.setItem(i,crate(i));
        loading.broadcastChanges();
        h.assertTrue(!done(helper,"load") && !done(helper,"full"),"passive load update");
        helper.getInventory().setItem(9,crate(161));
        loading.clicked(54,0,ClickType.QUICK_MOVE,helper);
        watching.broadcastChanges();
        h.assertTrue(t.load()==162 && done(helper,"root") && done(helper,"load") && done(helper,"full"),"last slot via page spill");
        watching.clicked(0,0,ClickType.PICKUP,owner);
        h.assertTrue(!done(owner,"load") && !done(owner,"full"),"viewer or unloading got credit");
        watching.clicked(0,0,ClickType.PICKUP,owner);
        h.assertTrue(done(owner,"load") && done(owner,"full"),"normal click did not count");
        h.succeed();
    }
    @GameTest(template="pad") public static void passengerAndParking(GameTestHelper h) {
        var p=player(h); var guest=player(h);
        Rig r=rig(h,p);
        guest.setPos(r.t().body().at(2.4,-2,0,false));
        r.t().getParts()[1].interact(guest,MAIN_HAND);
        h.assertTrue(done(guest,"root") && !done(guest,"crew"),"existing truck entry or parked passenger");
        r.drive(FORWARD,27);
        h.assertTrue(!done(p,"drive") && !done(guest,"crew"),"early drive");
        r.drive(PARK,16);
        h.assertTrue(r.t().parked() && r.travelled()>4 && r.travelled()<5 && !done(guest,"crew"),
            "first leg including braking must end just shy of five blocks: "+r.travelled());
        guest.stopRiding();
        var next=player(h);
        next.setPos(r.t().body().at(2.4,-2,0,false));
        r.t().getParts()[1].interact(next,MAIN_HAND);
        r.drive(FORWARD,25);
        h.assertTrue(r.travelled()>5 && done(p,"drive") && !done(next,"crew") && !done(p,"crew"),
            "previous passenger mileage carried over");
        r.drive(FORWARD,56); r.drive(PARK,30);
        h.assertTrue(!done(next,"drive") && done(p,"crew") && done(next,"crew") && !done(guest,"crew"),"wrong seat credit");
        r.drive(REVERSE,45); r.drive(PARK,15);
        h.assertTrue(!done(p,"reverse"),"short reverse");
        r.drive(REVERSE,98);
        h.assertTrue(!done(p,"reverse"),"moving reverse");
        r.drive(PARK,15);
        h.assertTrue(done(p,"reverse") && !done(next,"reverse"),"manual parking credit");
        h.succeed();
    }
    @GameTest(template="pad") public static void crookedReverse(GameTestHelper h) {
        var driver=player(h); Rig r=rig(h,driver);
        r.drive(FORWARD,90); r.drive(PARK,30);
        double from=r.travelled();
        r.drive(REVERSE,90); r.drive(REVERSE|LEFT,15); r.drive(PARK,15);
        h.assertTrue(r.t().parked() && from-r.travelled()>11 && Math.abs(r.t().body().pose().bend())>5,
            "expected an angled stop "+r.t().body());
        h.assertTrue(!done(driver,"reverse"),"angled parking earned a straight reverse");
        h.succeed();
    }
    @GameTest(template="pad") public static void blockedReverse(GameTestHelper h) {
        var driver=player(h); Rig r=rig(h,driver);
        r.drive(FORWARD,90); r.drive(PARK,30);
        double from=r.travelled();
        r.row(6,1,Blocks.STONE); r.row(6,2,Blocks.STONE);
        r.drive(REVERSE,200); r.drive(PARK,5);
        h.assertTrue(r.t().parked() && from-r.travelled()>11 && r.travelled()>5,"expected automatic wall stop");
        h.assertTrue(!done(driver,"reverse"),"wall stop followed by handbrake counted as parking");
        h.succeed();
    }
    @GameTest(template="pad") public static void litNightDrive(GameTestHelper h) {
        var p=player(h); Rig r=rig(h,p);
        var level=h.getLevel(); long time=level.getDayTime();
        try {
            level.setDayTime(6000); level.updateSkyBrightness();
            r.drive(FORWARD|LIGHT,3); r.drive(PARK,6);
            h.assertTrue(!done(p,"night"),"daylight lights");
            level.setDayTime(18000); level.updateSkyBrightness();
            r.drive(PARK,2);
            h.assertTrue(!done(p,"night"),"parked headlights");
            r.drive(FORWARD|LIGHT,3); r.drive(FORWARD,2);
            h.assertTrue(!done(p,"night"),"lights off at night");
            r.drive(FORWARD|LIGHT,2);
            h.assertTrue(done(p,"night"),"lit night travel");
        } finally { level.setDayTime(time); level.updateSkyBrightness(); }
        h.succeed();
    }
    @GameTest(template="pad") public static void fullHaulDistance(GameTestHelper h) {
        var p=player(h); Rig r=rig(h,p);
        var t=r.t();
        for (int i=0;i<162;i++) t.freight.cargo.setItem(i,crate(i));
        int gear=FORWARD;
        boolean brake=false;
        double distance=0;
        int restarts=0;
        for (int i=0;i<3600 && distance<201;i++) {
            double z=r.travelled();
            if (gear==FORWARD ? z>=19 : z<=4) brake=true;
            r.drive(brake ? PARK : gear,1);
            if (brake && t.parked()) { gear=gear==FORWARD?REVERSE:FORWARD; brake=false; }
            distance+=Math.abs(r.travelled()-z);
            if (distance<199.99) h.assertTrue(!done(p,"haul"),"short full haul at "+distance);
            if (t.parked() && distance>50 && restarts<2) {
                if (restarts==0) {
                    p.stopRiding(); t.publicDrive=true;
                    p=player(h);
                    p.setPos(t.body().at(2.4,2,0,false));
                    t.getParts()[0].interact(p,MAIN_HAND);
                    h.assertTrue(t.isDriver(p),"could not change drivers");
                    r=new Rig(t,p,r.pad());
                } else {
                    ItemStack last=t.freight.cargo.removeItem(161,1);
                    h.assertTrue(t.load()==161,"failed to unload");
                    t.freight.cargo.setItem(161,last);
                }
                restarts++;
                distance=0;
            }
        }
        h.assertTrue(restarts==2 && distance>=200 && done(p,"haul"),"missing full haul at "+distance);
        h.succeed();
    }
}
