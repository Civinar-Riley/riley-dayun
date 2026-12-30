package io.github.civinarriley.dayun;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import java.util.HashSet;
import java.util.Set;

/** Slots have stable physical indices. Only a visitor's 54-slot view is sent to that visitor. */
final class Freight {
    final Truck truck;
    final SimpleContainer cargo = new SimpleContainer(162);
    final SimpleContainer fuel = new SimpleContainer(1);
    private final Set<TruckMenu> visitors = new HashSet<>();
    private int closing;
    private double burning;
    int occupied;
    Freight(Truck t) {
        truck=t;
        cargo.addListener(c -> count());
        fuel.addListener(c -> truck.refreshFreight());
    }
    private void count() {
        occupied=0;
        for (ItemStack s:cargo.getItems()) if (!s.isEmpty()) occupied++;
        truck.refreshFreight();
    }
    static boolean accepts(ItemStack s) { return s.is(Items.COAL) || s.is(Items.CHARCOAL); }
    double range() { return burning + (accepts(fuel.getItem(0)) ? 200.0*fuel.getItem(0).getCount() : 0); }
    void travel(double amount, Player p) {
        double before=range();
        if (amount>burning + 1e-8 && accepts(fuel.getItem(0))) {
            fuel.removeItem(0,1);
            burning+=200;
        }
        burning=Math.max(0,burning-amount);
        if (burning<1e-7) burning=0;
        truck.refreshFreight();
        if (p!=null && before>=100 && range()<100) truck.hint(p,"reserve");
    }
    boolean open() { return visitors.stream().anyMatch(m -> m.mode==TruckMenu.CARGO); }
    boolean locked() { return closing>0 || !visitors.isEmpty(); }
    void visit(TruckMenu m) { if (m.mode!=TruckMenu.MANAGE) visitors.add(m); }
    void leave(TruckMenu m) {
        if (visitors.remove(m) && m.mode==TruckMenu.CARGO && !open()) closing=11;
    }
    void tick() {
        if (closing>0) closing--;
        if (!visitors.isEmpty()) for (TruckMenu m:Set.copyOf(visitors)) {
            Player p=m.viewer;
            if (p.containerMenu!=m || !m.stillValid(p)) {
                if (p.containerMenu==m && !p.isRemoved()) p.closeContainer();
                leave(m);
            }
        }
    }
    void tank(Player p, TruckPart part, InteractionHand hand) {
        if (!truck.mayDrive(p)) { truck.hint(p,"private"); return; }
        if (!truck.parked()) { truck.hint(p,"stop"); return; }
        ItemStack s=p.getItemInHand(hand);
        if (p.isShiftKeyDown() && s.is(Items.IRON_INGOT)) {
            if (truck.health()>=100) truck.hint(p,"sound");
            else {
                truck.setHealth(truck.health()+20);
                s.consume(1,p);
                TruckTrigger.Action.REPAIR.fire(p);
                p.displayClientMessage(Component.translatable("dayun.repaired",truck.health()),true);
            }
        } else open(p,part,true);
    }
    void open(Player p,TruckPart part,boolean tank) {
        if (!(tank ? truck.mayDrive(p) : truck.owner(p) || truck.publicCargo)) { truck.hint(p,"private"); return; }
        if (!truck.parked()) { truck.hint(p,"stop"); return; }
        show(p,part,tank ? TruckMenu.TANK : TruckMenu.CARGO);
    }
    void manage(Player p) { if (truck.owner(p)) show(p,null,TruckMenu.MANAGE); }
    private void show(Player p,TruckPart part,int mode) {
        var opened=p.openMenu(new SimpleMenuProvider((id,inv,who) -> new TruckMenu(id, inv, this, part, mode),
            Component.translatable("dayun.menu."+mode)),buf -> buf.writeVarInt(mode));
        if (opened.isPresent()) TruckTrigger.Action.USE.fire(p);
    }
    void pack(Player p) {
        if (!ready(p)) return;
        if (!cargo.isEmpty()) { truck.hint(p,"unload"); return; }
        int slot=p.getInventory().getFreeSlot();
        if (slot<0) { truck.hint(p,"no_slot"); return; }
        CompoundTag n=new CompoundTag();
        save(n,false);
        ItemStack out=new ItemStack(Dayun.TRUCK.get());
        out.set(DataComponents.CUSTOM_DATA,CustomData.of(n));
        p.getInventory().setItem(slot,out);
        p.getInventory().setChanged();
        truck.discard();
        TruckTrigger.Action.PACK.fire(p);
    }
    boolean ready(Player p) {
        if (!truck.isAlive() || !truck.owner(p) || !truck.parked() || truck.isVehicle() || locked()) {
            truck.hint(p,"busy"); return false;
        }
        return true;
    }
    void unpack(ItemStack stack) { load(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag(),false); }
    void save(CompoundTag n,boolean all) {
        if (all) ContainerHelper.saveAllItems(n,cargo.getItems(),truck.registryAccess());
        CompoundTag tank=new CompoundTag();
        ContainerHelper.saveAllItems(tank,fuel.getItems(),truck.registryAccess());
        n.put("Tank",tank);
        n.putDouble("Burning",burning);
        n.putInt("Health",truck.health());
    }
    void load(CompoundTag n,boolean all) {
        visitors.clear(); closing=0;
        fuel.clearContent(); cargo.clearContent();
        if (all) ContainerHelper.loadAllItems(n,cargo.getItems(),truck.registryAccess());
        ContainerHelper.loadAllItems(n.getCompound("Tank"),fuel.getItems(),truck.registryAccess());
        if (!accepts(fuel.getItem(0))) fuel.clearContent();
        burning=Math.clamp(n.getDouble("Burning"),0,200);
        truck.setHealth(n.contains("Health") ? n.getInt("Health") : 100);
        count();
    }
}
