package io.github.civinarriley.dayun;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class TruckMenu extends AbstractContainerMenu {
    static final int CARGO=0, TANK=1, MANAGE=2;
    final int mode;
    private final Freight stock;
    private final TruckPart part;
    final Player viewer;
    final DataSlot page = DataSlot.standalone(), used=DataSlot.standalone(), range=DataSlot.standalone(),
        condition=DataSlot.standalone(), access=DataSlot.standalone();

    TruckMenu(int id,Inventory inv,RegistryFriendlyByteBuf data) { this(id,inv,null,null,data.readVarInt()); }
    TruckMenu(int id,Inventory inv,Freight stock,TruckPart part,int mode) {
        super(Dayun.MENU.get(),id);
        this.mode=mode;
        this.stock=stock;
        this.part=part;
        viewer=inv.player;
        addDataSlot(page); addDataSlot(used); addDataSlot(range); addDataSlot(condition); addDataSlot(access);
        if (mode==CARGO) {
            SimpleContainer visible=stock==null ? new SimpleContainer(54) : new PageView();
            for (int i=0;i<54;i++) addSlot(new Slot(visible,i,10+i%9*18,31+i/9*18));
        } else if (mode==TANK) {
            addSlot(new Slot(stock==null?new SimpleContainer(1):stock.fuel,0,16,40) {
                @Override public boolean mayPlace(ItemStack stack) { return Freight.accepts(stack); }
            });
        }
        if (mode!=MANAGE) {
            int top=mode==CARGO?157:92;
            for (int i=0;i<27;i++) addSlot(new Slot(inv,i+9,10+i%9*18,top+i/9*18));
            for (int i=0;i<9;i++) addSlot(new Slot(inv,i,10+i*18,top+58));
        }
        if (stock!=null) { stock.visit(this); refresh(); }
    }
    private final class PageView extends SimpleContainer {
        PageView() { super(54); }
        private int at(int i) { return i+54*page.get(); }
        @Override public ItemStack getItem(int i) { return stock.cargo.getItem(at(i)); }
        @Override public ItemStack removeItem(int i,int n) { return stock.cargo.removeItem(at(i),n); }
        @Override public ItemStack removeItemNoUpdate(int i) { return stock.cargo.removeItemNoUpdate(at(i)); }
        @Override public void setItem(int i,ItemStack s) { stock.cargo.setItem(at(i),s); }
        @Override public void setChanged() { stock.cargo.setChanged(); }
    }
    private void refresh() {
        Truck t=stock.truck;
        used.set(t.load()); range.set(t.range()); condition.set(t.health());
        access.set((t.publicDrive?1:0) | (t.publicCargo?2:0));
    }
    @Override public void broadcastChanges() { if (stock!=null) refresh(); super.broadcastChanges(); }
    @Override public boolean stillValid(Player p) {
        if (stock==null) return true;
        Truck t=stock.truck;
        if (p!=viewer || !p.isAlive() || p.isRemoved() || p.isSpectator() || !t.isAlive() || p.level()!=t.level()) return false;
        if (mode==MANAGE) {
            if (!t.owner(p)) return false;
            for (TruckPart hit:t.getParts()) if (hit.getBoundingBox().distanceToSqr(p.getEyePosition())<=36) return true;
            return false;
        }
        return t.parked() && part!=null && part.getBoundingBox().distanceToSqr(p.getEyePosition())<=36
            && (mode==CARGO ? t.owner(p) || t.publicCargo : t.mayDrive(p));
    }
    @Override public boolean clickMenuButton(Player p,int button) {
        if (stock==null || !stillValid(p)) return false;
        if (mode==CARGO && button>=0 && button<3) {
            page.set(button); refresh(); broadcastFullState(); return true;
        }
        if (mode!=MANAGE) return false;
        Truck t=stock.truck;
        switch (button) {
            case 0 -> t.publicDrive=!t.publicDrive;
            case 1 -> t.publicCargo=!t.publicCargo;
            case 2 -> { p.closeContainer(); Recovery.attempt(t,p); }
            case 3 -> { p.closeContainer(); stock.pack(p); }
            default -> { return false; }
        }
        if (button<2) { stock.tick(); broadcastChanges(); }
        return true;
    }
    @Override public void clicked(int i,int button,ClickType type,Player p) {
        if (mode==MANAGE || !stillValid(p)) return;
        // Compare the server's stock around this player's click. Other viewers also get slot updates.
        if (stock==null) { super.clicked(i,button,type,p); return; }
        int before=stock.occupied;
        ItemStack fuel=mode==TANK ? stock.fuel.getItem(0).copy() : ItemStack.EMPTY;
        super.clicked(i,button,type,p);
        if (mode==TANK) {
            var after=stock.fuel.getItem(0);
            if (Freight.accepts(after) && (!after.is(fuel.getItem()) || after.getCount()>fuel.getCount()))
                TruckTrigger.Action.FUEL.fire(p);
        } else if (stock.occupied>before) {
            TruckTrigger.Action.LOAD.fire(p);
            if (stock.occupied==stock.cargo.getContainerSize()) TruckTrigger.Action.FULL.fire(p);
        }
    }
    @Override public ItemStack quickMoveStack(Player p,int i) {
        if (mode==MANAGE || !stillValid(p) || i<0 || i>=slots.size()) return ItemStack.EMPTY;
        Slot slot=slots.get(i);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack=slot.getItem(), before=stack.copy();
        int n=mode==CARGO?54:1;
        if (i<n) moveItemStackTo(stack,n,slots.size(),true);
        else if (mode==TANK) { if (Freight.accepts(stack)) moveItemStackTo(stack,0,1,false); }
        else {
            moveItemStackTo(stack,0,n,false);
            if (stock!=null && !stack.isEmpty()) fillRest(stack);
        }
        if (stack.getCount()==before.getCount()) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(p,stack);
        return before;
    }
    private void fillRest(ItemStack stack) {
        // Never expose the other pages to a client. Merge matching components, then use free slots.
        for (int d=1;d<=2;d++) for (int phase=0;phase<2;phase++) {
            int offset=((page.get()+d)%3)*54;
            for (int i=offset;i<offset+54 && !stack.isEmpty();i++) {
                ItemStack old=stock.cargo.getItem(i);
                if (phase==0 && ItemStack.isSameItemSameComponents(old,stack)) {
                    int take=Math.min(stack.getCount(),old.getMaxStackSize()-old.getCount());
                    if (take>0) { old.grow(take); stack.shrink(take); stock.cargo.setChanged(); }
                } else if (phase==1 && old.isEmpty()) stock.cargo.setItem(i,stack.split(Math.min(64,stack.getCount())));
            }
        }
    }
    @Override public void removed(Player p) {
        super.removed(p);
        if (stock!=null) stock.leave(this);
    }
}
