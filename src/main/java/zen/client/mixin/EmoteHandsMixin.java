package zen.client.mixin;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Emotes;

/** Puts your sword away while you dance. */
@Mixin(HeldItemFeatureRenderer.class)
public class EmoteHandsMixin {
	@Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ArmedEntityRenderState;FF)V",
			at = @At("HEAD"), cancellable = true)
	private void zen$emptyHands(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, ArmedEntityRenderState state,
								float limbAngle, float limbDistance, CallbackInfo ci) {
		if (state instanceof PlayerEntityRenderState player && Emotes.posing(player)) ci.cancel();
	}
}
