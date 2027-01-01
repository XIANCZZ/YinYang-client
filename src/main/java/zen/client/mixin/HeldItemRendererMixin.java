package zen.client.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Feature;
import zen.client.ZenConfig;

/** Smaller, lower hands and a lower shield. Only how it looks: swings and blocking are unchanged. */
@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
	private void zen$shrink(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress,
							ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue,
							int light, CallbackInfo ci) {
		matrices.push();
		// Maps are read, so they keep their size.
		if (item.isOf(Items.FILLED_MAP)) return;
		if (ZenConfig.isOn(Feature.ITEM_POSITION)) {
			// Both hands move together; negative z is further away.
			matrices.translate((float) ZenConfig.itemX(), (float) ZenConfig.itemY(), (float) ZenConfig.itemZ());
		}
		if (ZenConfig.isOn(Feature.LOW_SHIELD) && item.isOf(Items.SHIELD)) {
			matrices.translate(0.0F, (float) -ZenConfig.shieldDrop(), 0.0F);
		}
		if (ZenConfig.isOn(Feature.SIDE_SHIELD) && item.isOf(Items.SHIELD)) {
			Arm held = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
			matrices.translate((float) ((held == Arm.RIGHT ? 1 : -1) * ZenConfig.shieldSide()), 0.0F, 0.0F);
		}
		if (ZenConfig.isOn(Feature.SMALL_HANDS)) {
			Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
			float side = arm == Arm.RIGHT ? 0.56F : -0.56F;
			float size = (float) ZenConfig.handSize();
			// Shrinks around the spot the item is held at; shrinking around the eye would look the same.
			matrices.translate(side, -0.32F - (float) ZenConfig.handDrop(), -0.72F);
			matrices.scale(size, size, size);
			matrices.translate(-side, 0.32F, 0.72F);
		}
	}

	@Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
	private void zen$restore(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress,
							 ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue,
							 int light, CallbackInfo ci) {
		matrices.pop();
	}
}
