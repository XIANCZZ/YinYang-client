package zen.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Backdrop;
import zen.client.Feature;
import zen.client.ZenConfig;

/** Uses Zen's background behind the other menus too (world list, servers, options). */
@Mixin(Screen.class)
public class ScreenMixin {
	@Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
	private void zen$backdrop(DrawContext context, float deltaTicks, CallbackInfo ci) {
		if (!ZenConfig.isOn(Feature.MAIN_MENU) || (Object) this instanceof LevelLoadingScreen) return;
		if (Backdrop.draw(context, 0, 0, context.getScaledWindowWidth() / 2, context.getScaledWindowHeight() / 2)) ci.cancel();
	}
}
