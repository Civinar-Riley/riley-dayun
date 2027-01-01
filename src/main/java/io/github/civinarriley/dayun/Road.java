package io.github.civinarriley.dayun;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import static java.lang.Math.*;

/** Two oriented footprints share the hitch. Holds collision shapes for one short sweep only. */
final class Road {
    static final double FRONT = 3.55, TAIL = -7.05, HEIGHT = 3.65, HALF = 1.30;
    static final double EPS = 0.0001;
    enum Obstacle { CLEAR, WALL, GROUND, WATER, CHUNK, ENTITY, BORDER, ANGLE, PORTAL }
    record Body(Drive.Pose pose, double y, double cabSlope, double boxSlope) {
        double floor(double s, boolean rear) { return y + s * (rear ? boxSlope : cabSlope); }
        Vec3 at(double s, double left, double height, boolean rear) {
            return new Vec3(pose.xAt(s, left, rear), floor(s, rear) + height, pose.zAt(s, left, rear));
        }
        Section cab() { return new Section(this, false, -0.55, FRONT, HALF); }
        Section box() { return new Section(this, true, TAIL, 0.12, 1.22); }
        boolean hits(AABB a) { return cab().intersects(a) || box().intersects(a); }
    }

    static final class Section {
        final Body body;
        final boolean rear;
        final double lo, hi, width, half, cx, cz, sin, cos, extentX, extentZ;
        Section(Body b, boolean rear, double lo, double hi, double width) {
            this.body = b;
            this.rear = rear;
            this.lo = lo;
            this.hi = hi;
            this.width = width;
            half = (hi - lo) / 2;
            double angle = toRadians(rear ? b.pose.trailer() : b.pose.yaw());
            sin = sin(angle);
            cos = cos(angle);
            cx = b.pose.xAt((hi + lo) / 2, 0, rear);
            cz = b.pose.zAt((hi + lo) / 2, 0, rear);
            extentX = abs(cos) * width + abs(sin) * half;
            extentZ = abs(sin) * width + abs(cos) * half;
        }
        AABB bounds() {
            double a = body.floor(lo, rear), b = body.floor(hi, rear);
            return new AABB(cx - extentX, min(a,b), cz - extentZ, cx + extentX, max(a,b) + HEIGHT, cz + extentZ);
        }
        double forward(double x, double z) { return (z - body.pose.z()) * cos - (x - body.pose.x()) * sin; }
        double left(double x, double z) { return (x - body.pose.x()) * cos + (z - body.pose.z()) * sin; }
        boolean overlaps(double x, double z, double hx, double hz, double trim) {
            double dx = x - cx, dz = z - cz;
            // Separating axes of the road grid and the rotated truck body.
            return abs(dx) < extentX + hx - abs(cos) * trim - EPS && abs(dz) < extentZ + hz - abs(sin) * trim - EPS
                && abs(dx * cos + dz * sin) < width - trim + abs(cos) * hx + abs(sin) * hz - EPS
                && abs(dz * cos - dx * sin) < half + abs(cos) * hz + abs(sin) * hx - EPS;
        }
        boolean intersects(AABB a) {
            double x = (a.minX + a.maxX) / 2, z = (a.minZ + a.maxZ) / 2;
            double floor = body.floor(clamp(forward(x,z), lo, hi), rear);
            return a.maxY > floor + EPS && a.minY < floor + HEIGHT - EPS && overlaps(x,z,a.getXsize()/2,a.getZsize()/2,0);
        }
        boolean overlaps(Section other) {
            return bounds().intersects(other.bounds()) && alongAxes(other) && other.alongAxes(this);
        }
        private boolean alongAxes(Section o) {
            double c = abs(cos * o.cos + sin * o.sin), s = abs(sin * o.cos - cos * o.sin);
            double x = o.cx - cx, z = o.cz - cz;
            return abs(x * cos + z * sin) < width + o.width * c + o.half * s - EPS
                && abs(z * cos - x * sin) < half + o.half * c + o.width * s - EPS;
        }
    }

    private record Shape(AABB box, boolean log) {}
    private static final class Column {
        final List<Shape> solids = new ArrayList<>(4);
        int bottom=Integer.MAX_VALUE, top=Integer.MIN_VALUE;
        double water = -Double.MAX_VALUE;
        Obstacle error = Obstacle.CLEAR;
    }
    private final Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();
    private final double[] cabTrack = new double[(int)ceil(FRONT/.49)+3];
    private final double[] boxTrack = new double[(int)ceil(-TAIL/.49)+2];
    private final Level world;
    private final Truck self;
    private final int origin;
    private int bottom, top;
    private final boolean strict;
    private final List<Entity> nearby;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    Obstacle problem = Obstacle.CLEAR;
    BlockPos blocked;

