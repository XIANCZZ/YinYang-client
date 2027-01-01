package zen.client.mixin;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Feature;
import zen.client.FlatItem;
import zen.client.ZenConfig;

/** Dropped items lie still on the ground and tumble while they fall. Idea from the author's Vynn Client. */
@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
	@Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V",
			at = @At("TAIL"))
	private void zen$look(ItemEntity entity, ItemEntityRenderState state, float tickProgress, CallbackInfo ci) {
		((FlatItem) state).zen$remember(entity.isOnGround() || entity.isTouchingWater(),
				entity.getStack().getItem() instanceof BlockItem, entity.getId());
	}

	@Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
			at = @At("HEAD"))
	private void zen$layFlat(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
							 CameraRenderState camera, CallbackInfo ci) {
		matrices.push();
		if (!ZenConfig.isOn(Feature.ITEM_PHYSICS)) return;
		FlatItem item = (FlatItem) state;
		float age = state.age;
		// These two values cancel the game's own bobbing and spinning.
		state.age = (float) (-Math.PI * 10);
		state.uniqueOffset = (float) (Math.PI / 2);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(Math.floorMod(item.zen$seed() * 47, 360)));
		if (!item.zen$resting()) {
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(age * 10 + Math.floorMod(item.zen$seed(), 90)));
		} else if (!item.zen$block()) {
			matrices.translate(0.0F, 0.03F, 0.0F);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
		}
	}

	@Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
			at = @At("RETURN"))
	private void zen$done(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
						  CameraRenderState camera, CallbackInfo ci) {
		matrices.pop();
	}
}
