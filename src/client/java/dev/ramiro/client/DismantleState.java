package dev.ramiro.client;

/** Added to LivingEntityRenderState by mixin. */
public interface DismantleState {
    void ramiro$set(int mode, float progress);
    int ramiro$mode();
    float ramiro$progress();
}
