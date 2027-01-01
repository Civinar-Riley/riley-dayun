package io.github.civinarriley.dayun;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.UUID;
import static java.lang.Math.*;

public final class Truck extends Entity {
    private static EntityDataAccessor<Integer> integer() { return SynchedEntityData.defineId(Truck.class, EntityDataSerializers.INT); }
    private static EntityDataAccessor<Float> decimal() { return SynchedEntityData.defineId(Truck.class, EntityDataSerializers.FLOAT); }
    private static final EntityDataAccessor<Integer> DRIVER=integer(), GUEST=integer(), STATE=integer(), LOAD=integer(), RANGE=integer(), HEALTH=integer();
    private static final EntityDataAccessor<Float> SPEED=decimal(), STEER=decimal(), BEND=decimal(), SLOPE=decimal(), REAR_SLOPE=decimal();
    static final int PARKED=1, BRAKE=2, LIGHTS=4, HORN=8, RUNNING=16, OPEN=32, LOCKED=64, POWER=128;
    private final TruckPart[] parts;
    final Drive drive = new Drive();
    private final TruckTrip trip = new TruckTrip();
    final Freight freight = new Freight(this);
    final Impact impact = new Impact(this);
    UUID owner;
    boolean publicDrive, publicCargo;
    private boolean headlights, running, creativeTrip;
    private int keys, lastInput=-20, noticeTick=-40, lastDriver=-1, exitId=-1;
    private int smooth;
    private double tx, ty, tz;
    private float targetYaw;
    float roll, rollOld, door, doorOld, bendVisual, oldBend, cabVisual, oldCab, boxVisual, oldBox;
    private boolean firstFrame = true;
    int recoveryDelay;