    Road(Level world, Truck self, Vec3 center, boolean strict) {
        this.world = world;
        this.self = self;
        this.strict = strict;
        origin = Mth.floor(center.y);
        bottom=origin-5; top=origin+8;
        nearby = world.getEntities(self, new AABB(center, center).inflate(19, 9, 19),
            e -> !e.isSpectator() && e.isAlive() && (e instanceof Truck || (strict && (e instanceof LivingEntity || e.canBeCollidedWith()) && !(e instanceof TruckPart))));
    }

    private Column column(int x, int z) {
        long k = ((long)x << 32) | (z & 0xffffffffL);
        Column c = columns.get(k);
        if (c != null && c.bottom<=bottom && c.top>=top) return c;
        if (c == null) { c = new Column(); columns.put(k,c); }
        cursor.set(x,origin,z);
        if (!world.hasChunkAt(cursor)) c.error = Obstacle.CHUNK;
        else if (!world.getWorldBorder().isWithinBounds(cursor)) c.error = Obstacle.BORDER;
        if (c.error != Obstacle.CLEAR) return c;
        for (int y = bottom; y <= top; y++) {
            if (y>=c.bottom && y<=c.top) continue;
            BlockState state = world.getBlockState(cursor.set(x,y,z));
            if (state.isAir() || state.is(BlockTags.LEAVES) || state.is(Blocks.VINE)) continue;
            if (state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY)) {
                if (y >= origin && y < origin + 4) c.error = Obstacle.PORTAL;
                continue;
            }
            if (state.getFluidState().is(FluidTags.WATER)) c.water = max(c.water, y + 1);
            if (state.getFluidState().is(FluidTags.LAVA) && y >= origin && y < origin + 4) c.error = Obstacle.WATER;
            var shape = state.getCollisionShape(world, cursor);
            if (shape.isEmpty()) continue;
            boolean log = state.is(BlockTags.LOGS);
            if (shape == net.minecraft.world.phys.shapes.Shapes.block()) {
                c.solids.add(new Shape(new AABB(x,y,z,x+1,y+1,z+1),log));
            } else for (AABB bb : shape.toAabbs()) c.solids.add(new Shape(bb.move(x,y,z),log));
        }
        c.bottom=min(c.bottom,bottom); c.top=max(c.top,top);
        return c;
    }

    private boolean fail(Obstacle type, double x, double y, double z) {
        if (problem == Obstacle.CLEAR) {
            problem = type;
            blocked = BlockPos.containing(x,y,z);
        }
        return false;
    }

    private double support(double x, double z, double expected) {
        Column col = column(Mth.floor(x), Mth.floor(z));
        if (col.error != Obstacle.CLEAR) { fail(col.error,x,expected,z); return expected; }
        double floor = Double.NEGATIVE_INFINITY;
        for (Shape shape : col.solids) {
            AABB a = shape.box;
            if (a.maxY <= expected + 1 + EPS && a.maxY >= expected - 1 - EPS
                && x >= a.minX - EPS && x <= a.maxX + EPS && z >= a.minZ - EPS && z <= a.maxZ + EPS) floor = max(floor, a.maxY);
        }
        if (!Double.isFinite(floor)) {
            fail(col.water >= expected ? Obstacle.WATER : Obstacle.GROUND, x,expected-1,z);
            return expected;
        }
        // An internal block face is not a surface: otherwise consecutive samples in
        // one column could climb through a two-block wall one buried face at a time.
        for (Shape shape : col.solids) {
            AABB a=shape.box;
            if (a.minY <= floor + EPS && a.maxY > floor + EPS
                && x >= a.minX - EPS && x <= a.maxX + EPS && z >= a.minZ - EPS && z <= a.maxZ + EPS) {
                fail(Obstacle.WALL,x,floor,z);
                return expected;
            }
        }
        if (col.water > floor + 1 + EPS) fail(Obstacle.WATER,x,floor+1,z);
        return floor;
    }

    private double axle(Drive.Pose p, double s, boolean rear, double expected) {
        double a = support(p.xAt(s,0.9,rear), p.zAt(s,0.9,rear), expected);
        double b = support(p.xAt(s,-0.9,rear), p.zAt(s,-0.9,rear), expected);
        if (abs(a-b) > 1 + EPS) fail(Obstacle.GROUND,p.xAt(s,0,rear),expected,p.zAt(s,0,rear));
        return max(a,b);
    }

    /** Moving and placement use identical geometry. A fresh placement also needs a continuous flat pad. */
    Body fit(Drive.Pose p, Body prior, boolean flat) {
        problem = Obstacle.CLEAR;
        blocked = null;
        if (abs(p.bend()) > Drive.LIMIT + EPS) { fail(Obstacle.ANGLE,p.x(),prior.y,p.z()); return null; }
        // Include the pitched trailer's low wheels and high roof. A fixed band
        // around the hitch loses the road after five consecutive uphill steps.
        bottom=Mth.floor(min(prior.y,min(prior.floor(FRONT,false),prior.floor(TAIL,true))))-5;
        top=Mth.ceil(max(prior.y,max(prior.floor(FRONT,false),prior.floor(TAIL,true)))+HEIGHT)+3;
        double y = axle(p,0,false,prior.y);
        double front = axle(p,2.7,false,prior.floor(2.7,false));
        double rear = axle(p,-Drive.DRAWBAR,true,prior.floor(-Drive.DRAWBAR,true));
        if (problem != Obstacle.CLEAR) return null;
        if (flat && (abs(y-prior.y)>EPS || abs(front-y)>EPS || abs(rear-y)>EPS)) {
            fail(Obstacle.GROUND,p.x(),y,p.z()); return null;
        }
        // A one-block lip at a grade change can add a block to the axle span.
        // The wheel-track walk below still rejects any individual taller face.
        if (abs(front-y)>ceil(2.7)+1+EPS || abs(rear-y)>ceil(Drive.DRAWBAR)+1+EPS) {
            fail(Obstacle.WALL,p.x(),y,p.z()); return null;
        }
        Body b = new Body(p,y,(front-y)/2.7,(y-rear)/Drive.DRAWBAR);
        Section cab=b.cab(), box=b.box();
        if (!clear(cab,flat) || !clear(box,flat)) return null;
        for (Entity e: nearby) {
            if (e == self || (self != null && self.hasPassenger(e))) continue;
            if (e instanceof Truck other) {
                Section c=other.body().cab(), t=other.body().box();
                if (!(cab.overlaps(c) || cab.overlaps(t) || box.overlaps(c) || box.overlaps(t))) continue;
            } else if (!b.hits(e.getBoundingBox())) continue;
            fail(Obstacle.ENTITY, e.getX(),e.getY(),e.getZ()); return null;
        }
        return b;
    }

    private boolean clear(Section s, boolean flat) {
        AABB bounds = s.bounds();
        if (bounds.maxY > world.getMaxBuildHeight() || bounds.minY < world.getMinBuildHeight())
            return fail(Obstacle.BORDER,s.cx,bounds.minY,s.cz);
        double[] track=s.rear ? boxTrack : cabTrack;
        int hitch=(int)ceil(-s.lo/.49);
        // Follow the road in steps shorter than half a block, including both
        // overhangs. Axle pitch cannot describe the stair treads around a crest.
        if (!flat) {
            track[hitch]=s.body.y;
            for (int i=hitch-1;i>=0;i--) {
                track[i]=axle(s.body.pose,s.lo*(hitch-i)/hitch,s.rear,track[i+1]);
                if (problem != Obstacle.CLEAR) return false;
            }
            for (int i=hitch+1;i<track.length;i++) {
                track[i]=axle(s.body.pose,s.hi*(i-hitch)/(track.length-hitch-1),s.rear,track[i-1]);
                if (problem != Obstacle.CLEAR) return false;
            }
        }
        for (int x=Mth.floor(bounds.minX); x<=Mth.floor(bounds.maxX); x++) {
            for (int z=Mth.floor(bounds.minZ); z<=Mth.floor(bounds.maxZ); z++) {
                if (!s.overlaps(x+0.5,z+0.5,0.5,0.5,0)) continue;
                Column col = column(x,z);
                double at=clamp(s.forward(x+.5,z+.5),s.lo,s.hi);
                double y = s.body.floor(at,s.rear);
                double sample=clamp(at<0?hitch*(1-at/s.lo):hitch+(track.length-hitch-1)*at/s.hi,0,track.length-1);
                int index=min((int)sample,track.length-2);
                double stepTop = flat ? y : track[index]+(track[index+1]-track[index])*(sample-index)+1;
                if (col.error != Obstacle.CLEAR) return fail(col.error,x,y,z);
                boolean supported = false;
                for (Shape shape : col.solids) {
                    AABB a=shape.box;
                    if (a.minY >= y + HEIGHT - EPS || a.maxY < y - 1 - EPS) continue;
                    double mx=(a.minX+a.maxX)/2, mz=(a.minZ+a.maxZ)/2;
                    if (!s.overlaps(mx,mz,a.getXsize()/2,a.getZsize()/2,0)) continue;
                    if (a.maxY <= stepTop + EPS) {
                        if (!flat || abs(a.maxY-y)<EPS) supported = true;
                        continue;
                    }
                    if (!flat && s.rear && shape.log && at > TAIL + 0.5 && at < -0.55
                        && !s.overlaps(mx,mz,a.getXsize()/2,a.getZsize()/2,0.12)) continue;
                    return fail(Obstacle.WALL, x,a.minY,z);
                }
                if (flat && !supported) return fail(Obstacle.GROUND,x,y-1,z);
            }
        }
        return true;
    }
}
