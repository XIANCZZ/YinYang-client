package zen.client;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.collection.DefaultedList;
import zen.client.mixin.HandledScreenAccessor;

/** A look inside the shulker box under your pointer. */
final class ShulkerPeek {
	private ShulkerPeek() {
	}

	static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof HandledScreen<?>)) return;
			ScreenEvents.afterRender(screen).register((current, context, mouseX, mouseY, delta) -> {
				Slot slot = ((HandledScreenAccessor) current).zen$focusedSlot();
				if (slot != null) draw(context, slot.getStack(), mouseX, mouseY, current.width, current.height);
			});
		});
	}

	static void draw(DrawContext context, ItemStack box, int mouseX, int mouseY, int screenWidth, int screenHeight) {
		if (!ZenConfig.isOn(Feature.SHULKER_PEEK) || !(box.getItem() instanceof BlockItem item)
				|| !(item.getBlock() instanceof ShulkerBoxBlock)) return;
		ContainerComponent contents = box.get(DataComponentTypes.CONTAINER);
		if (contents == null) return;
		DefaultedList<ItemStack> stacks = DefaultedList.ofSize(27, ItemStack.EMPTY);
		contents.copyTo(stacks);

		int width = 9 * 18 + 8;
		int height = 3 * 18 + 8;
		// Above the pointer, clear of the game's own tooltip; below that tooltip when there is no room.
		int x = Math.clamp(mouseX - width / 2, 2, Math.max(2, screenWidth - width - 2));
		int y = mouseY - height - 20;
		if (y < 2) y = Math.min(mouseY + 52, Math.max(2, screenHeight - height - 2));

		context.createNewRootLayer();
		Ui.rrect(context, x, y, width, height, 6, 0xF21E1E1E, 0xF2101010);
		Ui.ring(context, x, y, width, height, 6, 1, Ui.withAlpha(Ui.accent(), 0.7F));
		MinecraftClient client = MinecraftClient.getInstance();
		for (int i = 0; i < 27; i++) {
			int slotX = x + 5 + i % 9 * 18;
			int slotY = y + 5 + i / 9 * 18;
			Ui.rrect(context, slotX, slotY, 16, 16, 3, Ui.withAlpha(0xFFFFFF, 0.07F));
			ItemStack stack = stacks.get(i);
			if (stack.isEmpty()) continue;
			context.drawItem(stack, slotX, slotY);
			context.drawStackOverlay(client.textRenderer, stack, slotX, slotY);
		}
	}
}
