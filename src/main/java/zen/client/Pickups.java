package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Watches the inventory and remembers what was just gained. */
public final class Pickups {
	static final long SHOWN_FOR = 3000;
	private static final int ROWS = 3;

	/** One line of the log. */
	public static final class Entry {
		public final Item item;
		public int amount;
		public long at;

		private Entry(Item item, int amount) {
			this.item = item;
			this.amount = amount;
			this.at = System.currentTimeMillis();
		}
	}

	private static final List<Entry> entries = new ArrayList<>();
	private static Map<Item, Integer> previous;
	private static PlayerEntity owner;

	private Pickups() {
	}

	static List<Entry> recent() {
		long cutoff = System.currentTimeMillis() - SHOWN_FOR;
		entries.removeIf(entry -> entry.at < cutoff);
		return entries;
	}

	static void tick(MinecraftClient client) {
		PlayerEntity player = client.player;
		if (player == null) {
			previous = null;
			entries.clear();
			return;
		}
		Map<Item, Integer> now = new HashMap<>();
		PlayerInventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.size(); slot++) {
			ItemStack stack = inventory.getStack(slot);
			if (!stack.isEmpty()) now.merge(stack.getItem(), stack.getCount(), Integer::sum);
		}
		// Shuffling items around in a container is not a pickup, and neither is joining.
		boolean quiet = player != owner || previous == null || client.currentScreen instanceof HandledScreen<?>
				|| player.age < 40;
		if (!quiet) {
			for (Map.Entry<Item, Integer> held : now.entrySet()) {
				int gained = held.getValue() - previous.getOrDefault(held.getKey(), 0);
				if (gained > 0) add(held.getKey(), gained);
			}
		}
		owner = player;
		previous = now;
	}

	private static void add(Item item, int amount) {
		for (Entry entry : recent()) {
			if (entry.item == item) {
				entry.amount += amount;
				entry.at = System.currentTimeMillis();
				return;
			}
		}
		entries.add(new Entry(item, amount));
		if (entries.size() > ROWS) entries.remove(0);
	}
}
