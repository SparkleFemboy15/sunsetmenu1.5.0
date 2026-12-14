package dev.sunsetmenu.mixin;

import dev.sunsetmenu.HomeScreen;
import dev.sunsetmenu.Ui;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sunset background and soft fade-in for vanilla menus. */
@Mixin(Screen.class)
abstract class ScreenMixin {
    @Unique private static Object sunsetmenu$current;
    @Unique private static long sunsetmenu$since;

    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
    private void sunsetmenu$background(DrawContext context, float delta, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        Ui.background(context, self.width, self.height, 1);
        ci.cancel();
    }

    @Inject(method = "renderWithTooltip", at = @At("TAIL"))
    private void sunsetmenu$fadeIn(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        if (sunsetmenu$current != self) {
            sunsetmenu$current = self;
            sunsetmenu$since = System.nanoTime();
        }
        float left = 1 - Ui.ease((System.nanoTime() - sunsetmenu$since) / 3.5e8f);
        if (left <= 0.004f || self instanceof HomeScreen || self instanceof dev.sunsetmenu.SettingsScreen) return;
        context.createNewRootLayer();
        if (MinecraftClient.getInstance().world == null) Ui.background(context, self.width, self.height, left);
        else if (self instanceof GameMenuScreen) context.fill(0, 0, self.width, self.height, Ui.color(0x100818, 0.6f * left));
    }
}
