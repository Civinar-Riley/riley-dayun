package io.github.civinarriley.dayun;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.inventory.ClickType;
import java.util.List;
import java.util.Arrays;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.civinarriley.dayun.Drive.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

@GameTestHolder(Dayun.ID)
@PrefixGameTestTemplate(false)
public class TruckTests {
    private record Rig(Truck t,Player p,BlockPos pad) {
        void drive(int keys,int ticks) {
            for (int i=0;i<ticks;i++) { t.input(p,keys); t.tick(); }
        }
        void row(int z, int dy, net.minecraft.world.level.block.Block block) {
            for (int x=-3;x<=3;x++) t.level().setBlock(pad.offset(x,dy,z),block.defaultBlockState(),2);
        }
        double travelled() { return t.getZ()-pad.getZ()-7.55; }
    }
    private static BlockPos pad(GameTestHelper h) {
        for (int y=2;y>=0;y--) {
            var pos=h.absolutePos(new BlockPos(14,y,1));
            if (h.getLevel().getBlockState(pos).is(Blocks.STONE)) return pos;
        }
        throw new AssertionError("missing test pad");
    }
    private static boolean place(Player p,BlockPos pad) {
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(pad.above()),Direction.UP,pad,false);
        return Dayun.TRUCK.get().useOn(new UseOnContext(p,MAIN_HAND,hit)).consumesAction();
    }
    private static Rig rig(GameTestHelper h) {
        BlockPos pad=pad(h);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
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
        Rig r=rig(h); r.drive(FORWARD,100);
        h.assertTrue(Math.abs(r.t.speed()-10)<.0001,"top speed "+r.t.speed());
        r.drive(REVERSE,60);
        h.assertTrue(r.t.speed()==0 && Math.abs(r.travelled()-35)<.01,"held brake changed gear or wrong distance "+r.travelled());
        r.drive(0,1); r.drive(REVERSE|LEFT,55);
        h.assertTrue(r.t.speed()==-3 && r.t.body().at(-7,0,0,true).x>r.pad.getX()+1.5,"reverse left");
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
        for (int y=1;y<=4;y++) h.getLevel().setBlock(r.pad.offset(-1,y,15),Blocks.STONE.defaultBlockState(),2);
        r.drive(0,1); r.drive(FORWARD,50);
        h.assertTrue(r.travelled()<4 && r.t.parked(),"narrow gate");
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
        h.succeed();
    }

    static ItemStack crate(int i) {
        ItemStack stack=new ItemStack(Items.SHULKER_BOX);
        stack.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(List.of(
            new ItemStack(Items.DIAMOND,1+i%64),new ItemStack(Items.EMERALD,1+i/64))));
        return stack;
    }
    private static TruckMenu view(Rig r,Player p,int mode) {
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
    @GameTest(template="pad") public static void frontImpact(GameTestHelper h) {
        Rig r=rig(h);
        var z=EntityType.ZOMBIE.create(h.getLevel());
        z.setNoAi(true); z.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
        z.setPos(r.t.body().at(29,0,0,false)); h.getLevel().addFreshEntity(z);
        var cow=EntityType.COW.create(h.getLevel()); cow.setNoAi(true); cow.setPos(r.t.body().at(28,0,0,false)); h.getLevel().addFreshEntity(cow);
        var villager=EntityType.VILLAGER.create(h.getLevel()); villager.setNoAi(true); villager.setPos(r.t.body().at(25,0,0,false)); h.getLevel().addFreshEntity(villager);
        r.drive(FORWARD,105);
        h.assertTrue(z.isDeadOrDying(),"full-speed zombie survived HP="+z.getHealth());
        h.assertTrue(cow.getHealth()==cow.getMaxHealth() && villager.getHealth()==villager.getMaxHealth(),"protected mob damaged");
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
    private static ItemStack craft(GameTestHelper h,net.minecraft.world.item.Item... items) {
        var input=CraftingInput.of(3,3,Arrays.stream(items).map(ItemStack::new).toList());
        var recipe=h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,h.getLevel()).orElseThrow();
        return recipe.value().assemble(input,h.getLevel().registryAccess());
    }
    @GameTest(template="pad") public static void survivalRecipes(GameTestHelper h) {
        var c=Items.COAL; var i=Items.IRON_INGOT; var b=Items.IRON_BLOCK; var w=Items.WHITE_WOOL; var s=Items.CHEST;
        var a=craft(h,c,i,Items.CHARCOAL,i,i,i,c,i,c).getItem();
        var cab=craft(h,w,w,w,Items.GLASS,Items.REDSTONE,Items.GLASS,b,Items.FURNACE,b).getItem();
        var trailer=craft(h,w,w,w,s,s,s,b,i,b).getItem();
        h.assertTrue(craft(h,cab,i,trailer,a,i,a,a,a,a).is(Dayun.TRUCK.get()),"assembly");
        h.succeed();
    }
}
