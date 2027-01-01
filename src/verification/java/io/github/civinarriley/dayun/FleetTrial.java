package io.github.civinarriley.dayun;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Dedicated, disposable flat world. One observer, simulated drivers, normal world entity ticks. */
@EventBusSubscriber(modid=Dayun.ID)
public final class FleetTrial {
    private static final boolean ENABLED = "fleet".equals(System.getProperty("dayun.verify"));
    private static final int[] COUNTS = {0, 1, 4, 10};
    private static final int WARMUP = 180, SAMPLE = 300;
    private static final List<Truck> trucks = new ArrayList<>();
    private static final long[] times = new long[SAMPLE];
    private static int phase = -1, age, elapsed, entityTicks, changed;
    private static boolean sampling, finished;
    private static ServerPlayer observer;

    // Check the entity's dirty flag before the next tracker pass. Never consume packDirty() here.
    @SubscribeEvent public static void entity(EntityTickEvent.Post event) {
        if (sampling && event.getEntity() instanceof Truck t && trucks.contains(t)) {
            entityTicks++;
            if (t.getEntityData().isDirty()) changed++;
        }
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!ENABLED || finished) return;
        MinecraftServer server = event.getServer();
        if (++elapsed > 4600) { fail(server, "timeout"); return; }
        if (observer == null) {
            observer = server.getPlayerList().getPlayerByName("Observer");
            if (observer == null) return;
            ServerLevel level = server.overworld();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
            level.setDayTime(4500);
            level.setWeatherParameters(12000, 0, false, false);
            observer.setGameMode(GameType.CREATIVE);
            observer.getAbilities().flying = true;
            observer.onUpdateAbilities();
            observer.teleportTo(level, .5, TrialServer.Y + 68, -27.5, 0, 68);
            return;
        }
        if (observer.isRemoved()) { fail(server, "observer disconnected"); return; }
        age++;
        if (phase < 0) {
            // Let the client finish loading and exchange at least one keepalive before timing.
            if (age == 360) next(server);
            return;
        }
        if (phase == COUNTS.length) {
            if (age == 40) { finished = true; server.halt(false); }
            return;
        }
        boolean moving = phase == 1 || phase == 2;
        for (Truck t : trucks) {
            if (!t.isAlive() || t.load() != 162 || t.health() != 100 || t.freight.locked()) {
                fail(server, "load, health or lock changed"); return;
            }
            if (moving) {
                if (t.driver() == null || (age >= WARMUP && t.speed() < Drive.MAX_FORWARD-.01)) {
                    fail(server, "driver or speed lost at " + t.position() + " speed=" + t.speed()); return;
                }
                t.input(t.driver(), Drive.FORWARD | Drive.RIGHT);
            } else if (!t.parked() || t.isVehicle()) {
                fail(server, "parked vehicle moved"); return;
            }
        }
        if (age == WARMUP) {
            entityTicks = changed = 0;
            sampling = true;
            marker("start");
        } else if (sampling) {
            long[] ring = server.getTickTimesNanos();
            times[age - WARMUP - 1] = ring[server.getTickCount() % ring.length];
            if (age == WARMUP + SAMPLE) {
                sampling = false;
                marker("end");
                if (entityTicks != SAMPLE * trucks.size() || (!moving && changed != 0) || (moving && changed == 0)) {
                    fail(server, "entity ticks=" + entityTicks + " dirty=" + changed); return;
                }
                Arrays.sort(times);
                System.out.printf(Locale.ROOT,
                    "DAYUN FLEET server count=%d ticks=%d mean=%.3f p50=%.3f p95=%.3f max=%.3f ms latency=%d ms dirty=%d/%d%n",
                    trucks.size(), SAMPLE, Arrays.stream(times).average().orElseThrow() / 1e6,
                    times[SAMPLE / 2 - 1] / 1e6, times[SAMPLE * 95 / 100 - 1] / 1e6, times[SAMPLE - 1] / 1e6,
                    observer.connection.latency(), changed, entityTicks);
            }
        } else if (age == WARMUP + SAMPLE + 20) next(server);
    }

    private static void next(MinecraftServer server) {
        for (Truck t : trucks) {
            t.ejectPassengers();
            t.discard();
        }
        trucks.clear();
        age = 0;
        if (++phase == COUNTS.length) {
            System.out.println("DAYUN FLEET PASS server");
            return;
        }
        boolean moving = phase == 1 || phase == 2;
        ServerLevel level = server.overworld();
        for (int i = 0; i < COUNTS[phase]; i++) {
            // Separate circular tracks. Each trailer has room for its complete swept path.
            double x = moving ? (i % 2 == 0 ? -21 : 21) + 15 : (i % 5 - 2) * 6;
            double z = moving ? (i < 2 ? -22 : 22) : (i < 5 ? -8 : 8);
            var pose = new Drive.Pose(x + .5, z + .5, 0, 0);
            var body = new Road.Body(pose, level.getMinBuildHeight() + 4, 0, 0);
            // A regular mock player can mount via the door. NeoForge FakePlayer cannot ride.
            var p = new Player(level, BlockPos.ZERO, 0, new GameProfile(new UUID(320, i + 1), "Driver" + i)) {
                @Override public boolean isSpectator() { return false; }
                @Override public boolean isCreative() { return false; }
            };
            var truck = new Truck(Dayun.TYPE.get(), level);
            truck.initialize(body, p, new ItemStack(Dayun.TRUCK.get()));
            truck.freight.fuel.setItem(0, new ItemStack(Items.COAL, 4));
            for (int slot = 0; slot < 162; slot++) truck.freight.cargo.setItem(slot, TruckTests.crate(slot));
            if (!level.addFreshEntity(truck)) { fail(server, "could not spawn truck"); return; }
            if (moving) {
                p.setPos(body.at(2.4, 2, 0, false));
                truck.getParts()[0].interact(p, InteractionHand.MAIN_HAND);
                if (!truck.isDriver(p)) { fail(server, "driver could not board"); return; }
            }
            trucks.add(truck);
        }
        System.out.println("DAYUN FLEET warmup count=" + trucks.size());
    }

    private static void marker(String event) {
        observer.sendSystemMessage(Component.literal("DAYUN-FLEET " + event + " " + trucks.size()));
    }
    private static void fail(MinecraftServer server, String message) {
        System.out.println("DAYUN FLEET FAIL phase=" + phase + " age=" + age + " " + message);
        finished = true;
        server.halt(false);
    }
}
