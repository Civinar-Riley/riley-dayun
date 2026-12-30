package io.github.civinarriley.dayun;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Locale;

public final class TruckItem extends Item {
    public TruckItem() { super(new Item.Properties().stacksTo(1)); }
    record Placement(Road.Body target, Road.Obstacle issue, net.minecraft.core.BlockPos blocked) {}
    static Placement plan(Level level, Player player, BlockHitResult hit) {
        double yaw = Math.round(player.getYRot()/22.5)*22.5;
        Vec3 tail = Vec3.atBottomCenterOf(hit.getBlockPos()).with(net.minecraft.core.Direction.Axis.Y,hit.getLocation().y);
        double r=Math.toRadians(yaw);
        // Leave half a block between the clicked pad edge and the back doors.
        Vec3 center = tail.add(-Math.sin(r)*7.05,0,Math.cos(r)*7.05);
        var p = new Drive.Pose(center.x,center.z,yaw,yaw);
        var preview = new Road.Body(p,center.y,0,0);
        Road road = new Road(level,null,center,true);
        road.fit(p,preview,true);
        return new Placement(preview,road.problem,road.blocked);
    }
    static Component message(Road.Obstacle issue) { return Component.translatable("dayun.block."+issue.name().toLowerCase(Locale.ROOT)); }
    @Override public InteractionResult useOn(UseOnContext c) {
        Player p=c.getPlayer();
        if (p==null || p.isSpectator() || c.getClickedFace()!=Direction.UP) return InteractionResult.FAIL;
        Level level=c.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        var plan=plan(level,p,new BlockHitResult(c.getClickLocation(),c.getClickedFace(),c.getClickedPos(),c.isInside()));
        if (plan.issue!=Road.Obstacle.CLEAR) {
            p.displayClientMessage(message(plan.issue),true); return InteractionResult.FAIL;
        }
        for (int i=0;i<=11;i++) {
            var pos=net.minecraft.core.BlockPos.containing(plan.target.at(Math.min(3.55,i-7.05),0,0,false));
            if (!level.mayInteract(p,pos) || !p.mayUseItemAt(pos,Direction.UP,c.getItemInHand())) return InteractionResult.FAIL;
        }
        Truck truck = new Truck(Dayun.TYPE.get(),level);
        truck.initialize(plan.target,p,c.getItemInHand());
        if (!level.addFreshEntity(truck)) return InteractionResult.FAIL;
        c.getItemInHand().consume(1,p);
        TruckTrigger.Action.USE.fire(p);
        return InteractionResult.CONSUME;
    }
}
