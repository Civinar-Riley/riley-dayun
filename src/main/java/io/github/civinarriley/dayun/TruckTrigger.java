package io.github.civinarriley.dayun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import java.util.Locale;
import java.util.Optional;

/** Server-confirmed actions. A criterion without an action accepts any successful use of a truck. */
final class TruckTrigger extends SimpleCriterionTrigger<TruckTrigger.Instance> {
    enum Action implements StringRepresentable {
        USE, FUEL, REPAIR, PACK, DRIVE, REVERSE, CREW, NIGHT, IMPACT, LOAD, FULL, HAUL;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        void fire(Player player) {
            if (player instanceof ServerPlayer serverPlayer)
                Dayun.TRUCKING.get().trigger(serverPlayer, instance -> instance.action.isEmpty() || instance.action.get()==this);
        }
    }

    record Instance(Optional<ContextAwarePredicate> player, Optional<Action> action) implements SimpleInstance {}
    private static final Codec<Instance> CODEC = RecordCodecBuilder.create(builder -> builder.group(
        EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
        StringRepresentable.fromEnum(Action::values).optionalFieldOf("action").forGetter(Instance::action)
    ).apply(builder, Instance::new));

    @Override public Codec<Instance> codec() { return CODEC; }
}
