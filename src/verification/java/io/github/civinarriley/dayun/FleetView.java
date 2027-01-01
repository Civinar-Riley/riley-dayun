package io.github.civinarriley.dayun;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.util.Locale;

/** Count actual render frames between server markers, with the same camera in each phase. */
@EventBusSubscriber(modid=Dayun.ID, value=Dist.CLIENT)
public final class FleetView {
    private static final boolean ENABLED = "fleet".equals(System.getProperty("dayun.capture"));
    private static long start, launch;
    private static int frames, samples;
    private static boolean failed, done;

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (start != 0) frames++;
    }
    @SubscribeEvent public static void message(ClientChatReceivedEvent.System event) {
        if (!ENABLED) return;
        String text = event.getMessage().getString();
        if (!text.startsWith("DAYUN-FLEET ")) return;
        event.setCanceled(true);
        String[] parts = text.split(" ");
        int expected = Integer.parseInt(parts[2]);
        Minecraft mc = Minecraft.getInstance();
        int visible = 0;
        for (var e : mc.level.entitiesForRendering()) if (e instanceof Truck t) {
            visible++;
            if (t.load() != 162 || (expected == 10 ? !t.state(Truck.PARKED) : t.speed() < Drive.MAX_FORWARD-.01)) failed = true;
        }
        if (visible != expected || mc.screen != null || mc.getOverlay() != null) failed = true;
        if (parts[1].equals("start")) {
            frames = 0;
            start = System.nanoTime();
        } else {
            double seconds = (System.nanoTime() - start) / 1e9;
            if (start == 0 || frames == 0 || seconds < 12 || seconds > 24) failed = true;
            start = 0;
            System.out.printf(Locale.ROOT, "DAYUN FLEET client count=%d tracked=%d frames=%d seconds=%.3f fps=%.2f%n",
                expected, visible, frames, seconds, frames / seconds);
            if (++samples == 4) {
                System.out.println("DAYUN FLEET " + (failed ? "FAIL" : "PASS") + " client");
                done = true;
            }
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!ENABLED) return;
        if (launch == 0) launch = System.nanoTime();
        if (!done && System.nanoTime() - launch > 205_000_000_000L) {
            System.out.println("DAYUN FLEET FAIL client timeout");
            done = failed = true;
        }
        Minecraft mc = Minecraft.getInstance();
        if ((done || samples > 0 || start != 0) && mc.level == null) TrialClient.close(mc);
        else if (done && failed && samples < 4) TrialClient.close(mc);
    }
}
