package zen.client;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.ShieldItem;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/** Crystal, anchor, mace, pearl and shield help. Nothing here presses a button for you. */
public final class WeaponAids {
	/** When you last swung at each entity, to tell whose shield you knocked down. */
	private static final Map<Integer, Long> swings = new HashMap<>();

	private WeaponAids() {
	}

	/** Your hit on a crystal has been sent: stop drawing it now instead of a ping later. */
	public static void attacked(Entity target) {
		MinecraftClient client = MinecraftClient.getInstance();
		long now = System.currentTimeMillis();
		swings.values().removeIf(at -> now - at > 2000);
		swings.put(target.getId(), now);
		if (!ZenConfig.isOn(Feature.CRYSTAL_OPTIMIZER) || !(target instanceof EndCrystalEntity)
				|| client.world == null || client.player == null) return;
		// With weakness a punch may not break it, so leave that to the server.
		if (client.player.hasStatusEffect(StatusEffects.WEAKNESS)) return;
		client.world.removeEntity(target.getId(), Entity.RemovalReason.KILLED);
	}

	/** True when using this hand on this block will blow up a respawn anchor. */
	public static boolean willExplode(ClientPlayerEntity player, Hand hand, BlockPos pos) {
		if (!ZenConfig.isOn(Feature.ANCHOR_OPTIMIZER)) return false;
		World world = MinecraftClient.getInstance().world;
		if (world == null || world.getRegistryKey() == World.NETHER) return false;
		BlockState state = world.getBlockState(pos);
		if (!state.isOf(Blocks.RESPAWN_ANCHOR)) return false;
		int charges = state.get(RespawnAnchorBlock.CHARGES);
		if (charges == 0) return false;
		// Glowstone in either hand charges it instead, until it is full.
		if (charges < 4 && (player.getStackInHand(hand).isOf(Items.GLOWSTONE)
				|| player.getOffHandStack().isOf(Items.GLOWSTONE))) return false;
		// Sneaking with something in hand places it against the anchor.
		return !player.isSneaking() || player.getMainHandStack().isEmpty() && player.getOffHandStack().isEmpty();
	}

	public static void exploded(BlockPos pos) {
		World world = MinecraftClient.getInstance().world;
		// The server sends the real block back if it disagrees.
		if (world != null) world.setBlockState(pos, Blocks.AIR.getDefaultState(), 11);
	}

	/** The game played the sound of a shield being knocked down. */
	public static void shieldSound(double x, double y, double z) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.SHIELD_BREAK) || client.world == null || client.player == null) return;
		for (PlayerEntity player : client.world.getPlayers()) {
			if (player.squaredDistanceTo(x, y, z) > 1.0) continue;
			if (player == client.player) {
				ZenHud.notice("Your shield is down");
			} else if (System.currentTimeMillis() - swings.getOrDefault(player.getId(), 0L) < 1500) {
				ZenHud.notice("You broke " + player.getName().getString() + "'s shield");
				client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.ENTITY_ARROW_HIT_PLAYER, 0.8F));
			}
			return;
		}
	}

	/** The extra damage a mace hit gets from falling this far, as the game works it out. */
	static double smashBonus(double fall, int density) {
		if (fall <= 1.5) return 0;
		double base = fall <= 3 ? 4 * fall : fall <= 8 ? 12 + 2 * (fall - 3) : 22 + (fall - 8);
		return base + 0.5 * density * fall;
	}

	private static int density(ItemStack mace) {
		for (var entry : mace.getEnchantments().getEnchantmentEntries()) {
			if (entry.getKey().matchesKey(Enchantments.DENSITY)) return entry.getIntValue();
		}
		return 0;
	}

	static void render(DrawContext context, MinecraftClient client, PlayerEntity player) {
		double x = context.getScaledWindowWidth() / 2.0;
		double y = context.getScaledWindowHeight() / 2.0 + 48;

		if (ZenConfig.isOn(Feature.MACE_SMASH) && player.getMainHandStack().isOf(Items.MACE)
				&& !player.isOnGround() && !player.isGliding()) {
			double bonus = smashBonus(player.fallDistance, density(player.getMainHandStack()));
			if (bonus > 0) y = row(context, "Smash +" + Math.round(bonus), x, y, Ui.accent());
		}

		if (ZenConfig.isOn(Feature.SHIELD_STATUS)) {
			ItemStack shield = player.getOffHandStack().getItem() instanceof ShieldItem ? player.getOffHandStack()
					: player.getMainHandStack().getItem() instanceof ShieldItem ? player.getMainHandStack() : null;
			if (shield != null) {
				float left = player.getItemCooldownManager().getCooldownProgress(shield, 0.0F);
				if (left > 0) y = row(context, "Shield down " + Math.round(left * 100) + "%", x, y, Ui.BAD);
				else if (player.isBlocking()) y = row(context, "Blocking", x, y, Ui.GOOD);
				else if (player.isUsingItem() && player.getActiveItem() == shield) y = row(context, "Raising shield", x, y, Ui.WARN);
			}
			if (client.targetedEntity instanceof PlayerEntity target && target.isBlocking()) {
				y = row(context, "Their shield is up", x, y, Ui.WARN);
			}
		}

		if (ZenConfig.isOn(Feature.PEARL_TRACKER)) {
			float left = player.getItemCooldownManager().getCooldownProgress(new ItemStack(Items.ENDER_PEARL), 0.0F);
			if (left > 0) row(context, String.format(java.util.Locale.ROOT, "Pearl %.1fs", left), x, y, Ui.WARN);
			markPearls(context, client, player);
		}
	}

	private static double row(DrawContext context, String text, double x, double y, int color) {
		Ui.drawCentered(context, text, x, y, color, true, 0.85F);
		return y + 10;
	}

	/** How far away each pearl you threw is, drawn over it. */
	private static void markPearls(DrawContext context, MinecraftClient client, PlayerEntity player) {
		Projection view = null;
		float tick = client.getRenderTickCounter().getTickProgress(false);
		for (Entity entity : client.world.getEntities()) {
			if (!(entity instanceof EnderPearlEntity pearl) || pearl.getOwner() != player) continue;
			if (view == null) view = Projection.of(context);
			Vec3d at = pearl.getLerpedPos(tick);
			Projection.Point point = view.project(at.x, at.y + 0.5, at.z);
			if (point == null) continue;
			row(context, "Pearl " + Math.round(Math.sqrt(pearl.squaredDistanceTo(player))) + "m", point.x(), point.y() - 8, Ui.accent());
		}
	}
}
