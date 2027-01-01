package io.github.civinarriley.dayun;

import io.netty.buffer.ByteBuf;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

@Mod(Dayun.ID)
public final class Dayun {
    public static final String ID = "riley_dayun";
    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, ID);
    static final Supplier<TruckTrigger> TRUCKING = TRIGGERS.register("trucking", TruckTrigger::new);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    static final Supplier<SoundEvent> START = sound("start"), ENGINE = sound("engine"), BRAKE = sound("brake"), HORN = sound("horn");
    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }
    static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    static final Supplier<net.minecraft.world.inventory.MenuType<TruckMenu>> MENU = MENUS.register("truck", () ->
        net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(TruckMenu::new));
    public static final DeferredItem<Item> AXLE = ITEMS.registerSimpleItem("axle");
    public static final DeferredItem<Item> CAB = ITEMS.registerSimpleItem("cab");
    public static final DeferredItem<Item> TRAILER = ITEMS.registerSimpleItem("trailer");
    public static final DeferredItem<TruckItem> TRUCK = ITEMS.register("truck", () -> new TruckItem());
    static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.riley_dayun"))
        .icon(() -> TRUCK.get().getDefaultInstance())
        .displayItems((parameters, output) -> {
            output.accept(TRUCK);
            output.accept(AXLE);
            output.accept(CAB);
            output.accept(TRAILER);
        }).build());
    public static final Supplier<EntityType<Truck>> TYPE = TYPES.register("truck", () ->
        EntityType.Builder.<Truck>of(Truck::new,MobCategory.MISC).sized(1.7F, 1.1F).clientTrackingRange(12)
            .updateInterval(1).setShouldReceiveVelocityUpdates(false).build(id("truck").toString()));
    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    static final ModConfigSpec.BooleanValue PLAYER_IMPACT = CONFIG.comment("Allow frontal hits on other players when PvP and team rules permit.")
        .define("damagePlayers", true);

    public Dayun(IEventBus bus, ModContainer mod) {
        ITEMS.register(bus);
        TABS.register(bus);
        TRIGGERS.register(bus);
        SOUNDS.register(bus);
        TYPES.register(bus);
        MENUS.register(bus);
        mod.registerConfig(ModConfig.Type.SERVER, CONFIG.build());
        bus.addListener(Dayun::registerInput);
        NeoForge.EVENT_BUS.addListener(Dayun::dismount);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            // Dismount before the normal logout save, so the player rejoins beside the cab.
            if (e.getEntity().getVehicle() instanceof Truck) e.getEntity().stopRiding();
        });
    }

    public record Input(int vehicle, int keys) implements CustomPacketPayload {
        static final Type<Input> TYPE = new Type<>(id("input"));
        static final StreamCodec<ByteBuf,Input> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Input::vehicle,
            ByteBufCodecs.VAR_INT, Input::keys, Input::new);
        @Override public Type<Input> type() { return TYPE; }
    }
    private static void registerInput(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(Input.TYPE, Input.CODEC, (input, context) -> {
            var player = context.player();
            if (player.getVehicle() instanceof Truck truck && truck.getId() == input.vehicle) truck.input(player,input.keys);
        });
    }
    private static void dismount(EntityMountEvent e) {
        if (e.isDismounting() && e.getEntityBeingMounted() instanceof Truck truck && e.getEntityMounting().isShiftKeyDown()
            && !(e.getEntityMounting() instanceof net.minecraft.server.level.ServerPlayer p && p.hasDisconnected())
            && e.getEntityMounting().isAlive() && !truck.isRemoved() && Math.abs(truck.speed()) > 0.01) {
            e.setCanceled(true);
            truck.requestExit(e.getEntityMounting());
        }
    }
}
