package com.otectus.immersivewool.advancement;

import com.google.gson.JsonObject;
import com.otectus.immersivewool.ImmersiveWool;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;

/**
 * One criterion for the one-time textile milestones ({@code immersive_wool:milestone} with a {@code milestone} name).
 * Fired only after committed output; practice, recovery and duplicate completions never fire it.
 */
public final class ModTriggers {
    public static final MilestoneTrigger MILESTONE = new MilestoneTrigger();

    public static void register() {
        CriteriaTriggers.register(MILESTONE);
    }

    public static final class MilestoneTrigger extends SimpleCriterionTrigger<MilestoneTrigger.Instance> {
        static final ResourceLocation ID = ImmersiveWool.id("milestone");

        @Override
        public ResourceLocation getId() {
            return ID;
        }

        @Override
        protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
            return new Instance(player, GsonHelper.getAsString(json, "milestone"));
        }

        public void trigger(ServerPlayer player, String milestone) {
            this.trigger(player, instance -> instance.milestone.equals(milestone));
        }

        public static final class Instance extends AbstractCriterionTriggerInstance {
            private final String milestone;

            public Instance(ContextAwarePredicate player, String milestone) {
                super(ID, player);
                this.milestone = milestone;
            }

            @Override
            public JsonObject serializeToJson(SerializationContext context) {
                JsonObject json = super.serializeToJson(context);
                json.addProperty("milestone", milestone);
                return json;
            }
        }
    }

    private ModTriggers() {}
}
