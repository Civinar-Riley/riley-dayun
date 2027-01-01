package io.github.civinarriley.dayun;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import java.util.List;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.civinarriley.dayun.Drive.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

@GameTestHolder(Dayun.ID)
@PrefixGameTestTemplate(false)
public class TruckTests {
    record Rig(Truck t,Player p,BlockPos pad) {
        void drive(int keys,int ticks) {
            for (int i=0;i<ticks;i++) { t.input(p,keys); t.tick(); }
        }
        void row(int z, int dy, net.minecraft.world.level.block.Block block) {
            for (int x=-3;x<=3;x++) t.level().setBlock(pad.offset(x,dy,z),block.defaultBlockState(),2);
        }
        double travelled() { return t.getZ()-pad.getZ()-7.55; }
    }
    static String blockage(Truck t,int direction) {
        StringBuilder out=new StringBuilder(" health="+t.health()+" body="+t.body());
        for (double step:new double[]{.1,.05,.01}) {
            var road=new Road(t.level(),t,t.position(),false);
            road.fit(t.body().pose().advance(direction*step,t.steer()),t.body(),false);
            out.append(" next=").append(step).append(':').append(road.problem).append('@').append(road.blocked);
        }
        return out.toString();
    }
    static BlockPos pad(GameTestHelper h) {
        for (int y=2;y>=0;y--) {
            var pos=h.absolutePos(new BlockPos(24,y,1));
            if (h.getLevel().getBlockState(pos).is(Blocks.STONE)) return pos;
        }
        throw new AssertionError("missing test pad");
    }
    static boolean place(Player p,BlockPos pad) {
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(pad.above()),Direction.UP,pad,false);
        return Dayun.TRUCK.get().useOn(new UseOnContext(p,MAIN_HAND,hit)).consumesAction();
    }
    private static Rig rig(GameTestHelper h) {
        return rig(h,h.makeMockPlayer(GameType.SURVIVAL));
    }
    static Rig rig(GameTestHelper h,Player p) {
        BlockPos pad=pad(h);
        p.moveTo(Vec3.atBottomCenterOf(pad.above()).add(0,0,-2),0,0);
        p.setItemInHand(MAIN_HAND,new ItemStack(Dayun.TRUCK.get()));
        h.assertTrue(place(p,pad) && p.getMainHandItem().isEmpty(),"real placement failed at "+pad);
        var found=h.getLevel().getEntitiesOfClass(Truck.class,new AABB(pad).inflate(13));
        h.assertTrue(found.size()==1,"placement count "+found.size());
        var t=found.getFirst();
        t.freight.fuel.setItem(0,new ItemStack(Items.COAL,3));
        p.setPos(t.body().at(2.4,2,0,false));
        t.getParts()[0].interact(p,MAIN_HAND);
        h.assertTrue(t.isDriver(p),"left door seat");
        return new Rig(t,p,pad);
    }
    @GameTest(template="pad") public static void twoSeatsAndGate(GameTestHelper h) {
        Rig r=rig(h);
        Player guest=h.makeMockPlayer(GameType.SURVIVAL), third=h.makeMockPlayer(GameType.SURVIVAL);
        guest.setPos(r.t.body().at(2.4,-2,0,false)); third.setPos(guest.position());
        r.t.getParts()[1].interact(guest,MAIN_HAND); r.t.getParts()[1].interact(third,MAIN_HAND);
        h.assertTrue(guest.getVehicle()==r.t && !third.isPassenger() && r.t.getPassengers().size()==2,"guest seat occupancy");
        r.t.input(guest,FORWARD|RIGHT); r.t.tick();
        h.assertTrue(r.t.speed()==0 && r.t.getYRot()==0,"guest moved truck");
        for (int x:new int[]{-2,2}) for (int y=1;y<=4;y++) h.getLevel().setBlock(r.pad.offset(x,y,16),Blocks.STONE.defaultBlockState(),2);
        r.row(16,5,Blocks.STONE);
        r.drive(FORWARD,94);
        h.assertTrue(r.travelled()>20,"3x4 gate blocked "+r.travelled());
        r.p.stopRiding(); r.drive(0,42);
        h.assertTrue(r.t.driver()==null && r.t.parked() && guest.getVehicle()==r.t,"passenger took control");
        h.succeed();
    }
    @GameTest(template="pad") public static void brakeAndReverse(GameTestHelper h) {
        Rig r=rig(h); r.drive(FORWARD,90);
        h.assertTrue(Math.abs(r.t.speed()-18)<.0001,"top speed "+r.t.speed());
        r.drive(REVERSE,60);
        h.assertTrue(r.t.speed()==0 && Math.abs(r.travelled()-50.63)<.01,"held brake changed gear or wrong distance "+r.travelled());
        r.drive(0,1); r.drive(REVERSE|LEFT,55);
        h.assertTrue(r.t.speed()==-5 && r.t.body().at(-7,0,0,true).x>r.pad.getX()+1.5,"reverse left");
        h.succeed();
    }
    @GameTest(template="pad") public static void manualReverseLimit(GameTestHelper h) {
        Rig r=rig(h);
        r.drive(FORWARD,70); r.drive(PARK,26); r.drive(0,1);
        double before=r.travelled();
        r.drive(REVERSE|LEFT|MANUAL,120);
        double bend=r.t.body().pose().bend();
        h.assertTrue(bend>49 && bend<=LIMIT+.001 && r.t.parked() && r.travelled()<before-2,
            "manual reverse limit "+bend+" speed="+r.t.speed()+blockage(r.t,-1));
        h.assertTrue(r.t.health()==100,"angle stop damaged truck");
        r.drive(0,8); r.drive(FORWARD,30);
        h.assertTrue(r.t.speed()>0 && Math.abs(r.t.body().pose().bend())<bend-5,"cannot unfold after stop");
        h.succeed();
    }
    @GameTest(template="pad") public static void brushAndWall(GameTestHelper h) {
        Rig r=rig(h);
        // The trailer overlaps the side of the block by 0.08, within the 0.12 log allowance.
        var old=r.t.body();
        var pose=new Drive.Pose(r.t.getX()+.36,r.t.getZ(),0,0);
        var log=r.pad.offset(2,2,4);
        var level=h.getLevel();
        level.setBlock(log,Blocks.OAK_LOG.defaultBlockState(),2);
        Road road=new Road(level,r.t,r.t.position(),false);
        h.assertTrue(road.fit(pose,old,false)!=null,"shallow log contact blocked trailer");
        var deeper=new Drive.Pose(pose.x()+.08,pose.z(),0,0);
        h.assertTrue(road.fit(deeper,old,false)==null && road.problem==Road.Obstacle.WALL,"deep log contact ignored");
        level.setBlock(log,Blocks.STONE.defaultBlockState(),2);
        road=new Road(level,r.t,r.t.position(),false);
        h.assertTrue(road.fit(pose,old,false)==null && road.problem==Road.Obstacle.WALL,"stone received log allowance");
        level.setBlock(log,Blocks.AIR.defaultBlockState(),2);
        level.setBlock(r.pad.offset(2,2,10),Blocks.OAK_LOG.defaultBlockState(),2);
        road=new Road(level,r.t,r.t.position(),false);
        h.assertTrue(road.fit(pose,old,false)==null && road.problem==Road.Obstacle.WALL,"cab received log allowance");
        h.succeed();
    }
    @GameTest(template="pad") public static void slalomAndDock(GameTestHelper h) {
        Rig r=rig(h);
        var tree=r.pad.offset(0,1,19);
        for (int y=0;y<5;y++) h.getLevel().setBlock(tree.above(y),Blocks.OAK_LOG.defaultBlockState(),2);
        r.drive(FORWARD|LEFT,26);
        var turn=r.t.body();
        double front=turn.at(Road.FRONT,0,0,false).x, rear=turn.at(-Drive.DRAWBAR,0,0,true).x;
        h.assertTrue(front-rear>2 && turn.at(Road.TAIL,0,0,true).x<rear,"no inward cut or tail sweep");
        r.drive(FORWARD|RIGHT,19); r.drive(FORWARD,23); r.drive(PARK,30);
        h.assertTrue(r.t.parked() && r.t.health()==100 && r.travelled()>25 && h.getLevel().getBlockState(tree).is(Blocks.OAK_LOG),
            "tree blocked the S bend "+r.t.body());
        // Install a four-block-wide loading bay after the S bend, before backing into it.
        for (int z=14;z<=25;z++) for (int x:new int[]{1,6}) for (int y=1;y<=3;y++)
            h.getLevel().setBlock(r.pad.offset(x,y,z),Blocks.STONE.defaultBlockState(),2);
        r.drive(REVERSE,60); r.drive(PARK,14);
        var docked=r.t.body();
        var tail=docked.at(Road.TAIL,0,0,true);
        h.assertTrue(r.t.parked() && Math.abs(docked.pose().bend())<1 && Math.abs(r.t.getYRot())<2
            && tail.z-r.pad.getZ()>14 && tail.z-r.pad.getZ()<15 && Math.abs(tail.x-r.pad.getX()-3.5)<.4
            && r.t.health()==100,"missed bay "+docked);
        h.succeed();
    }
    @GameTest(template="pad") public static void stepsAndStop(GameTestHelper h) {
        Rig r=rig(h);
        for (int z=15;z<39;z++) r.row(z,1,Blocks.STONE);
        r.row(31,2,Blocks.STONE); r.row(31,3,Blocks.STONE);
        r.drive(FORWARD,120);
        h.assertTrue(r.t.getY()==r.pad.getY()+2 && r.travelled()>19.5 && r.travelled()<20.1,"step/wall "+r.travelled()+" height "+r.t.getY());
        int hp=r.t.health(); double left=r.t.freight.range();
        r.drive(FORWARD,30);
        h.assertTrue(hp<100 && hp==r.t.health() && left==r.t.freight.range(),"damage or fuel while blocked");
        r.drive(REVERSE,30);
        h.assertTrue(r.travelled()<19,"cannot back away");
        h.succeed();
    }
    @GameTest(template="pad") public static void tightClearance(GameTestHelper h) {
        Rig r=rig(h);
        r.row(14,4,Blocks.STONE);
        r.drive(FORWARD,70);
        h.assertTrue(r.travelled()<3.01 && r.t.parked(),"3 high lintel");
        r.row(14,4,Blocks.AIR);
        for (int x:new int[]{-1,2}) for (int y=1;y<=4;y++)
            h.getLevel().setBlock(r.pad.offset(x,y,15),Blocks.STONE.defaultBlockState(),2);
        r.drive(0,1); r.drive(FORWARD,50);
        h.assertTrue(r.travelled()<4 && r.t.parked(),"narrow gate");
        h.succeed();
    }
    @GameTest(template="pad") public static void closedDoorAndFlushWall(GameTestHelper h) {
        var level=h.getLevel(); var pad=pad(h);
        // A solid side wall leaves 0.2 blocks beside a straight cab. A lower beam must veto placement.
        for (int z=0;z<30;z++) for (int y=1;y<=4;y++) level.setBlock(pad.offset(2,y,z),Blocks.STONE.defaultBlockState(),2);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(Vec3.atBottomCenterOf(pad.above()).add(0,0,-2),0,0);
        p.setItemInHand(MAIN_HAND,new ItemStack(Dayun.TRUCK.get()));
        var beam=pad.offset(0,4,8);
        level.setBlock(beam,Blocks.STONE.defaultBlockState(),2);
        h.assertTrue(!place(p,pad) && p.getMainHandItem().is(Dayun.TRUCK.get()),"placed through beam");
        level.setBlock(beam,Blocks.AIR.defaultBlockState(),2);
        Rig r=rig(h);
        var base=pad.offset(0,1,17);
        var door=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH);
        level.setBlock(base,door,2);
        level.setBlock(base.above(),door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
        r.drive(FORWARD,80);
        h.assertTrue(r.t.parked() && r.travelled()>5 && r.travelled()<7 && level.getBlockState(base).is(Blocks.OAK_DOOR),
            "closed door "+r.travelled());
        r.drive(REVERSE,28);
        h.assertTrue(r.travelled()<5,"could not reverse away from door");
        h.succeed();
    }
    @GameTest(template="pad") public static void leavesWaterCliff(GameTestHelper h) {
        Rig r=rig(h);
        r.row(13,2,Blocks.OAK_LEAVES); r.row(14,1,Blocks.WATER);
        r.row(21,0,Blocks.AIR); r.row(21,-1,Blocks.AIR); r.row(21,-2,Blocks.AIR);
        r.drive(FORWARD,105);
        h.assertTrue(r.travelled()>9 && r.travelled()<11 && r.t.parked(),"gap or foliage "+r.travelled());
        h.assertTrue(h.getLevel().getBlockState(r.pad.offset(0,2,13)).is(Blocks.OAK_LEAVES),"leaves destroyed");
        h.succeed();
    }
    @GameTest(template="pad") public static void emptyHills(GameTestHelper h) { hills(h,false); }
    @GameTest(template="pad") public static void loadedHills(GameTestHelper h) { hills(h,true); }
    private static void hills(GameTestHelper h,boolean full) {
        Rig r=rig(h);
        if (full) for (int i=0;i<162;i++) r.t.freight.cargo.setItem(i,crate(i));
        var level=h.getLevel();
        var grass=r.pad.offset(0,1,12); var vine=r.pad.offset(1,2,13); var leaves=r.pad.offset(0,3,14);
        level.setBlock(grass.below(),Blocks.DIRT.defaultBlockState(),2);
        level.setBlock(grass,Blocks.SHORT_GRASS.defaultBlockState(),2);
        level.setBlock(vine.east(),Blocks.STONE.defaultBlockState(),2);
        level.setBlock(vine,Blocks.VINE.defaultBlockState().setValue(VineBlock.EAST,true),2);
        level.setBlock(leaves,Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
        h.assertTrue(level.getBlockState(grass).is(Blocks.SHORT_GRASS) && level.getBlockState(vine).is(Blocks.VINE)
            && level.getBlockState(leaves).is(Blocks.OAK_LEAVES),"missing vegetation before trip");
        for (int z=16;z<=27;z++) r.row(z,1,Blocks.STONE);
        for (int z=20;z<=23;z++) r.row(z,2,Blocks.STONE);
        for (int z=31;z<=34;z++) { r.row(z,-1,Blocks.STONE); r.row(z,0,Blocks.AIR); }
        r.row(40,1,Blocks.STONE); r.row(40,2,Blocks.STONE);
        boolean crest=false, ascent=false, descent=false, dip=false;
        for (int tick=0;tick<180;tick++) {
            r.drive(FORWARD,1);
            var at=r.t.body();
            ascent|=at.cabSlope()>0 && at.boxSlope()==0;
            crest|=r.t.getY()==r.pad.getY()+3;
            dip|=r.t.getY()==r.pad.getY();
            descent|=at.boxSlope()<0;
        }
        h.assertTrue(ascent && crest && descent && dip && r.t.getY()==r.pad.getY()+1 && r.travelled()>28.6
            && r.travelled()<29 && r.t.parked(),"hill profile "+r.travelled()+" y="+r.t.getY()+" full="+full);
        r.drive(0,2);
        for (int tick=0;tick<215 && r.travelled()>5;tick++) r.drive(REVERSE,1);
        r.drive(PARK,18);
        h.assertTrue(r.travelled()>=0 && r.travelled()<6 && r.t.getY()==r.pad.getY()+1 && r.t.parked(),
            "failed to reverse across hill "+r.travelled()+" full="+full);
        h.assertTrue(level.getBlockState(grass).is(Blocks.SHORT_GRASS) && level.getBlockState(vine).is(Blocks.VINE)
            && level.getBlockState(leaves).is(Blocks.OAK_LEAVES),"vegetation removed");
        h.assertTrue(r.t.load()==(full?162:0),"hill lost cargo");
        h.succeed();
    }
    @GameTest(template="pad") public static void bentReload(GameTestHelper h) {
        Rig r=rig(h); r.drive(FORWARD|LEFT,42); r.drive(PARK,20);
        double bend=r.t.body().pose().bend();
        h.assertTrue(Math.abs(bend)>12,"turn never developed "+bend);
        var saved=new CompoundTag(); r.t.saveWithoutId(saved);
        Truck t=new Truck(Dayun.TYPE.get(),h.getLevel()); t.load(saved);
        h.assertTrue(t.parked() && t.driver()==null && Math.abs(t.body().pose().bend()-bend)<.001,"bent save/load");
        h.assertTrue(t.getParts()[4].position().distanceTo(r.t.getParts()[4].position())<.002,"rear interaction position");
        h.assertTrue(Math.abs(t.freight.range()-r.t.freight.range())<.00001,"fractional coal");
        h.succeed();
    }
    @GameTest(template="pad") public static void blockedPlacement(GameTestHelper h) {
        var pad=pad(h);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(Vec3.atBottomCenterOf(pad.above()).add(0,0,-2),0,0);
        p.setItemInHand(MAIN_HAND,new ItemStack(Dayun.TRUCK.get()));
        h.getLevel().setBlock(pad.offset(0,2,7),Blocks.STONE.defaultBlockState(),2);
        h.assertTrue(!place(p,pad) && p.getMainHandItem().getCount()==1,"blocked placement consumed truck");
        h.getLevel().setBlock(pad.offset(0,2,7),Blocks.AIR.defaultBlockState(),2);
        h.assertTrue(place(p,pad) && p.getMainHandItem().isEmpty(),"clear pad refused placement");
        p.setItemInHand(MAIN_HAND,new ItemStack(Dayun.TRUCK.get()));
        h.assertTrue(!place(p,pad) && p.getMainHandItem().getCount()==1,"duplicate placement consumed another truck");
        h.assertTrue(h.getLevel().getEntitiesOfClass(Truck.class,new AABB(pad).inflate(13)).size()==1,"overlapping truck");
        h.succeed();
    }

    static ItemStack crate(int i) {
        ItemStack stack=new ItemStack(Items.SHULKER_BOX);
        stack.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(List.of(
            new ItemStack(Items.DIAMOND,1+i%64),new ItemStack(Items.EMERALD,1+i/64))));
        return stack;
    }
    static TruckMenu view(Rig r,Player p,int mode) {
        TruckPart part=r.t.getParts()[mode==TruckMenu.CARGO?4:2];
        p.setPos(part.position().add(0,0,-1));
        TruckMenu menu=new TruckMenu(4,p.getInventory(),r.t.freight,part,mode);
        p.containerMenu=menu;
        return menu;
    }
    @GameTest(template="pad") public static void threePages(GameTestHelper h) {
        Rig r=rig(h); r.p.stopRiding();
        var menu=view(r,r.p,TruckMenu.CARGO);
        for (int i=0;i<162;i++) r.t.freight.cargo.setItem(i,crate(i));
        for (int i:new int[]{0,53,54,107,108,161}) {
            h.assertTrue(menu.clickMenuButton(r.p,i/54),"change page");
            h.assertTrue(ItemStack.matches(menu.getSlot(i%54).getItem(),crate(i)),"wrong slot "+i);
        }
        h.assertTrue(!menu.clickMenuButton(r.p,3) && r.t.load()==162,"out of bounds");
        menu.clicked(53,0,ClickType.PICKUP,r.p);
        h.assertTrue(ItemStack.matches(menu.getCarried(),crate(161)) && r.t.load()==161,"carried stack");
        menu.clickMenuButton(r.p,0); menu.clickMenuButton(r.p,2);
        menu.clicked(53,0,ClickType.PICKUP,r.p);
        h.assertTrue(menu.getCarried().isEmpty() && r.t.load()==162,"page duplication");
        var n=new CompoundTag(); r.t.saveWithoutId(n);
        var t=new Truck(Dayun.TYPE.get(),h.getLevel()); t.load(n);
        for (int i=0;i<162;i++) h.assertTrue(ItemStack.matches(t.freight.cargo.getItem(i),crate(i)),"shulker mismatch "+i);
        h.assertTrue(!t.freight.locked() && t.parked() && t.load()==162,"visitor leak on reload");
        h.succeed();
    }
    @GameTest(template="pad") public static void loadAndUnloadEverySlot(GameTestHelper h) {
        Rig r=rig(h); r.p.stopRiding();
        var menu=view(r,r.p,TruckMenu.CARGO);
        var inventory=r.p.getInventory();
        // Stay on the first page while loading. The other pages must fill in physical order.
        for (int i=0;i<162;i++) {
            inventory.setItem(9,crate(i));
            menu.clicked(54,0,ClickType.QUICK_MOVE,r.p);
            h.assertTrue(inventory.getItem(9).isEmpty() && r.t.load()==i+1
                && ItemStack.matches(r.t.freight.cargo.getItem(i),crate(i)),"loading slot "+i);
        }
        inventory.setItem(9,crate(162));
        menu.clicked(54,0,ClickType.QUICK_MOVE,r.p);
        h.assertTrue(ItemStack.matches(inventory.removeItemNoUpdate(9),crate(162)),"overflow lost on full truck");
        for (int i=161;i>=0;i--) {
            if (i%54==53) h.assertTrue(menu.clickMenuButton(r.p,i/54),"page "+i/54);
            menu.clicked(i%54,0,ClickType.QUICK_MOVE,r.p);
            int slot=inventory.findSlotMatchingItem(crate(i));
            h.assertTrue(slot>=0 && ItemStack.matches(inventory.removeItemNoUpdate(slot),crate(i))
                && inventory.isEmpty() && r.t.load()==i && !menu.getSlot(i%54).hasItem(),"unloading slot "+i);
        }
        h.assertTrue(menu.getCarried().isEmpty() && r.t.freight.cargo.isEmpty(),"residual item");
        menu.removed(r.p);
        h.succeed();
    }
    @GameTest(template="pad") public static void loneRiderKeepsWorldStorage(GameTestHelper h) {
        Rig r=rig(h);
        r.t.freight.cargo.setItem(161,crate(161));
        h.assertTrue(r.t.countPlayerPassengers()==1 && r.t.shouldBeSaved(),"driver took truck out of world storage");
        r.p.stopRiding();
        var guest=h.makeMockPlayer(GameType.SURVIVAL);
        guest.setPos(r.t.body().at(2.4,-2,0,false));
        r.t.getParts()[1].interact(guest,MAIN_HAND);
        h.assertTrue(guest.getVehicle()==r.t && r.t.shouldBeSaved(),"passenger took truck out of world storage");
        var n=new CompoundTag();
        h.assertTrue(r.t.save(n),"world save failed");
        var copy=new Truck(Dayun.TYPE.get(),h.getLevel()); copy.load(n);
        h.assertTrue(copy.owner(r.p) && copy.driver()==null && !copy.isVehicle() && copy.parked()
            && ItemStack.matches(copy.freight.cargo.getItem(161),crate(161)),"orphaned seat or lost cargo");
        h.succeed();
    }
    @GameTest(template="pad") public static void quickMoveAndRace(GameTestHelper h) {
        Rig r=rig(h); r.p.stopRiding(); r.t.publicCargo=true;
        var second=h.makeMockPlayer(GameType.SURVIVAL);
        var a=view(r,r.p,0); var b=view(r,second,0);
        b.clickMenuButton(second,1);
        for (int i=0;i<54;i++) r.t.freight.cargo.setItem(i,crate(i));
        r.p.getInventory().setItem(9,new ItemStack(Items.IRON_INGOT,12));
        a.quickMoveStack(r.p,54);
        h.assertTrue(b.getSlot(0).getItem().getCount()==12 && a.page.get()==0,"spill to second page");
        a.clickMenuButton(r.p,1);
        a.quickMoveStack(r.p,0); b.quickMoveStack(second,0);
        h.assertTrue(r.p.getInventory().countItem(Items.IRON_INGOT)+second.getInventory().countItem(Items.IRON_INGOT)==12,"two viewers got same stack");
        for (int i=0;i<36;i++) r.p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
        a.clickMenuButton(r.p,0); a.quickMoveStack(r.p,0);
        h.assertTrue(ItemStack.matches(a.getSlot(0).getItem(),crate(0)),"full inventory lost item");
        r.t.publicCargo=false;
        h.assertTrue(!b.stillValid(second) && b.quickMoveStack(second,0).isEmpty(),"revocation");
        h.succeed();
    }
    @GameTest(template="pad") public static void lockAndRelease(GameTestHelper h) {
        Rig r=rig(h); r.t.publicCargo=true;
        var one=h.makeMockPlayer(GameType.SURVIVAL); var two=h.makeMockPlayer(GameType.SURVIVAL);
        var a=view(r,one,0); var b=view(r,two,0);
        r.drive(FORWARD,5); a.removed(one); r.drive(FORWARD,5);
        h.assertTrue(r.t.freight.open() && r.t.parked(),"unlocked with second viewer");
        two.setPos(r.t.position().add(15,0,15)); r.drive(FORWARD,1);
        h.assertTrue(!r.t.freight.open() && r.t.freight.locked(),"door must finish closing");
        r.drive(FORWARD,18);
        h.assertTrue(!r.t.freight.locked() && r.t.speed()==0,"stale throttle");
        r.drive(0,1);r.drive(FORWARD,4);
        h.assertTrue(r.t.speed()>0,"new input lost");
        h.succeed();
    }
    @GameTest(template="pad") public static void disconnectDuringLoading(GameTestHelper h) {
        Rig r=rig(h); r.t.publicCargo=true;
        var first=h.makeMockPlayer(GameType.SURVIVAL); var second=h.makeMockPlayer(GameType.SURVIVAL);
        var a=view(r,first,TruckMenu.CARGO); var b=view(r,second,TruckMenu.CARGO);
        r.t.freight.cargo.setItem(54,crate(54));
        h.assertTrue(b.clickMenuButton(second,1) && a.page.get()==0,"independent pages");
        r.drive(FORWARD,2); first.discard(); r.drive(FORWARD,2);
        h.assertTrue(!a.stillValid(first) && r.t.freight.open() && r.t.parked(),"first disconnect unlocked freight");
        r.t.publicCargo=false; r.drive(FORWARD,1);
        h.assertTrue(!r.t.freight.open() && r.t.freight.locked() && second.containerMenu!=b,"revoked menu open");
        b.clicked(0,0,ClickType.PICKUP,second);
        r.drive(FORWARD,16);
        h.assertTrue(r.t.parked() && !r.t.freight.locked() && b.getCarried().isEmpty()
            && ItemStack.matches(r.t.freight.cargo.getItem(54),crate(54)),"stale input or cargo loss");
        r.drive(0,1); r.drive(FORWARD,4);
        h.assertTrue(r.t.speed()>0,"fresh input blocked");
        h.succeed();
    }
    @GameTest(template="pad") public static void coalOnRoad(GameTestHelper h) { driveTank(h,Items.COAL); }
    @GameTest(template="pad") public static void charcoalOnRoad(GameTestHelper h) { driveTank(h,Items.CHARCOAL); }
    private static void driveTank(GameTestHelper h,Item fuel) {
        Rig r=rig(h);
        r.t.freight.fuel.setItem(0,new ItemStack(fuel));
        r.drive(PARK,40);
        h.assertTrue(r.t.freight.range()==200 && !r.t.freight.fuel.isEmpty(),"burned fuel while parked");
        // Shuttle along the pad without teleportation. Count actual wheel travel in both directions.
        double distance=0;
        int gear=FORWARD;
        boolean stopping=false;
        for (int i=0;i<1600 && r.t.freight.range()>0;i++) {
            double z=r.travelled();
            if (gear==FORWARD ? z>=19 : z<=4) stopping=true;
            r.drive(stopping ? PARK : gear,1);
            distance+=Math.abs(r.travelled()-z);
            if (stopping && r.t.parked()) { gear=gear==FORWARD?REVERSE:FORWARD; stopping=false; }
        }
        h.assertTrue(r.t.freight.fuel.isEmpty() && r.t.freight.range()==0 && Math.abs(distance-200)<.5,
            "range at fuel exhaustion "+fuel+" "+distance);
        double from=r.travelled();
        r.drive(gear,450);
        double coast=Math.abs(r.travelled()-from);
        h.assertTrue(coast>0 && r.t.speed()==0 && !r.t.state(Truck.RUNNING|Truck.POWER),"coasting or empty restart "+coast);
        System.out.println("DAYUN ROAD "+fuel+" to empty="+distance+" coast="+coast);
        h.succeed();
    }
    @GameTest(template="pad") public static void fuelAndPack(GameTestHelper h) {
        Rig r=rig(h); r.p.stopRiding();
        var m=view(r,r.p,1);
        h.assertTrue(!m.getSlot(0).mayPlace(new ItemStack(Items.COAL_BLOCK)) && m.getSlot(0).mayPlace(new ItemStack(Items.CHARCOAL)),"fuel filter");
        m.removed(r.p);
        for (var item:List.of(Items.COAL,Items.CHARCOAL)) {
            r.t.freight.fuel.setItem(0,new ItemStack(item));
            for (int i=0;i<400;i++) r.t.freight.travel(.5,r.p);
            h.assertTrue(r.t.freight.range()==0 && r.t.freight.fuel.isEmpty(),"fuel not 200");
        }
        r.t.freight.fuel.setItem(0,new ItemStack(Items.CHARCOAL,6)); r.t.freight.travel(.215,r.p);
        r.t.setHealth(0); r.t.freight.cargo.setItem(161,crate(161)); r.t.freight.pack(r.p);
        h.assertTrue(!r.t.isRemoved(),"packed with cargo");
        r.t.freight.cargo.clearContent();
        for (int i=0;i<36;i++) r.p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        r.t.freight.pack(r.p); h.assertTrue(!r.t.isRemoved(),"packed with full inventory");
        r.p.getInventory().setItem(4,ItemStack.EMPTY); r.t.freight.pack(r.p);
        ItemStack packed=r.p.getInventory().getItem(4);
        h.assertTrue(r.t.isRemoved() && packed.is(Dayun.TRUCK.get()),"packing failed");
        var fresh=new Truck(Dayun.TYPE.get(),h.getLevel()); fresh.initialize(r.t.body(),r.p,packed);
        h.assertTrue(fresh.health()==0 && Math.abs(fresh.freight.range()-1199.785)<.00001,"packing repaired or refilled");
        r.p.setShiftKeyDown(true); r.p.setItemInHand(MAIN_HAND,new ItemStack(Items.IRON_INGOT,7));
        r.p.setPos(fresh.getParts()[2].position());
        for (int i=0;i<7;i++) fresh.getParts()[2].interact(r.p,MAIN_HAND);
        h.assertTrue(fresh.health()==100 && r.p.getMainHandItem().getCount()==2,"repair count");
        h.succeed();
    }
    @GameTest(template="pad",timeoutTicks=250) public static void packedTruckAcrossDimensions(GameTestHelper h) {
        Rig r=rig(h); r.p.stopRiding();
        r.t.setHealth(43); r.t.freight.travel(.375,r.p);
        r.t.freight.pack(r.p);
        h.assertTrue(r.t.isRemoved(),"failed to pack in overworld");
        var server=h.getLevel().getServer();
        var destinations=List.of(server.getLevel(Level.NETHER),server.getLevel(Level.END));
        var base=new BlockPos(8,200,2);
        var chunk=new ChunkPos(base);
        for (var level:destinations) {
            level.getChunkSource().addRegionTicket(TicketType.PORTAL,chunk,2,base);
            // GameTest ticks can outrun generation of the neighbors needed for entity ticking.
            for (int x=-2;x<=2;x++) for (int z=-2;z<=2;z++) level.getChunk(chunk.x+x,chunk.z+z);
        }
        h.startSequence().thenWaitUntil(() -> {
            for (var level:destinations) h.assertTrue(level.isPositionEntityTicking(base) && level.areEntitiesLoaded(chunk.toLong()),
                "waiting for destination "+level.dimension().location());
        }).thenExecute(() -> {
            try {
                ItemStack packed=r.p.getInventory().removeItemNoUpdate(0);
                for (var level:destinations) packed=placeAndPack(h,level,base,r.p,packed);
            } finally {
                for (var level:destinations) level.getChunkSource().removeRegionTicket(TicketType.PORTAL,chunk,2,base);
            }
        }).thenSucceed();
    }
    private static ItemStack placeAndPack(GameTestHelper h,ServerLevel level,BlockPos base,Player player,ItemStack packed) {
        var dimension=level.dimension();
        var floor=BlockPos.betweenClosed(base.offset(-1,0,0),base.offset(1,0,11));
        for (var pos:floor) h.assertTrue(level.isEmptyBlock(pos),"occupied test platform "+pos);
        var owner=new FakePlayer(level,player.getGameProfile());
        owner.moveTo(Vec3.atBottomCenterOf(base.above()).add(0,0,-2),0,0);
        owner.setItemInHand(MAIN_HAND,packed);
        Truck placed=null;
        try {
            for (var pos:floor) level.setBlock(pos,Blocks.STONE.defaultBlockState(),2);
            h.assertTrue(packed.is(Dayun.TRUCK.get()) && place(owner,base) && owner.getMainHandItem().isEmpty(),
                "failed to place packed truck in "+dimension.location());
            var found=level.getEntitiesOfClass(Truck.class,new AABB(base).inflate(12));
            h.assertTrue(found.size()==1,"truck count in "+dimension.location()+" = "+found.size());
            placed=found.getFirst();
            h.assertTrue(placed.owner(owner) && placed.health()==43 && placed.parked() && placed.load()==0
                && placed.freight.fuel.getItem(0).getCount()==2 && Math.abs(placed.freight.range()-599.625)<.00001,
                "state lost in "+dimension.location());
            owner.setPos(placed.body().at(2.4,2,0,false));
            placed.freight.pack(owner);
            h.assertTrue(placed.isRemoved() && owner.getInventory().countItem(Dayun.TRUCK.get())==1,"repack failed");
            return owner.getInventory().removeItemNoUpdate(0);
        } finally {
            if (placed!=null && !placed.isRemoved()) placed.discard();
            for (var pos:floor) level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
    }
    @GameTest(template="pad") public static void rescueNeedsSafeGround(GameTestHelper h) {
        Rig r=rig(h);
        r.t.freight.pack(r.p);
        h.assertTrue(!r.t.isRemoved(),"packed while occupied");
        r.p.stopRiding();
        var menu=view(r,r.p,TruckMenu.CARGO);
        r.t.freight.pack(r.p);
        h.assertTrue(!r.t.isRemoved(),"packed while loading");
        menu.removed(r.p); r.drive(0,12);
        var origin=r.t.position(); double range=r.t.freight.range();
        for (int i=0;i<162;i++) r.t.freight.cargo.setItem(i,crate(i));
        r.t.freight.pack(r.p);
        h.assertTrue(!r.t.isRemoved(),"packed a full truck");
        for (int z=0;z<=13;z++) { r.row(z,0,Blocks.AIR); r.row(z,-1,Blocks.AIR); }
        Recovery.attempt(r.t,r.p);
        h.assertTrue(r.t.recoveryDelay==0 && origin.equals(r.t.position()) && h.getLevel().getEntity(r.t.getUUID())==r.t,
            "unsafe recovery moved or removed truck");
        for (int z=0;z<=13;z++) r.row(z,0,Blocks.STONE);
        Recovery.attempt(r.t,r.p);
        h.assertTrue(r.t.recoveryDelay==600 && origin.distanceTo(r.t.position())==1 && r.t.freight.range()==range
            && r.p.getInventory().isEmpty() && r.t.load()==162,"loaded short recovery");
        for (int i=0;i<162;i++) h.assertTrue(ItemStack.matches(r.t.freight.cargo.getItem(i),crate(i)),"recovery slot "+i);
        h.succeed();
    }
    @GameTest(template="pad") public static void fullTruckAndRescue(GameTestHelper h) {
        Rig r=rig(h);
        for (int i=0;i<162;i++) r.t.freight.cargo.setItem(i,crate(i));
        r.drive(FORWARD|RIGHT,41); r.drive(PARK,25);
        h.assertTrue(Math.abs(r.t.body().pose().bend())>10,"did not turn loaded");
        Recovery.attempt(r.t,r.p); h.assertTrue(r.t.recoveryDelay==0,"rescued with driver");
        r.p.stopRiding(); double remaining=r.t.freight.range(); r.t.setHealth(0);
        Recovery.attempt(r.t,r.p);
        h.assertTrue(Math.abs(r.t.body().pose().bend())<.01 && r.t.recoveryDelay==600,"recovery did not straighten");
        h.assertTrue(r.t.load()==162 && r.t.health()==0 && remaining==r.t.freight.range(),"recovery changed condition");
        h.succeed();
    }
    @GameTest(template="pad") public static void breakdownAndRepair(GameTestHelper h) {
        Rig r=rig(h);
        r.t.setHealth(12); r.t.freight.cargo.setItem(161,crate(161));
        r.row(35,1,Blocks.STONE); r.row(35,2,Blocks.STONE);
        r.drive(FORWARD,128);
        h.assertTrue(r.t.parked() && r.t.health()==0 && !r.t.state(Truck.RUNNING),"wall did not disable truck");
        double z=r.travelled(), range=r.t.freight.range();
        r.drive(REVERSE,30);
        h.assertTrue(r.travelled()==z && range==r.t.freight.range(),"broken truck moved");
        r.p.stopRiding();
        var menu=view(r,r.p,TruckMenu.CARGO);
        h.assertTrue(menu.clickMenuButton(r.p,2) && ItemStack.matches(menu.getSlot(53).getItem(),crate(161)),"broken cargo");
        Recovery.attempt(r.t,r.p);
        h.assertTrue(r.t.recoveryDelay==0,"rescued with active viewer");
        menu.removed(r.p); r.drive(0,12);
        Recovery.attempt(r.t,r.p);
        h.assertTrue(r.t.recoveryDelay==600 && r.t.health()==0 && r.t.freight.range()==range && r.t.load()==1,"broken rescue");
        CompoundTag tag=new CompoundTag(); r.t.saveWithoutId(tag);
        Truck copy=new Truck(Dayun.TYPE.get(),h.getLevel()); copy.load(tag);
        h.assertTrue(copy.health()==0 && copy.recoveryDelay==600 && ItemStack.matches(copy.freight.cargo.getItem(161),crate(161)),"reload repaired truck");
        r.p.setShiftKeyDown(true); r.p.setItemInHand(MAIN_HAND,new ItemStack(Items.IRON_INGOT,6));
        r.p.setPos(r.t.getParts()[2].position());
        for (int i=0;i<6;i++) r.t.getParts()[2].interact(r.p,MAIN_HAND);
        h.assertTrue(r.t.health()==100 && r.p.getMainHandItem().getCount()==1 && r.t.freight.range()==range,"repair bill");
        h.succeed();
    }
    @GameTest(template="pad") public static void frontImpact(GameTestHelper h) {
        var driver=AdvancementTests.player(h);
        Rig r=rig(h,driver);
        var z=EntityType.ZOMBIE.create(h.getLevel());
        z.setNoAi(true); z.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
        z.setPos(r.t.body().at(29,0,0,false)); h.getLevel().addFreshEntity(z);
        var cow=EntityType.COW.create(h.getLevel()); cow.setNoAi(true); cow.setPos(r.t.body().at(28,0,0,false)); h.getLevel().addFreshEntity(cow);
        var villager=EntityType.VILLAGER.create(h.getLevel()); villager.setNoAi(true); villager.setPos(r.t.body().at(25,0,0,false)); h.getLevel().addFreshEntity(villager);
        var wolf=EntityType.WOLF.create(h.getLevel()); wolf.tame(r.p); wolf.setNoAi(true);
        wolf.setPos(r.t.body().at(26,0,0,false)); h.assertTrue(h.getLevel().addFreshEntity(wolf),"missing pet");
        float petHealth=wolf.getHealth();
        r.drive(FORWARD,70);
        h.assertTrue(!AdvancementTests.done(driver,"impact"),"earned impact before the kill");
        r.drive(FORWARD,10);
        h.assertTrue(z.isDeadOrDying(),"full-speed zombie survived HP="+z.getHealth());
        h.assertTrue(AdvancementTests.done(driver,"impact"),"missing hostile impact");
        h.assertTrue(wolf.getHealth()==petHealth && wolf.getDeltaMovement().lengthSqr()==0,"pet hit");
        h.assertTrue(cow.getHealth()==cow.getMaxHealth() && villager.getHealth()==villager.getMaxHealth(),"protected mob damaged");
        h.succeed();
    }
    private static void harmlessContact(GameTestHelper h,Rig r,Vec3 pos,int keys,int ticks,String scenario) {
        var target=EntityType.ZOMBIE.create(h.getLevel());
        target.setNoAi(true); target.setPos(pos);
        h.assertTrue(h.getLevel().addFreshEntity(target) && !r.t.body().hits(target.getBoundingBox()),"invalid setup: "+scenario);
        r.drive(keys,ticks);
        h.assertTrue(r.t.body().hits(target.getBoundingBox()),"missed target: "+scenario);
        h.assertTrue(target.getHealth()==target.getMaxHealth() && target.getDeltaMovement().lengthSqr()==0,"hit: "+scenario);
        target.discard();
    }
    @GameTest(template="pad") public static void lowSpeedSideAndUnoccupied(GameTestHelper h) {
        Rig r=rig(h);
        harmlessContact(h,r,r.t.body().at(4.65,0,0,false),FORWARD,25,"slow front");
        r.drive(FORWARD,55);
        harmlessContact(h,r,r.t.body().at(4.25,1.27,0,false),FORWARD,4,"glancing side");
        r.p.stopRiding();
        harmlessContact(h,r,r.t.body().at(4.25,0,0,false),0,3,"driverless braking");
        h.assertTrue(r.t.speed()>6 && r.t.driver()==null,"driverless speed");
        h.succeed();
    }
    @GameTest(template="pad") public static void reverseAndTailSwing(GameTestHelper h) {
        Rig r=rig(h);
        r.drive(FORWARD,64);
        // Just clear of the straight trailer. Its outside corner sweeps across the target when turning.
        harmlessContact(h,r,r.t.body().at(-2.75,-1.54,0,true),FORWARD|LEFT,6,"tail swing");
        h.assertTrue(r.t.speed()>6,"tail swing speed");
        r.drive(PARK,26); r.drive(0,1);
        harmlessContact(h,r,r.t.body().at(-8.05,0,0,true),REVERSE,35,"reverse");
        h.assertTrue(r.t.speed()<0,"not reversing");
        h.succeed();
    }
    @GameTest(template="pad") public static void fullLoadStepsAndDeepWater(GameTestHelper h) {
        Rig r=rig(h);
        for (int i=0;i<162;i++) r.t.freight.cargo.setItem(i,crate(i));
        for (int z=15;z<39;z++) r.row(z,1,Blocks.STONE);
        for (int z=32;z<=35;z++) { r.row(z,2,Blocks.WATER); r.row(z,3,Blocks.WATER); }
        r.drive(FORWARD,155);
        h.assertTrue(r.t.getY()==r.pad.getY()+2 && r.travelled()>20.6 && r.travelled()<22.3 && r.t.parked(),
            "full load step or deep water "+r.travelled());
        h.assertTrue(r.t.health()==100 && r.t.load()==162,"water stop damaged truck");
        h.succeed();
    }
    @GameTest(template="pad") public static void protectedPlayers(GameTestHelper h) {
        Rig r=rig(h);
        var server=h.getLevel().getServer();
        boolean pvp=server.isPvpAllowed(), enabled=Dayun.PLAYER_IMPACT.get();
        var board=h.getLevel().getScoreboard();
        var team=board.addPlayerTeam("dayun_trial");
        team.setAllowFriendlyFire(false);
        var target=h.makeMockPlayer(GameType.SURVIVAL);
        target.setPos(r.t.body().at(4,0,0,false));
        h.assertTrue(h.getLevel().addFreshEntity(target),"missing player target");
        var old=r.t.body();
        var next=new Road.Body(old.pose().advance(.5,0),old.y(),0,0);
        try {
            for (int i=0;i<5;i++) {
                server.setPvpAllowed(i!=0);
                Dayun.PLAYER_IMPACT.set(i!=1);
                if (i==2) board.addPlayerToTeam(target.getScoreboardName(),team);
                if (i==3) board.removePlayerFromTeam(target.getScoreboardName());
                target.getAbilities().invulnerable=i==3;
                r.t.impact.front(old,next,r.p,i==4?5.99:10);
                h.assertTrue(target.getHealth()==target.getMaxHealth() && target.getDeltaMovement().lengthSqr()==0,
                    "protected player hit in case "+i);
            }
            r.t.impact.front(old,next,r.p,10);
            h.assertTrue(target.getMaxHealth()-target.getHealth()==8 && target.getDeltaMovement().z>0,
                "legal hit damage or direction "+target.getHealth()+" velocity="+target.getDeltaMovement());
            target.invulnerableTime=0;
            r.t.impact.front(old,next,r.p,10);
            h.assertTrue(target.getMaxHealth()-target.getHealth()==8,"repeat contact");
        } finally {
            target.discard();
            server.setPvpAllowed(pvp);
            Dayun.PLAYER_IMPACT.set(enabled);
            board.removePlayerTeam(team);
        }
        h.succeed();
    }
    @GameTest(template="pad") public static void portalAndReverseFuel(GameTestHelper h) {
        Rig r=rig(h);
        r.row(20,2,Blocks.NETHER_PORTAL);
        r.drive(FORWARD,97);
        double d=r.travelled();
        h.assertTrue(d>8.7 && d<9.1 && r.t.parked() && r.t.health()==100,"portal entry "+d);
        double left=r.t.freight.range();
        r.drive(0,5); r.drive(REVERSE,35); r.drive(PARK,20);
        h.assertTrue(r.t.parked() && r.travelled()<d-2 && Math.abs(left-r.t.freight.range()-(d-r.travelled()))<.001,
            "reverse mileage or parking");
        h.succeed();
    }
    @GameTest(template="pad") public static void revokedDriver(GameTestHelper h) {
        Rig r=rig(h); r.p.stopRiding();
        var guest=h.makeMockPlayer(GameType.SURVIVAL);
        guest.setPos(r.t.body().at(2.4,2,0,false));
        r.t.getParts()[0].interact(guest,MAIN_HAND);
        h.assertTrue(!guest.isPassenger(),"private driver seat");
        r.t.publicDrive=true;
        r.t.getParts()[0].interact(guest,MAIN_HAND);
        for (int i=0;i<60;i++) { r.t.input(guest,FORWARD|HORN); r.t.tick(); }
        h.assertTrue(r.t.speed()>5 && r.t.state(Truck.HORN),"granted driver seat");
        r.t.publicDrive=false;
        for (int i=0;i<30;i++) { r.t.input(guest,FORWARD|HORN); r.t.tick(); }
        h.assertTrue(r.t.parked() && !guest.isPassenger() && !r.t.state(Truck.HORN|Truck.RUNNING),"revoked driver still moving");
        h.succeed();
    }
    private static void craft(GameTestHelper h,Player p,Item expected,Item... items) {
        var inv=p.getInventory();
        var menu=new CraftingMenu(1,inv,ContainerLevelAccess.create(h.getLevel(),pad(h)));
        for (int k=0;k<9;k++) {
            int slot=inv.findSlotMatchingItem(new ItemStack(items[k]));
            h.assertTrue(slot>=0,"missing ingredient "+items[k]+" for "+expected);
            menu.getSlot(k+1).set(inv.removeItem(slot,1));
        }
        var result=menu.getSlot(0).getItem();
        h.assertTrue(result.is(expected) && result.getCount()==1,"wrong output "+result);
        menu.clicked(0,0,ClickType.PICKUP,p);
        h.assertTrue(menu.getCarried().is(expected) && inv.add(menu.getCarried()),"missing crafted part "+expected);
        p.inventoryMenu.broadcastChanges();
        for (int k=0;k<=9;k++) h.assertTrue(!menu.getSlot(k).hasItem(),"unconsumed ingredient "+k);
    }
    @GameTest(template="pad") public static void survivalRecipes(GameTestHelper h) {
        var p=AdvancementTests.player(h);
        var inv=p.getInventory();
        var c=Items.COAL; var i=Items.IRON_INGOT; var b=Items.IRON_BLOCK; var w=Items.WHITE_WOOL; var s=Items.CHEST;
        for (ItemStack stack:List.of(new ItemStack(i,64),new ItemStack(c,15),new ItemStack(Items.CHARCOAL,5),
            new ItemStack(w,6),new ItemStack(s,3),new ItemStack(Items.GLASS,2),new ItemStack(Items.REDSTONE),new ItemStack(Items.FURNACE)))
            h.assertTrue(inv.add(stack),"initial supplies");
        var a=Dayun.AXLE.get(); var cab=Dayun.CAB.get(); var trailer=Dayun.TRAILER.get();
        for (int n=0;n<4;n++) craft(h,p,b,i,i,i,i,i,i,i,i,i);
        h.assertTrue(!AdvancementTests.done(p,"root"),"iron alone opened the truck tab");
        for (int n=0;n<5;n++) craft(h,p,a,c,i,Items.CHARCOAL,i,i,i,c,i,c);
        h.assertTrue(AdvancementTests.done(p,"root") && !AdvancementTests.done(p,"parts"),"five axles counted as three parts");
        craft(h,p,cab,w,w,w,Items.GLASS,Items.REDSTONE,Items.GLASS,b,Items.FURNACE,b);
        h.assertTrue(!AdvancementTests.done(p,"parts"),"missing trailer");
        craft(h,p,trailer,w,w,w,s,s,s,b,i,b);
        h.assertTrue(AdvancementTests.done(p,"parts") && !AdvancementTests.done(p,"assembly"),"parts or early assembly");
        craft(h,p,Dayun.TRUCK.get(),cab,i,trailer,a,i,a,a,a,a);
        h.assertTrue(AdvancementTests.done(p,"assembly"),"missing assembly advancement");
        int slot=inv.findSlotMatchingItem(new ItemStack(Dayun.TRUCK.get()));
        h.assertTrue(slot>=0 && inv.removeItem(slot,1).is(Dayun.TRUCK.get()) && inv.isEmpty(),"leftover parts or materials");
        h.succeed();
    }
}
