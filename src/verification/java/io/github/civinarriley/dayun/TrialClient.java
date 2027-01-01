package io.github.civinarriley.dayun;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid=Dayun.ID,value=Dist.CLIENT)
public final class TrialClient {
    private static final String mode=System.getProperty("dayun.capture","off");
    private static int ticks,progress,seated,parked;
    private static long since;
    private static boolean done;
    private static boolean hideCargo;
    private static InputConstants.Key lampKey;
    private static int settle, errors, viewTicks;
    private static final ConcurrentHashMap<String,Integer> sounds=new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String,TickableSoundInstance> loops=new ConcurrentHashMap<>();
    @SubscribeEvent public static void channel(PlaySoundSourceEvent event) {
        var sound=event.getSound();
        if (mode.equals("off") || !Dayun.ID.equals(sound.getLocation().getNamespace())) return;
        String name=sound.getLocation().getPath();
        sounds.merge(name,1,Integer::sum);
        if (sound.isLooping() && sound instanceof TickableSoundInstance loop) loops.put(name,loop);
        log("audio "+name+" looping="+sound.isLooping());
    }
    @SubscribeEvent public static void cargoView(ScreenEvent.Render.Pre event) {
        if (hideCargo && event.getScreen() instanceof TruckScreen) event.setCanceled(true);
    }
    private static void check(boolean ok,String message) {
        if (!ok) { errors++; log("FAIL "+message); }
    }
    static void log(String s) { System.out.println("DAYUN CLIENT "+ticks+" "+s); }
    static void shot(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),c -> log("captured "+name));
    }
    static void close(Minecraft mc) {
        if (done) return;
        done=true;
        if (mc.level!=null) { mc.level.disconnect(); mc.disconnect(); }
        mc.stop();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (mode.equals("off") || mode.equals("fleet") || done) return;
        Minecraft mc=Minecraft.getInstance();
        if (since==0) since=System.currentTimeMillis();
        if (System.currentTimeMillis()-since>170000) { log("FAIL timeout progress="+progress+" screen="+mc.screen); close(mc); return; }
        ticks++;
        if (mode.equals("creative")) { creative(mc); return; }
        if (mode.equals("solo")) { solo(mc); return; }
        if (mode.equals("terrain")) { terrain(mc); return; }
        if (mode.equals("return")) { revisit(mc); return; }
        if (!mode.equals("duo")) return;
        var p=mc.player;
        boolean pilot=mc.getUser().getName().equals("Driver");
        if (mc.level==null || p==null || mc.screen!=null) {
            if (seated>0 && mc.level==null) { log("disconnected"); close(mc); }
            return;
        }
        if (progress==0 && pilot && p.getMainHandItem().is(Dayun.TRUCK.get()) && p.getZ()<-19) {
            if (ticks%15==0) {
                var pos=TrialServer.pad;
                log("place "+mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos.above()),Direction.UP,pos,false)));
                progress=1;
            }
            return;
        }
        var trucks=mc.level.getEntitiesOfClass(Truck.class,new AABB(TrialServer.pad).inflate(50));
        if (trucks.isEmpty()) return;
        var t=trucks.getFirst();
        if (!p.isPassenger() && ticks%8==0 && progress<2) {
            TruckPart part=t.getParts()[pilot?0:1];
            if (part.distanceTo(p)<3 && Math.abs(p.getX()-.5)<3.15) {
                var ray=new EntityHitResult(part,part.getBoundingBox().getCenter());
                log("door "+part.getId()+" "+mc.gameMode.interactAt(p,part,ray,InteractionHand.MAIN_HAND));
                progress=1;
            }
        }
        if (t.getPassengers().size()==2 && p.isPassenger()) {
            progress=2; seated++;
            if (seated%20==0) log("seat="+t.isDriver(p)+" speed="+t.speed()+" bend="+t.body().pose().bend()+" rear="+t.getParts()[4].position()+" fps="+mc.getFps());
            if (pilot) {
                mc.options.keyUp.setDown(seated>=32);
                mc.options.keyRight.setDown(seated>=48 && seated<56);
                Client.HORN.setDown(seated>=40 && seated<69);
                if (seated==28) shot(mc,"seats");
                if (seated==78) { shot(mc,"driving"); mc.options.setCameraType(CameraType.FIRST_PERSON); }
                if (seated==97) shot(mc,"cockpit");
                if (seated>102 && t.speed()>4) { log("leaving moving truck at "+t.speed()); close(mc); }
            } else {
                mc.options.keyDown.setDown(true);
                mc.options.keyLeft.setDown(true);
                if (seated==65) shot(mc,"guest");
            }
        } else if (!pilot && progress==2 && t.state(Truck.PARKED) && t.getPassengers().size()==1) {
            if (++parked==50) {
                check(!t.isDriver(p) && !t.state(Truck.RUNNING),"guest took over");
                check(sounds.getOrDefault("horn",0)==1 && sounds.containsKey("engine"),"guest sounds "+sounds);
                check(loops.values().stream().allMatch(TickableSoundInstance::isStopped),"audio left playing");
                log("observed stop, driver="+t.isDriver(p)+" rear="+t.getParts()[4].position()+" audio="+sounds); close(mc);
            }
        }
    }
    private static void revisit(Minecraft mc) {
        var p=mc.player;
        if (mc.level==null || p==null || mc.getOverlay()!=null) return;
        if (progress==0 && mc.screen==null && mc.hitResult instanceof EntityHitResult hit
            && hit.getEntity() instanceof TruckPart part && part.zone==TruckPart.Zone.REAR) {
            check(!p.isPassenger() && part.getParent().state(Truck.PARKED),"returning in motion");
            mc.gameMode.interactAt(p,part,hit,InteractionHand.MAIN_HAND);
            progress=1;
            return;
        }
        if (!(p.containerMenu instanceof TruckMenu menu) || menu.mode!=TruckMenu.CARGO) return;
        if (progress>=1 && progress<=3 && menu.page.get()==progress-1 && menu.used.get()==162) {
            for (int i=0;i<54;i++) check(ItemStack.matches(menu.getSlot(i).getItem(),TruckTests.crate(54*(progress-1)+i)),
                "return cargo page="+progress+" slot="+i);
            if (progress<3) mc.gameMode.handleInventoryButtonClick(menu.containerId,progress);
            else mc.gameMode.handleInventoryMouseClick(menu.containerId,53,0,ClickType.QUICK_MOVE,p);
            progress++;
        } else if (progress==4 && menu.used.get()==161) {
            int slot=p.getInventory().findSlotMatchingItem(TruckTests.crate(161));
            check(slot>=0 && !menu.getSlot(53).hasItem(),"return quick unload");
            if (slot<0) { close(mc); return; }
            mc.gameMode.handleInventoryMouseClick(menu.containerId,54+(slot+27)%36,0,ClickType.QUICK_MOVE,p);
            progress=5;
        } else if (progress==5 && menu.used.get()==162) {
            check(ItemStack.matches(menu.getSlot(53).getItem(),TruckTests.crate(161))
                && p.getInventory().findSlotMatchingItem(TruckTests.crate(161))<0,"return quick reload");
            log((errors==0?"PASS":"FAIL")+" rejoin 162 crates");
            // Disconnect with the cargo menu still open, so the server must release the loading lock.
            close(mc);
        }
    }
    private static void creative(Minecraft mc) {
        if (progress==0) { solo(mc); return; }
        if (mc.player==null || mc.level==null || mc.getOverlay()!=null) return;
        if (progress==1 && mc.screen==null) {
            progress=2;
            mc.setScreen(new CreativeModeInventoryScreen(mc.player,mc.level.enabledFeatures(),false) {
                @Override protected void init() {
                    super.init();
                    var tab=Dayun.TAB.get();
                    while (!getCurrentPage().getVisibleTabs().contains(tab)) {
                        var previous=getCurrentPage();
                        children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b
                            && b.getMessage().getString().equals(">"))
                            .map(c -> (net.minecraft.client.gui.components.Button)c).findFirst().orElseThrow().onPress();
                        if (getCurrentPage()==previous) throw new IllegalStateException("Creative tab is missing");
                    }
                    var page=getCurrentPage();
                    int x=leftPos+27*page.getColumn(tab)+13;
                    int y=topPos+(page.isTop(tab)?-16:imageHeight+16);
                    mouseClicked(x,y,0);
                    mouseReleased(x,y,0);
                    log("creative contents "+getMenu().items);
                }
            });
        } else if (progress==2) {
            if (++seated==40) shot(mc,"creative-tab");
            if (seated==65) close(mc);
        }
    }
    private static boolean hillSeen, hillShot;
    private static void terrain(Minecraft mc) {
        if (progress==0) { solo(mc); return; }
        var p=mc.player;
        var server=mc.getSingleplayerServer();
        if (p==null || server==null || mc.level==null || mc.getOverlay()!=null || mc.screen!=null) return;
        if (progress==1) {
            progress=2; seated=0;
            var item=new ItemStack(Dayun.TRUCK.get());
            p.getInventory().setItem(0,item); mc.gameMode.handleCreativeModeItemAdd(item.copy(),36);
            server.execute(() -> {
                var l=server.overworld(); var host=server.getPlayerList().getPlayers().getFirst();
                TrialServer.prepare(l);
                for (int z=-26;z<=115;z++) for (int x=-4;x<=4;x++) {
                    int height=z<0 || z>=24?0:z<6?z+1:z<18?6:23-z;
                    l.setBlock(new BlockPos(x,TrialServer.Y-1,z),Blocks.ANDESITE.defaultBlockState(),2);
                    for (int dy=0;dy<=12;dy++) l.setBlock(new BlockPos(x,TrialServer.Y+dy,z),
                        (dy<height?Blocks.STONE:Blocks.AIR).defaultBlockState(),2);
                }
                host.getAbilities().flying=true; host.onUpdateAbilities();
                host.teleportTo(l,.5,TrialServer.Y,-19.85,0,38);
            });
            return;
        }
        if (progress==2) {
            if (++seated==45) {
                var pos=TrialServer.pad;
                check(mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos.above()),Direction.UP,pos,false))
                    .consumesAction(),"terrain truck placement");
                progress=3; seated=0;
            }
            return;
        }
        var trucks=mc.level.getEntitiesOfClass(Truck.class,new AABB(TrialServer.pad).inflate(140));
        if (trucks.isEmpty()) return;
        var t=trucks.getFirst();
        if (progress==3) {
            if (++seated==10) server.execute(() -> {
                var l=server.overworld(); var real=(Truck)l.getEntity(t.getId());
                for (int i=0;i<162;i++) real.freight.cargo.setItem(i,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));
                real.freight.fuel.setItem(0,new ItemStack(net.minecraft.world.item.Items.COAL,16));
                var host=server.getPlayerList().getPlayers().getFirst();
                Vec3 at=real.body().at(2.55,2.5,0,false);
                host.teleportTo(l,at.x,at.y,at.z,90,12);
            });
            if (seated==35) {
                var part=t.getParts()[0];
                mc.gameMode.interactAt(p,part,new EntityHitResult(part,part.getBoundingBox().getCenter()),InteractionHand.MAIN_HAND);
            }
            if (t.isDriver(p)) {
                progress=4; seated=0;
                mc.options.hideGui=false; mc.options.fov().set(65);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); p.setXRot(12);
                mc.options.keyUp.setDown(true);
            }
            return;
        }
        if (progress==4) {
            seated++;
            hillSeen|=t.getY()>TrialServer.Y+5.9;
            if (!hillShot && t.getZ()>2 && t.getZ()<6 && t.getY()>=TrialServer.Y+3) {
                hillShot=true; shot(mc,"continuous-climb");
            }
            if (seated>8 && t.state(Truck.PARKED)) { check(false,"terrain drive stopped at "+t.position()); close(mc); return; }
            if (t.getZ()>55 && t.speed()>17.99) {
                check(hillSeen && hillShot && t.load()==162 && t.health()==100,
                    "terrain crest="+hillSeen+" shot="+hillShot+" cargo="+t.load()+" health="+t.health());
                log("terrain full-load ascent/descent, speed="+t.speed()+" health="+t.health());
                shot(mc,"top-speed");
                mc.options.keyUp.setDown(false); mc.options.keyJump.setDown(true);
                progress=5; seated=0;
            }
        } else if (progress==5 && ++seated>40) {
            check(t.state(Truck.PARKED) && t.speed()==0 && t.health()==100,"terrain handbrake");
            mc.options.keyJump.setDown(false);
            log((errors==0?"PASS":"FAIL")+" terrain "+t.position()); close(mc);
        }
    }
    private static void solo(Minecraft mc) {
        if (progress==0 && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            progress=1;
            var settings=new LevelSettings("Dayun trial",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("trial-"+System.currentTimeMillis(),settings,new WorldOptions(320,false,false),
                reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),mc.screen);
            return;
        }
        var p=mc.player;
        var server=mc.getSingleplayerServer();
        if (p==null || server==null || mc.level==null || mc.getOverlay()!=null) return;
        if (progress==1 && mc.screen==null) {
            progress=2;
            mc.options.fov().set(39); mc.options.hideGui=true; mc.options.setCameraType(CameraType.FIRST_PERSON);
            CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(),false,mc.level.registryAccess());
            var truck=Dayun.TAB.get().getDisplayItems().stream().filter(s -> s.is(Dayun.TRUCK.get())).findFirst();
            if (truck.isEmpty()) { check(false,"missing creative truck"); close(mc); return; }
            p.getInventory().setItem(0,truck.get().copy());
            mc.gameMode.handleCreativeModeItemAdd(truck.get().copy(),36);
            int[] boundaries={0,1,40,41,81,82,121,122,162};
            for (int i=0;i<boundaries.length;i++) check(Tail.segments(boundaries[i])==(i+1)/2,"load lights "+boundaries[i]);
            log("creative truck selected, checked load light boundaries");
            server.execute(() -> {
                var l=server.overworld();
                var host=server.getPlayerList().getPlayers().getFirst();
                TrialServer.prepare(l);
                host.getAbilities().flying=true; host.onUpdateAbilities();
                host.teleportTo(l,.5,TrialServer.Y,-19.85,0,38);
            });
            return;
        }
        if (progress==2 && p.getZ()<-19 && p.getMainHandItem().is(Dayun.TRUCK.get()) && mc.screen==null) {
            if (++seated==18) {
                var pos=TrialServer.pad;
                log("solo placement "+mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos.above()),Direction.UP,pos,false)));
                progress=3; seated=0;
            }
            return;
        }
        var trucks=mc.level.getEntitiesOfClass(Truck.class,new AABB(TrialServer.pad).inflate(50));
        if (progress!=3 || trucks.isEmpty()) return;
        var t=trucks.getFirst();
        ++seated;
        if (seated==1) {
            server.execute(() -> {
                var host=server.getPlayerList().getPlayers().getFirst();
                host.getInventory().clearContent();
                Truck real=(Truck)server.overworld().getEntity(t.getId());
                real.freight.fuel.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL,16));
                net.minecraft.world.item.Item[] fill={net.minecraft.world.item.Items.RAW_IRON,net.minecraft.world.item.Items.DIAMOND,
                    net.minecraft.world.item.Items.RAW_GOLD,net.minecraft.world.item.Items.COAL,net.minecraft.world.item.Items.REDSTONE,
                    net.minecraft.world.item.Items.EMERALD,net.minecraft.world.item.Items.AMETHYST_SHARD,net.minecraft.world.item.Items.LAPIS_LAZULI,net.minecraft.world.item.Items.COPPER_INGOT};
                for (int i=0;i<81;i++) real.freight.cargo.setItem(i,new net.minecraft.world.item.ItemStack(fill[i/3%9],64));
            });
            camera(mc,t,7.4,3.75,6.25,-.38,1.57);
        }
        if (seated==84 || seated==118 || seated==153 || seated==337) {
            if ((!mc.levelRenderer.isSectionCompiled(t.blockPosition()) || !mc.levelRenderer.isSectionCompiled(TrialServer.pad)
                || !mc.levelRenderer.isSectionCompiled(TrialServer.pad.offset(0,0,32))) && ++settle<100) {
                seated--;
                return;
            }
            log("scene settled after "+settle+" ticks, sections="+mc.levelRenderer.countRenderedSections());
            settle=0;
        }
        if (seated==85) shot(mc,"front");
        if (seated==92) { mc.options.fov().set(42); camera(mc,t,10.7,2.48,-1.75,-1.75,1.83); }
        if (seated==119) shot(mc,"side");
        if (seated==126) { mc.options.fov().set(45); camera(mc,t,-6.08,3.46,-10.57,-3.52,1.6); }
        if (seated==154) shot(mc,"rear");
        if (seated==161) { mc.options.fov().set(60); camera(mc,t,0,2.38,-10.85,-6.99,1.94); }
        if (seated==177) click(mc,t,4);
        if (seated==181) hideCargo=true;
        if (seated==196) {
            check(t.load()==81 && Tail.segments(t.load())==2 && t.door>.98f,"loaded open doors");
            shot(mc,"loading");
        }
        if (seated==198) hideCargo=false;
        if (seated==201) {
            if (p.containerMenu instanceof TruckMenu menu) {
                check(menu.mode==TruckMenu.CARGO && menu.used.get()==81 && menu.page.get()==0,"first page");
                log("cargo first page "+menu.used.get()+" items, door="+t.door);
                mc.gameMode.handleInventoryButtonClick(menu.containerId,1);
            } else check(false,"cargo menu");
        }
        if (seated==214 && p.containerMenu instanceof TruckMenu menu) {
            int used=0;
            for (int i=0;i<54;i++) if (menu.getSlot(i).hasItem()) used++;
            check(menu.page.get()==1 && used==27,"second page count="+used);
            log("page="+menu.page.get()+" first="+menu.getSlot(0).getItem()+" last="+menu.getSlot(53).getItem());
            shot(mc,"cargo");
            // Take one stack and put it back through the real client menu, preserving the test load.
            for (int i=0;i<2;i++) mc.gameMode.handleInventoryMouseClick(menu.containerId,0,0,ClickType.PICKUP,p);
        }
        if (seated==218) {
            if (mc.screen!=null) p.closeContainer();
            camera(mc,t,2.47,1.91,1.03,1.02,.78);
        }
        if (seated==237) click(mc,t,2);
        if (seated==252) {
            check(mc.screen instanceof TruckScreen && p.containerMenu instanceof TruckMenu menu && menu.mode==TruckMenu.TANK
                && menu.range.get()==3200 && !t.state(Truck.OPEN),"fuel menu or cargo still open");
            shot(mc,"fuel");
            if (p.containerMenu instanceof TruckMenu tank) {
                for (int i=0;i<2;i++) mc.gameMode.handleInventoryMouseClick(tank.containerId,0,0,ClickType.PICKUP,p);
            }
        }
        if (seated==257) { if (mc.screen!=null) p.closeContainer(); camera(mc,t,2.67,1.7,2.48,2.48,1.66); }
        if (seated==280) {
            mc.options.fov().set(70); mc.options.hideGui=false;
            click(mc,t,0);
        }
        if (seated==300 && viewTicks<180) {
            cameraTrial(mc,t,viewTicks++);
            seated--;
            return;
        }
        if (seated==305) { check(t.isDriver(p),"driver seat"); mc.options.setCameraType(CameraType.FIRST_PERSON); p.setXRot(10); }
        // Simulate a complete tap before the next tick, including the shared vanilla binding.
        if (seated==307 || seated==318) {
            var key=Client.LAMP.getKey();
            KeyMapping.set(key,true); KeyMapping.click(key); KeyMapping.set(key,false);
        }
        if (seated==316 || seated==327) {
            check(mc.screen==null && t.state(Truck.LIGHTS)==(seated==316),"short lamp tap at "+seated);
            log("tap lights="+t.state(Truck.LIGHTS)+" screen="+mc.screen);
        }
        if (seated==330) { mc.options.hideGui=true; }
        if (seated==338) shot(mc,"interior");
        if (seated==345) { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); mc.options.keyUp.setDown(true); }
        if (seated==354) { Client.HORN.setDown(true); KeyMapping.set(Client.LAMP.getKey(),true); KeyMapping.click(Client.LAMP.getKey()); }
        if (seated==357) KeyMapping.click(Client.LAMP.getKey()); // auto-repeat must not toggle the lights twice
        if (seated==360) KeyMapping.set(Client.LAMP.getKey(),false);
        if (seated==375) {
            check(t.state(Truck.HORN) && t.state(Truck.LIGHTS) && t.state(Truck.RUNNING),"horn or lights off");
            Client.HORN.setDown(false);
        }
        if (seated==376) mc.options.keyRight.setDown(true);
        if (seated==387) mc.options.keyRight.setDown(false);
        if (seated==397) {
            check(!t.state(Truck.HORN) && sounds.getOrDefault("horn",0)==1 && loops.containsKey("horn") && loops.get("horn").isStopped(),"horn retriggered or stuck");
            shot(mc,"drive");
        }
        if (seated==405) { mc.options.keyUp.setDown(false); mc.options.keyDown.setDown(true); }
        if (seated==439) mc.options.keyDown.setDown(false);
        if (seated==444) { mc.options.keyDown.setDown(true); mc.options.hideGui=false; }
        if (seated==476) { check(t.speed()<0,"reverse"); log("reverse="+t.speed()+" fps="+mc.getFps()); shot(mc,"reverse"); }
        if (seated==485) { mc.options.keyDown.setDown(false); mc.options.keyJump.setDown(true); }
        if (seated==490) {
            lampKey=Client.LAMP.getKey();
            Client.LAMP.setKeyModifierAndCode(Client.LAMP.getKeyModifier(),InputConstants.getKey("key.keyboard.u"));
            KeyMapping.resetMapping();
            KeyMapping.click(Client.LAMP.getKey());
        }
        if (seated==498) {
            check(mc.screen==null && !t.state(Truck.LIGHTS),"rebound lamp did not turn off");
            KeyMapping.click(Client.LAMP.getKey());
        }
        if (seated==506) {
            check(mc.screen==null && t.state(Truck.LIGHTS),"rebound lamp did not turn on");
            Client.LAMP.setKeyModifierAndCode(Client.LAMP.getKeyModifier(),lampKey);
            KeyMapping.resetMapping();
            log("lamp rebound to U and restored");
        }
        if (seated==510) {
            check(t.state(Truck.PARKED) && !t.state(Truck.RUNNING),"parking brake");
            check(sounds.getOrDefault("engine",0)==2 && sounds.getOrDefault("start",0)==2 && sounds.containsKey("brake"),"audio "+sounds);
            check(loops.values().stream().allMatch(TickableSoundInstance::isStopped),"loop survived parking");
            mc.options.keyJump.setDown(false);
            mc.options.keyShift.setDown(true);
        }
        if (seated==522) {
            mc.options.keyShift.setDown(false);
            check(!p.isPassenger() && mc.options.getCameraType()==CameraType.FIRST_PERSON,"dismount and camera restore");
            mc.options.hideGui=true; mc.options.fov().set(36);
            camera(mc,t,-6.2,3.24,8.76,-.28,1.43);
            server.execute(() -> server.overworld().setDayTime(13250));
        }
        if (seated==599) { check(t.state(Truck.LIGHTS),"headlights lost"); shot(mc,"dusk"); }
        if (seated==610) {
            server.execute(() -> server.overworld().setDayTime(3400));
            mc.options.fov().set(64); camera(mc,t,2.5,1.82,2.5,2.5,1.7);
        }
        if (seated==630) mc.options.keyShift.setDown(true);
        if (seated==639) click(mc,t,0);
        if (seated==655) {
            check(mc.screen instanceof TruckScreen && p.containerMenu instanceof TruckMenu menu && menu.mode==TruckMenu.MANAGE,"owner menu");
            shot(mc,"manage");
        }
        if (seated==665) {
            mc.options.keyShift.setDown(false);
            if (mc.screen!=null) p.closeContainer();
        }
        if (seated==669) KeyMapping.click(mc.options.keyAdvancements.getKey());
        if (seated==676) {
            check(mc.screen instanceof AdvancementsScreen,"advancements blocked outside the cab");
            var book=mc.getConnection().getAdvancements();
            var root=book.get(Dayun.id("road/root"));
            check(root!=null && root.value().display().isPresent()
                && net.minecraft.client.resources.language.I18n.exists("advancements.riley_dayun.root.title"),"truck tab or translation missing");
            for (String name:new String[]{"parts","assembly","fuel","repair","pack","drive","reverse","night","load","full","haul"})
                check(book.get(Dayun.id("road/"+name))!=null,"missing visible advancement "+name);
            check(book.get(Dayun.id("road/impact"))==null,"hidden advancement visible early");
            book.setSelectedTab(root,true);
        }
        if (seated==690) shot(mc,"advancements");
        if (seated==698) {
            log((errors==0?"PASS":"FAIL")+" solo "+t.position()+" audio="+sounds); close(mc);
        }
    }
    private static void cameraTrial(Minecraft mc,Truck t,int tick) {
        int stage=tick/30, frame=tick%30;
        if (frame==0) {
            mc.options.hideGui=true;
            mc.options.keyDown.setDown(stage==4);
            mc.options.keyJump.setDown(stage==5);
            if (stage!=0 && stage!=4) mc.getSingleplayerServer().execute(() -> {
                var l=mc.getSingleplayerServer().overworld(); int y=TrialServer.Y;
                for (int z=-30;z<=-3;z++) {
                    for (int x:new int[]{-2,2}) for (int dy=0;dy<4;dy++) {
                        boolean wall=stage==3 || (stage==2 && x==2);
                        l.setBlock(new BlockPos(x,y+dy,z),(wall?Blocks.STONE:Blocks.AIR).defaultBlockState(),2);
                    }
                    for (int x=-4;x<=4;x++) {
                        var roof=stage==1 ? Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true)
                            : stage==3 && Math.abs(x)<=2 ? (x==0 && z%5==0?Blocks.SEA_LANTERN:Blocks.STONE).defaultBlockState()
                            : Blocks.AIR.defaultBlockState();
                        l.setBlock(new BlockPos(x,y+4,z),roof,2);
                    }
                }
            });
        }
        if (frame==26) {
            var camera=mc.gameRenderer.getMainCamera();
            var eye=mc.player.getEyePosition(camera.getPartialTickTime());
            double distance=camera.getPosition().distanceTo(eye);
            String name=new String[]{"open-road","canopy","sidewall","tunnel","tunnel-reverse","clear-again"}[stage];
            boolean ok=switch (stage) {
                case 1,3 -> distance<.1 && Math.abs(camera.getYRot())<1;
                case 2 -> distance>12 && camera.getYRot()<-10;
                case 4 -> t.speed()<0 && distance>11 && camera.getXRot()<6;
                default -> distance>12 && camera.getYRot()>10 && t.state(Truck.PARKED);
            };
            check(ok && mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK,"camera "+name+" distance="+distance);
            log("camera "+name+" distance="+distance+" yaw="+camera.getYRot()+" pitch="+camera.getXRot());
            if (stage>=1 && stage<=4) shot(mc,name);
        }
        if (tick==179) {
            mc.options.keyJump.setDown(false);
            check(loops.values().stream().allMatch(TickableSoundInstance::isStopped),"reverse audio after parking");
        }
    }
    static void camera(Minecraft mc,Truck t,double x,double y,double z,double aimZ,double aimY) {
        var server=mc.getSingleplayerServer();
        Vec3 at=t.body().at(z,x,y-1.62,false);
        Vec3 look=t.body().at(aimZ,0,aimY,false).subtract(at.add(0,1.62,0));
        float yaw=(float)Math.toDegrees(Math.atan2(-look.x,look.z));
        float pitch=(float)Math.toDegrees(Math.atan2(-look.y,look.horizontalDistance()));
        server.execute(() -> {
            var host=server.getPlayerList().getPlayers().getFirst();
            host.getAbilities().flying=true; host.onUpdateAbilities();
            host.teleportTo(server.overworld(),at.x,at.y,at.z,yaw,pitch);
        });
    }
    static void click(Minecraft mc,Truck t,int i) {
        var part=t.getParts()[i];
        if (!(mc.hitResult instanceof EntityHitResult hit) || hit.getEntity()!=part) {
            check(false,"crosshair expected "+part.zone+", got "+mc.hitResult);
            return;
        }
        log("interact "+part.zone+" "+mc.gameMode.interactAt(mc.player,part,hit,InteractionHand.MAIN_HAND));
    }
}
