package dev.ramiro.client.mixin;

import dev.ramiro.client.DismantleState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public class LivingEntityRenderStateMixin implements DismantleState {
    @Unique private int ramiro$mode;
    @Unique private float ramiro$progress;

    @Override public void ramiro$set(int mode, float progress) { ramiro$mode = mode; ramiro$progress = progress; }
    @Override public int ramiro$mode() { return ramiro$mode; }
    @Override public float ramiro$progress() { return ramiro$progress; }
}
