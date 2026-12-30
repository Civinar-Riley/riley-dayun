package io.github.civinarriley.dayun;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** Only the parent is saved and tracked. Local boxes are refreshed from the same pose as the renderer. */
final class TruckPart extends PartEntity<Truck> {
    enum Zone { DRIVER, GUEST, TANK, REAR, BODY }
    final Zone zone;
    private final double along, left, bottom, width, height, length;
    private final boolean rear;

    TruckPart(Truck truck, Zone zone, double along, double left, double bottom, double width, double height, double length, boolean rear) {
        super(truck);
        this.zone=zone;
        this.along=along;
        this.left=left;
        this.bottom=bottom;
        this.width=width;
        this.height=height;
        this.length=length;
        this.rear=rear;
    }
    static TruckPart[] create(Truck t) {
        return new TruckPart[]{
            new TruckPart(t,Zone.DRIVER,2.54, .62,.22,1.13,3.21,1.98,false),
            new TruckPart(t,Zone.GUEST,2.54,-.62,.22,1.13,3.21,1.98,false),
            new TruckPart(t,Zone.TANK,1.02, .91,.28,.53,.93,.96,false),
            new TruckPart(t,Zone.TANK,1.02,-.91,.28,.53,.93,.96,false),
            new TruckPart(t,Zone.REAR,-6.65,0,.38,2.36,3.24,.84,true),
            new TruckPart(t,Zone.BODY,-5.18,0,.45,2.26,3.14,2.06,true),
            new TruckPart(t,Zone.BODY,-3.13,0,.6,2.26,3.0,2.0,true),
            new TruckPart(t,Zone.BODY,-1.09,0,.87,2.26,2.73,2.01,true),
            new TruckPart(t,Zone.BODY,0,0,.05,2.1,1.0,1.0,false)
        };
    }
    void update(Road.Body body) {
        Vec3 p = body.at(along,left,bottom,rear);
        setPos(p);
        double angle=Math.toRadians(rear ? body.pose().trailer() : body.pose().yaw());
        double c=Math.abs(Math.cos(angle)),s=Math.abs(Math.sin(angle));
        double dx=(c*width+s*length)*.5, dz=(s*width+c*length)*.5;
        setBoundingBox(new AABB(p.x-dx,p.y,p.z-dz,p.x+dx,p.y+height,p.z+dz));
    }
    @Override public boolean isPickable() { return getParent().isAlive(); }
    @Override public boolean canBeCollidedWith() { return isPickable(); }
    @Override public boolean is(Entity e) { return e==this || e==getParent(); }
    @Override public boolean hurt(DamageSource damage, float amount) { return getParent().hurt(damage, amount); }
    @Override public ItemStack getPickResult() { return new ItemStack(Dayun.TRUCK.get()); }
    @Override public InteractionResult interact(Player player, InteractionHand hand) { return getParent().use(player,hand,this); }
    @Override public InteractionResult interactAt(Player player, Vec3 pos, InteractionHand hand) { return interact(player,hand); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
