package dev.sunsetmenu.mixin;

import dev.sunsetmenu.Island;
import dev.sunsetmenu.SettingsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** With chat open: left button drags the island, right button opens settings. */
@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void sunsetmenu$click(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        double s = client.getWindow().getScaleFactor(), x = click.x() * s, y = click.y() * s;
        if (!Island.contains(x, y)) return;
        if (click.button() == 0) Island.startDrag(x, y);
        else if (click.button() == 1) client.setScreen(new SettingsScreen(null));
        cir.setReturnValue(true);
    }
}
