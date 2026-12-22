package dev.ramiro.client;

import dev.ramiro.Ability;
import dev.ramiro.AbilityBooks;
import dev.ramiro.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class AbilityScreen extends Screen {
    private static final int[] ACCENT = {0x8A8A99, 0x7AD7FF, 0xFFD75E, 0xFF7A59, 0xB98A5A, 0x9D8CFF, 0x6BE38B};
    private final long opened = System.currentTimeMillis();

    public AbilityScreen() {
        super(Component.translatable("screen.ramiro.title"));
    }

    private int left() { return width / 2 - 130; }
    private int top() { return height / 2 - 93; }

    @Override
    protected void init() {
        for (Ability ability : Ability.values()) {
            int y = top() + 22 + ability.ordinal() * 23;
            for (int hand = 0; hand < 2; hand++) {
                boolean offhand = hand == 1;
                addRenderableWidget(Button.builder(Component.literal(offhand ? "R" : "L"), button -> {
                    ClientPlayNetworking.send(new Payloads.Equip(ability.ordinal(), offhand));
                    onClose();
                }).bounds(left() + 212 + hand * 23, y + 1, 21, 20).build());
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        float fade = Math.min(1.0F, (System.currentTimeMillis() - opened) / 180.0F);
        int l = left(), t = top();
        g.fill(l - 6, t - 4, l + 264, t + 188, Overlay.argb(0.85F * fade, 0x0C0C18));
        g.fillGradient(l - 6, t - 4, l + 264, t + 18, Overlay.argb(fade, 0x3A2A78), Overlay.argb(fade, 0x17132E));
        g.centeredText(font, title, width / 2, t + 3, 0xFFFFD75E);
        for (Ability ability : Ability.values()) {
            int y = t + 22 + ability.ordinal() * 23;
            g.fill(l, y, l + 208, y + 22, Overlay.argb(0.6F * fade, 0x22223A));
            g.fill(l, y, l + 2, y + 22, Overlay.argb(fade, ACCENT[ability.ordinal()]));
            g.item(AbilityBooks.stack(ability), l + 5, y + 3);
            g.text(font, Component.translatable(ability.key()), l + 25, y + 2, 0xFFFFFFFF);
            g.text(font, Component.translatable("ability.ramiro.desc_" + ability.id()), l + 25, y + 12, 0xFFA0A0BB);
        }
        super.extractRenderState(g);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
