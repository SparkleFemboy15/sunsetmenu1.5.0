package dev.sunsetmenu.mixin;

import dev.sunsetmenu.Config;
import dev.sunsetmenu.Extras;
import dev.sunsetmenu.HomeScreen;
import dev.sunsetmenu.Island;
import dev.sunsetmenu.SettingsScreen;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.sunsetmenu.Ui;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftClient.class)
abstract class MinecraftClientMixin {
    @Shadow public ClientWorld world;

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen sunsetmenu$replaceTitle(Screen screen) {
        if (screen == null && world != null) Ui.classic = false;
        boolean title = screen instanceof TitleScreen || (screen == null && world == null);
        return title && !Ui.classic ? new HomeScreen() : screen;
    }

    @Unique private boolean sunsetmenu$keyDown;

    @Inject(method = "tick", at = @At("TAIL"))
    private void sunsetmenu$tick(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        Island.tick(client);
        Extras.tick(client);
        boolean down = InputUtil.isKeyPressed(client.getWindow(), Config.get().key);
        if (down && !sunsetmenu$keyDown && (client.currentScreen == null || client.currentScreen instanceof HomeScreen)) {
            client.setScreen(new SettingsScreen(client.currentScreen));
        }
        sunsetmenu$keyDown = down;
    }
}
