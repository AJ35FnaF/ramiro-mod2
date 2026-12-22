package dev.ramiro.client.mixin;

import dev.ramiro.client.DismantleState;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Subclasses call super.setupAnim first (which resets the pose), so offsets applied here
 * separate the top-level parts of players, mobs and armor without per-model code.
 */
@Mixin(Model.class)
public class ModelMixin {
    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void ramiro$dismantle(Object state, CallbackInfo ci) {
        if (!(state instanceof DismantleState d) || d.ramiro$progress() <= 0) return;
        Map<String, ModelPart> parts = ((ModelPartAccessor) (Object) ((Model<?>) (Object) this).root()).ramiro$children();
        // Many mobs hang everything off a single bone: go down until it branches
        while (parts.size() == 1) {
            Map<String, ModelPart> next = ((ModelPartAccessor) (Object) parts.values().iterator().next()).ramiro$children();
            if (next.isEmpty()) break;
            parts = next;
        }
        float p = d.ramiro$progress();
        parts.forEach((name, part) -> {
            int h = name.hashCode();
            float dx = name.startsWith("right") ? -1 : name.startsWith("left") ? 1 : ((h & 7) - 3.5F) / 5;
            float dy = name.equals("head") ? -1 : name.endsWith("leg") ? 0.3F : -0.2F;
            float dz = name.equals("body") ? 1 : (((h >> 3) & 7) - 3.5F) / 5;
            part.x += dx * p * 9;
            part.y += dy * p * 9;
            part.z += dz * p * 9;
            part.zRot += dx * p * 0.8F;
            part.xRot += dz * p * 0.8F;
            if (d.ramiro$mode() == 1) { // ash: rise and crumble
                part.y -= p * p * 12;
                float scale = 1.0F - p * p * 0.95F;
                part.xScale *= scale;
                part.yScale *= scale;
                part.zScale *= scale;
            }
        });
    }
}