    public Truck(EntityType<? extends Truck> type, Level level) {
        super(type, level);
        parts = TruckPart.create(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        setNoGravity(true);
    }
    @Override public void setId(int id) {
        super.setId(id);
        if (parts!=null) for (int i=0;i<parts.length;i++) parts[i].setId(id+i+1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    // 1.21.1 uses this hook to transfer a lone rider's entire mount into their player save.
    // A shared truck and its cargo must always stay in the world's entity storage.
    @Override public boolean hasExactlyOnePlayerPassenger() { return false; }
    @Override public TruckPart[] getParts() { return parts; }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override public boolean canChangeDimensions(Level oldLevel, Level newLevel) { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canRide(Entity vehicle) { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 192*192; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(8,6,8); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DRIVER,-1).define(GUEST,-1).define(STATE,PARKED).define(LOAD,0).define(RANGE,0).define(HEALTH,100);
        b.define(SPEED,0F).define(STEER,0F).define(BEND,0F).define(SLOPE,0F).define(REAR_SLOPE,0F);
    }
    boolean state(int flag) { return (entityData.get(STATE) & flag) != 0; }
    public float speed() { return entityData.get(SPEED); }
    public float steer() { return entityData.get(STEER); }
    public int load() { return entityData.get(LOAD); }
    public int range() { return entityData.get(RANGE); }
    public int health() { return entityData.get(HEALTH); }
    void setHealth(int value) { entityData.set(HEALTH,clamp(value,0,100)); }
    void refreshFreight() {
        entityData.set(LOAD,freight.occupied);
        entityData.set(RANGE,(int)ceil(freight.range()));
        if (freight.occupied<freight.cargo.getContainerSize()) trip.unloaded();
    }
    boolean parked() { return drive.parked && drive.speed==0; }
    boolean owner(Player p) { return p.getUUID().equals(owner); }
    boolean mayDrive(Player p) { return owner(p) || publicDrive; }
    public boolean isDriver(Entity e) { return e!=null && e.getId()==entityData.get(DRIVER) && e.getVehicle()==this; }
    Player driver() {
        for (Entity e:getPassengers()) if (e instanceof Player p && isDriver(p) && p.isAlive() && !p.isSpectator()) return p;
        return null;
    }
    private Player guest() {
        int id=entityData.get(GUEST);
        if (id!=-1) for (Entity e:getPassengers())
            if (e.getId()==id && e instanceof Player p && p.isAlive() && !p.isSpectator()) return p;
        return null;
    }
    Road.Body body() {
        return new Road.Body(new Drive.Pose(getX(), getZ(), getYRot(), getYRot()-entityData.get(BEND)),getY(),entityData.get(SLOPE),entityData.get(REAR_SLOPE));
    }
    void position(Road.Body b) {
        setPos(b.pose().x(),b.y(),b.pose().z());
        setYRot((float)b.pose().yaw());
        entityData.set(BEND,(float)b.pose().bend());
        entityData.set(SLOPE,(float)b.cabSlope());
        entityData.set(REAR_SLOPE,(float)b.boxSlope());
        for (TruckPart part:parts) part.update(b);
    }
    void initialize(Road.Body b, Player p, ItemStack from) {
        owner=p.getUUID();
        freight.unpack(from);
        position(b);
        setOldPosAndRot();
    }
    void input(Player p,int value) {
        if (!isDriver(p) || !mayDrive(p) || p.isSpectator() || !p.isAlive()) return;
        if ((value & Drive.LIGHT)!=0 && (keys & Drive.LIGHT)==0) headlights=!headlights;
        keys=value & 255;
        lastInput=tickCount;
    }
    void requestExit(Entity e) {
        if (level().isClientSide) return;
        if (isDriver(e)) exitId=e.getId();
        else if (e instanceof Player p) hint(p,"stop");
    }
    void hint(Player p,String key) { p.displayClientMessage(Component.translatable("dayun."+key),true); }
    private void prompt(Player p, String key) {
        if (p!=null && tickCount-noticeTick>=35) { hint(p,key); noticeTick=tickCount; }
    }
    InteractionResult use(Player p,InteractionHand hand,TruckPart part) {
        if (p.isSpectator() || !isAlive() || p.isPassenger()) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!p.canInteractWithEntity(part.getBoundingBox(),1.0)) return InteractionResult.FAIL;
        var zone=part.zone;
        if (p.isShiftKeyDown() && zone!=TruckPart.Zone.TANK && owner(p)) {
            freight.manage(p); return InteractionResult.CONSUME;
        }
        switch (zone) {
            case DRIVER, GUEST -> {
                boolean left=zone==TruckPart.Zone.DRIVER;
                var seat=left ? DRIVER : GUEST;
                if (left && !mayDrive(p)) hint(p,"private");
                else if (entityData.get(seat)!=-1) hint(p,"taken");
                else if (drive.speed!=0) hint(p,"stop");
                else if (p.startRiding(this)) {
                    entityData.set(seat,p.getId());
                    if (left) { keys=0; exitId=-1; lastInput=tickCount; }
                    p.setYRot(getYRot()); p.setYHeadRot(getYRot()); p.setXRot(0);
                    positionRider(p);
                    TruckTrigger.Action.USE.fire(p);
                }
            }
            case REAR -> freight.open(p,part,false);
            case TANK -> freight.tank(p,part,hand);
            case BODY -> hint(p,"rear");
        }
        return InteractionResult.CONSUME;
    }
    @Override protected boolean canAddPassenger(Entity passenger) { return passenger instanceof Player && getPassengers().size()<2; }
    @Override protected void removePassenger(Entity e) {
        super.removePassenger(e);
        if (level().isClientSide) return;
        if (e.getId()==entityData.get(DRIVER)) {
            trip.driverLeft();
            lastDriver=e.getId(); entityData.set(DRIVER,-1); keys=0; running=false; exitId=-1;
        }
        if (e.getId()==entityData.get(GUEST)) { trip.guestLeft(); entityData.set(GUEST,-1); }
    }
    // Deliberately leave getControllingPassenger null. Vanilla clients must not move this vehicle.
    @Override protected void positionRider(Entity e, MoveFunction move) {
        double left=isDriver(e) ? .56 : -.56;
        Vec3 seat=body().at(2.38,left,.864,false);
        move.accept(e,seat.x,seat.y,seat.z);
        float delta=Mth.wrapDegrees(getYRot()-yRotO);
        if (abs(delta) < 15) {
            e.setYRot(e.getYRot()+delta); e.yRotO+=delta;
            e.setYHeadRot(e.getYHeadRot()+delta);
        }
        e.setYBodyRot(getYRot());
        e.fallDistance=0;
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity e) {
        double sign=e.getId()==lastDriver || isDriver(e) ? 1 : -1;
        Road.Body b=body();
        for (double side:new double[]{sign,-sign}) for (double along:new double[]{2.5,1.7,3.3,.7}) {
            for (double width:new double[]{1.94,2.7}) {
                Vec3 candidate=b.at(along,side*width,0,false);
                for (int dy:new int[]{0,1,-1}) {
                    BlockPos base=BlockPos.containing(candidate.add(0,.25+dy,0));
                    if (!level().hasChunkAt(base) || !level().getWorldBorder().isWithinBounds(base)) continue;
                    if (!level().getBlockState(base.below()).isFaceSturdy(level(),base.below(),net.minecraft.core.Direction.UP)) continue;
                    if (!level().getFluidState(base).isEmpty()) continue;
                    Vec3 pos=Vec3.atBottomCenterOf(base);
                    AABB a=e.getDimensions(e.getPose()).makeBoundingBox(pos);
                    if (!b.hits(a) && level().noCollision(e,a)) return pos;
                }
            }
        }
        return b.at(2.45,0,3.7,false);
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps) {
        tx=x;ty=y;tz=z;targetYaw=yaw;
        smooth=distanceToSqr(x,y,z)>64 ? 1 : 3;
    }
    private void animate() {
        if (smooth>0) {
            setPos(getX()+(tx-getX())/smooth,getY()+(ty-getY())/smooth,getZ()+(tz-getZ())/smooth);
            setYRot(getYRot()+Mth.wrapDegrees(targetYaw-getYRot())/smooth);
            smooth--;
        }
        oldBend=bendVisual; oldCab=cabVisual; oldBox=boxVisual; rollOld=roll; doorOld=door;
        float f=firstFrame ? 1 : .42F;
        bendVisual+=f*(entityData.get(BEND)-bendVisual);
        cabVisual+=f*(entityData.get(SLOPE)-cabVisual);
        boxVisual+=f*(entityData.get(REAR_SLOPE)-boxVisual);
        if (firstFrame) { oldBend=bendVisual; oldCab=cabVisual; oldBox=boxVisual; firstFrame=false; }
        double distance=hypot(getX()-xo,getZ()-zo);
        if (distance<.85 && speed()!=0) roll+=copySign((float)distance/.48F,speed());
        door=(float)Drive.approach(door,state(OPEN)?1:0,.1);
        Road.Body b=body();
        for (TruckPart part:parts) part.update(b);
    }
    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) { animate(); return; }
        if (recoveryDelay>0) recoveryDelay--;
        freight.tick();
        Player p=driver();
        boolean allowed=p!=null && mayDrive(p);
        boolean cut=!allowed || exitId!=-1 || tickCount-lastInput>10;
        if (cut) keys=0;
        // A disconnected creative driver's final braking distance still belongs to that trip.
        if (p!=null) creativeTrip=p.hasInfiniteMaterials();
        boolean locked=freight.locked();
        boolean hasFuel=creativeTrip || freight.range()>1e-7;
        boolean throttle=(keys & (Drive.FORWARD|Drive.REVERSE))!=0;
        if (throttle && (locked || health()==0 || !hasFuel)) prompt(p, locked?"loading":health()==0?"broken":"empty");
        boolean wasParked=drive.parked;
        double before=drive.speed;
        double distance=drive.tick(keys,load(),entityData.get(BEND),entityData.get(SLOPE),hasFuel,cut || locked || health()==0);
        if (drive.powered) running=true;
        if (drive.parked || !hasFuel || health()==0 || !allowed) running=false;
        if (distance!=0) moveRig(distance,p,creativeTrip,before);
        if (drive.parked) {
            creativeTrip=false;
            if (!wasParked) trip.parked(p,!cut && (keys & Drive.PARK)!=0,entityData.get(BEND));
        }
        if (drive.parked && p!=null && (!allowed || exitId==p.getId())) p.stopRiding();
        entityData.set(SPEED,(float)drive.speed);
        entityData.set(STEER,(float)drive.steer);
        int flags=(drive.parked ? PARKED:0) | (drive.braking && p!=null ? BRAKE:0) | (headlights?LIGHTS:0)
            | ((keys & Drive.HORN)!=0 && allowed ? HORN:0) | (running ? RUNNING:0) | (freight.open()?OPEN:0)
            | (locked ? LOCKED:0) | (drive.powered ? POWER:0);
        entityData.set(STATE,flags);
        impact.separate();
    }
    private void moveRig(double distance, Player p, boolean free, double before) {
        Road road=new Road(level(),this,position(),false);
        Road.Body start=body(), at=start;
        double resolution=distance<0 && abs(start.pose().bend())>40 ? .04 : .10;
        int count=max(1,(int)ceil(abs(distance)/resolution));
        double step=distance/count, accepted=0;
        for (int i=0;i<count;i++) {
            var next=at.pose().advance(step,drive.steer);
            if (abs(next.bend())>45 && abs(next.bend())>abs(at.pose().bend()) && step>0) next=at.pose().advance(step,0);
            var fitted=road.fit(next,at,false);
            if (fitted==null) break;
            accepted+=abs(step);
            at=fitted;
        }
        if (accepted>0) {
            position(at);
            if (!free) freight.travel(accepted,p);
            if (p!=null && mayDrive(p))
                trip.moved(p,guest(),copySign(accepted,distance),load()==freight.cargo.getContainerSize(),headlights);
            if (distance>0 && p!=null && mayDrive(p) && drive.speed>=6) impact.front(start,at,p,drive.speed);
        }
        if (road.problem!=Road.Obstacle.CLEAR) {
            trip.blocked();
            if (road.problem==Road.Obstacle.WALL || road.problem==Road.Obstacle.ENTITY) impact.crash(max(abs(before),abs(drive.speed)));
            prompt(p,"block."+road.problem.name().toLowerCase(Locale.ROOT));
            drive.stop(keys); running=false;
        }
    }
    @Override public boolean hurt(DamageSource source,float amount) { return impact.hurt(source,amount); }
    @Override protected void addAdditionalSaveData(CompoundTag n) {
        n.putInt("Format",1);
        if (owner!=null) n.putUUID("Owner",owner);
        n.putBoolean("Drive",publicDrive); n.putBoolean("Cargo",publicCargo); n.putBoolean("Lights",headlights);
        n.putFloat("Bend",entityData.get(BEND)); n.putFloat("Grade",entityData.get(SLOPE)); n.putFloat("RearGrade",entityData.get(REAR_SLOPE));
        n.putInt("Recovery",recoveryDelay);
        freight.save(n,true);
    }
    @Override protected void readAdditionalSaveData(CompoundTag n) {
        owner=n.hasUUID("Owner")?n.getUUID("Owner"):null;
        publicDrive=n.getBoolean("Drive"); publicCargo=n.getBoolean("Cargo"); headlights=n.getBoolean("Lights");
        entityData.set(BEND,clamp(n.getFloat("Bend"),-50F,50F));
        entityData.set(SLOPE,n.getFloat("Grade")); entityData.set(REAR_SLOPE,n.getFloat("RearGrade"));
        recoveryDelay=clamp(n.getInt("Recovery"),0,600);
        keys=0; running=false; creativeTrip=false; drive.stop(0);
        trip.driverLeft();
        entityData.set(STATE,PARKED | (headlights?LIGHTS:0));
        freight.load(n,true);
        for (TruckPart part:parts) part.update(body());
    }
}
