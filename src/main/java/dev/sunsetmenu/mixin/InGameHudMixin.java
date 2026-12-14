package dev.sunsetmenu.mixin;

import dev.sunsetmenu.Config;
import dev.sunsetmenu.Extras;
import dev.sunsetmenu.Island;
import dev.sunsetmenu.SettingsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
abstract class InGameHudMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void sunsetmenu$island(DrawContext c, RenderTickCounter counter, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || client.currentScreen instanceof SettingsScreen) return;
        float s = (float) client.getWindow().getScaleFactor();
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(1 / s, 1 / s);
        Extras.render(c, client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight());
        Island.render(c, client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight());
        c.getMatrices().popMatrix();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void sunsetmenu$crosshair(DrawContext c, RenderTickCounter counter, CallbackInfo ci) {
        if (Config.get().crosshair) ci.cancel();
    }
}
