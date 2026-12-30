package io.github.civinarriley.dayun;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import static java.lang.Math.*;

/** Single frontal contacts. Successful vanilla damage is a prerequisite for launch. */
final class Impact {
    private final Truck t;
    private final Map<LivingEntity, Integer> contacts=new HashMap<>();
    private int nextHurt;
    Impact(Truck t) { this.t=t; }
    void separate() {
        if (contacts.isEmpty()) return;
        Road.Body b=t.body();
        contacts.entrySet().removeIf(e -> !e.getKey().isAlive() || (t.tickCount>=e.getValue() && !b.hits(e.getKey().getBoundingBox().inflate(.1))));
    }
    void front(Road.Body old, Road.Body now, Player driver, double speed) {
        if (speed<6 || !t.isDriver(driver)) return;
        Vec3 a=old.at(Road.FRONT,0,0,false), b=now.at(Road.FRONT,0,0,false);
        AABB sweep=new AABB(a,b).inflate(1.55,.12,1.55).expandTowards(0,2.4,0);
        Road.Section cab=now.cab(), was=old.cab();
        for (LivingEntity e:t.level().getEntitiesOfClass(LivingEntity.class,sweep)) {
            if (t.hasPassenger(e) || !e.isAlive() || e.isSpectator() || contacts.containsKey(e) || e==driver) continue;
            if (e instanceof OwnableEntity own && own.getOwnerUUID()!=null) continue;
            if (e instanceof Player other) {
                if (!Dayun.PLAYER_IMPACT.get() || !t.getServer().isPvpAllowed() || !driver.canHarmPlayer(other)
                    || other.isCreative() || other.getAbilities().invulnerable) continue;
            } else if (!(e instanceof Enemy)) continue;
            double radius=e.getBbWidth()*.5;
            double s=was.forward(e.getX(),e.getZ()), next=cab.forward(e.getX(),e.getZ());
            if (s<Road.FRONT-.05 || next>Road.FRONT+radius || next<Road.FRONT-1
                || abs(cab.left(e.getX(),e.getZ()))>1.04+radius*.45) continue;
            Vec3 v=e.getDeltaMovement();
            if (s-next <= .025 || speed/20 <= v.z*cab.cos-v.x*cab.sin) continue;
            contacts.put(e,t.tickCount+20);
            double f=clamp((speed-6)/4,0,1);
            float amount=(float)(e instanceof Player ? 2+6*f : 4+20*f);
            if (e.hurt(t.damageSources().playerAttack(driver),amount)) {
                e.knockback(.7+1.35*f,cab.sin,-cab.cos);
                e.hurtMarked=true;
                if (e instanceof Enemy && !e.isAlive()) TruckTrigger.Action.IMPACT.fire(driver);
            }
        }
    }
    void crash(double speed) { if (speed>=4) damage((int)round(2+3*(speed-4))); }
    boolean hurt(DamageSource source,float amount) {
        if (t.level().isClientSide || !t.isAlive() || t.health()==0 || t.isInvulnerableTo(source) || t.tickCount<nextHurt) return false;
        if (source.is(DamageTypeTags.IS_EXPLOSION) || (source.getEntity() instanceof LivingEntity e && !t.hasPassenger(e))) {
            if (amount<=0 || !Float.isFinite(amount)) return false;
            nextHurt=t.tickCount+10;
            damage((int)ceil(min(100,amount)));
            return true;
        }
        return false;
    }
    void damage(int amount) {
        int before=t.health();
        t.setHealth(before-amount);
        Player p=t.driver();
        if (p!=null && (t.health()==0 || (before>25 && t.health()<=25))) t.hint(p,t.health()==0?"broken":"low");
    }
}
