package zen.client.mixin;

import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import zen.client.FlatItem;

@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements FlatItem {
	@Unique
	private boolean zen$resting;
	@Unique
	private boolean zen$block;
	@Unique
	private int zen$seed;

	@Override
	public void zen$remember(boolean resting, boolean block, int seed) {
		zen$resting = resting;
		zen$block = block;
		zen$seed = seed;
	}

	@Override
	public boolean zen$resting() {
		return zen$resting;
	}

	@Override
	public boolean zen$block() {
		return zen$block;
	}

	@Override
	public int zen$seed() {
		return zen$seed;
	}
}
