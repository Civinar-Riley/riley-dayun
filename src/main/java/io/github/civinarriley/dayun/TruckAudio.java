package io.github.civinarriley.dayun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.IdentityHashMap;
import java.util.Map;

/** Client-side playback for local riders and nearby observers, driven by the same server flags. */
final class TruckAudio {
    private static final SoundSource SOURCE = SoundSource.NEUTRAL;
    private final Map<Truck, Voice> tracked = new IdentityHashMap<>();

    TruckAudio(IEventBus bus) {
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (event.getLevel().isClientSide && event.getEntity() instanceof Truck truck)
                tracked.computeIfAbsent(truck, Voice::new);
        });
        bus.addListener((EntityLeaveLevelEvent event) -> {
            if (event.getLevel().isClientSide && event.getEntity() instanceof Truck truck) {
                Voice voice = tracked.remove(truck);
                if (voice != null) voice.silence(Minecraft.getInstance().getSoundManager());
            }
        });
        bus.addListener((ClientTickEvent.Post event) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.isPaused() || tracked.isEmpty()) return;
            tracked.values().removeIf(voice -> {
                if (voice.truck.level() != mc.level || voice.truck.isRemoved()) {
                    voice.silence(mc.getSoundManager());
                    return true;
                }
                voice.update(mc);
                return false;
            });
        });
    }

    private static final class Voice {
        private final Truck truck;
        private Loop engine, horn;
        private boolean running, braking;
        private int lastBrake = -20;
        private float previousSpeed;

        Voice(Truck truck) { this.truck = truck; }

        void update(Minecraft mc) {
            var sounds = mc.getSoundManager();
            boolean on = truck.state(Truck.RUNNING), brake = truck.state(Truck.BRAKE);
            boolean near = mc.player != null && truck.distanceToSqr(mc.player) < 48 * 48 && !truck.isSilent();
            if (near) {
                if (on && !running && truck.tickCount > 2)
                    mc.level.playLocalSound(truck, Dayun.START.get(), SOURCE, .55f, 1);
                if (brake && !braking && previousSpeed > 1 && truck.tickCount - lastBrake >= 12) {
                    mc.level.playLocalSound(truck, Dayun.BRAKE.get(), SOURCE, .65f, 1);
                    lastBrake = truck.tickCount;
                }
            }
            engine = sync(sounds, engine, near && on, Truck.RUNNING);
            horn = sync(sounds, horn, near && truck.state(Truck.HORN), Truck.HORN);
            previousSpeed = Math.abs(truck.speed());
            running = on;
            braking = brake;
        }

        private Loop sync(SoundManager manager, Loop loop, boolean wanted, int flag) {
            if (!wanted) {
                if (loop != null) loop.finish(manager);
                return null;
            }
            // A sound reload or a muted category can drop the channel while the engine is running.
            if (loop == null || loop.isStopped() || (truck.tickCount % 20 == 0 && !manager.isActive(loop))) {
                if (loop != null) loop.finish(manager);
                loop = new Loop(truck, flag, flag == Truck.HORN ? Dayun.HORN.get() : Dayun.ENGINE.get());
                manager.play(loop);
            }
            return loop;
        }

        void silence(SoundManager manager) {
            if (engine != null) engine.finish(manager);
            if (horn != null) horn.finish(manager);
        }
    }

    private static final class Loop extends EntityBoundSoundInstance {
        private final Truck truck;
        private final int flag;

        Loop(Truck truck, int flag, SoundEvent event) {
            super(event, SOURCE, flag == Truck.HORN ? .76f : .14f, 1, truck, truck.getId());
            this.truck = truck;
            this.flag = flag;
            looping = true;
        }
        void finish(SoundManager manager) {
            stop();
            manager.stop(this);
        }
        @Override public void tick() {
            super.tick();
            if (!truck.state(flag) || truck.isSilent()) { stop(); return; }
            if (flag == Truck.HORN) return;
            float speed = (float)Math.min(1,Math.abs(truck.speed()) / Drive.MAX_FORWARD);
            float throttle = truck.state(Truck.POWER) ? 1 : 0;
            float load = truck.load() / 162f;
            pitch += .18f * (.84f + speed * .68f + throttle * (.16f - .08f * load) - pitch);
            volume += .2f * (.17f + speed * .10f + throttle * (.11f + .09f * load) - volume);
        }
    }
}
