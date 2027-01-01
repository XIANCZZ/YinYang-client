package zen.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Feature;
import zen.client.MainMenu;
import zen.client.ZenConfig;

/** Swaps the title screen's buttons, logo and background for Zen's own, when turned on. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	protected TitleScreenMixin(Text title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void zen$buttons(CallbackInfo ci) {
		if (!ZenConfig.isOn(Feature.MAIN_MENU)) return;
		clearChildren();
		MainMenu.build(this, this::addDrawableChild);
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void zen$render(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		if (!ZenConfig.isOn(Feature.MAIN_MENU)) return;
		ci.cancel();

		boolean own = MainMenu.background(this, context, mouseX, mouseY);
		if (!own) renderPanoramaBackground(context, deltaTicks);
		MainMenu.render(this, context, own);
		super.render(context, mouseX, mouseY, deltaTicks);
	}
}
