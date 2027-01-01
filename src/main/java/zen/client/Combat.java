package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;
import org.joml.Matrix3x2fStack;
import zen.client.mixin.OverlayTextureAccessor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** PvP helpers that only tell you things: damage numbers, totem pops, effect warnings, sounds and colours. */
public final class Combat {
	static final String[] SOUNDS = {"Ding", "Pling", "Bell", "Pop", "Arrow"};
	static final String[] HIT_COLOR_NAMES = {"White", "Cyan", "Green", "Yellow", "Purple", "Black"};
	static final int[] HIT_COLORS = {0xFFFFFFFF, 0xFF00E5FF, 0xFF3CFF5A, 0xFFFFE000, 0xFFB040FF, 0xFF000000};
	/** The red the game uses, put back when the feature is off. */
	private static final int VANILLA_HURT = 0xB2FF0000;
	private static final long NUMBER_LIFE = 900;

	/** Someone you have swung at, and the health they had last tick. */
	private static final class Watched {
		LivingEntity entity;
		float health;
		long until;
	}

	private record Number(double x, double y, double z, float amount, long at, double drift) {
	}

	private static final Map<Integer, Watched> watched = new HashMap<>();
	private static final List<Number> numbers = new ArrayList<>();
	private static final Map<String, Integer> pops = new HashMap<>();
	private static final Set<String> warned = new HashSet<>();
	private static Object world;
	private static int paintedHurt = VANILLA_HURT;

	private Combat() {
	}

	/** You swung at something: watch its health for a moment. */
	static void attack(Entity entity) {
		if (!(entity instanceof LivingEntity living)) return;
		FightRecap.swung();
		Watched one = watched.computeIfAbsent(entity.getId(), id -> new Watched());
		if (one.entity != living) {
			one.entity = living;
			one.health = living.getHealth() + living.getAbsorptionAmount();
		}
		one.until = System.currentTimeMillis() + 2000;
	}

	/** A hit of yours landed. */
	static void landed(MinecraftClient client) {
		if (ZenConfig.isOn(Feature.HIT_SOUND)) playHit(client);
	}

	static void playHit(MinecraftClient client) {
		client.getSoundManager().play(switch (ZenConfig.hitSound()) {
			case 1 -> PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING, 1.6F);
			case 2 -> PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_BELL, 1.4F);
			case 3 -> PositionedSoundInstance.ui(SoundEvents.ENTITY_ITEM_PICKUP, 1.2F);
			case 4 -> PositionedSoundInstance.ui(SoundEvents.ENTITY_ARROW_HIT_PLAYER, 1.0F);
			default -> PositionedSoundInstance.ui(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F);
		});
	}

	static void tick(MinecraftClient client) {
		paintHurt(client);
		if (client.world != world) {
			world = client.world;
			watched.clear();
			numbers.clear();
			pops.clear();
			warned.clear();
			FightRecap.reset();
		}
		if (client.world == null || client.player == null) return;
		long now = System.currentTimeMillis();

		watched.values().removeIf(one -> {
			float health = one.entity.getHealth() + one.entity.getAbsorptionAmount();
			float lost = one.health - health;
			if (lost > 0.01F) FightRecap.dealt(lost);
			if (lost > 0.01F && ZenConfig.isOn(Feature.DAMAGE_NUMBERS)) {
				numbers.add(new Number(one.entity.getX(), one.entity.getY() + one.entity.getHeight() * 0.8, one.entity.getZ(),
						lost, now, (Math.random() - 0.5) * 18));
			}
			one.health = health;
			return now > one.until || one.entity.isRemoved();
		});
		numbers.removeIf(number -> now - number.at() > NUMBER_LIFE);

		FightRecap.tick(client, client.player);
		warnEffects(client.player);
	}

	/** Once per effect, when a helpful one has ten seconds left. */
	private static void warnEffects(PlayerEntity player) {
		Set<String> ending = new HashSet<>();
		for (StatusEffectInstance effect : player.getStatusEffects()) {
			if (effect.isInfinite() || effect.getDuration() > 200 || !effect.getEffectType().value().isBeneficial()) continue;
			String name = effect.getEffectType().value().getName().getString();
			ending.add(name);
			// A very short effect was never "running out".
			if (warned.add(name) && effect.getDuration() > 100 && ZenConfig.isOn(Feature.EFFECT_WARNING)) {
				ZenHud.notice(name + " is running out");
				MinecraftClient.getInstance().getSoundManager()
						.play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING, 0.8F));
			}
		}
		warned.retainAll(ending);
	}

	/** Called when the server says someone's totem went off. */
	public static void popped(Entity entity) {
		if (!(entity instanceof PlayerEntity player) || !ZenConfig.isOn(Feature.TOTEM_POPS)) return;
		String name = player.getName().getString();
		int count = pops.merge(name, 1, Integer::sum);
		String who = player == MinecraftClient.getInstance().player ? "You" : name;
		ZenHud.notice(who + " popped " + count + (count == 1 ? " totem" : " totems"));
	}

	public static void died(Entity entity) {
		MinecraftClient client = MinecraftClient.getInstance();
		// Only something you swung at a moment ago.
		if (ZenConfig.isOn(Feature.KILL_EFFECT) && watched.containsKey(entity.getId()) && client.world != null) burst(client, entity);
		if (entity instanceof PlayerEntity player) pops.remove(player.getName().getString());
	}

	static final String[] KILL_EFFECTS = {"Flames", "Hearts", "Totem", "Sparks", "Lightning", "Soul", "Portal",
			"End rods", "Snow", "Notes", "Cherry", "Sculk", "Boom"};

	private static void burst(MinecraftClient client, Entity entity) {
		net.minecraft.particle.SimpleParticleType particle = switch (ZenConfig.killEffect()) {
			case 1 -> net.minecraft.particle.ParticleTypes.HEART;
			case 2 -> net.minecraft.particle.ParticleTypes.TOTEM_OF_UNDYING;
			case 3 -> net.minecraft.particle.ParticleTypes.FIREWORK;
			case 4 -> net.minecraft.particle.ParticleTypes.ELECTRIC_SPARK;
			case 5 -> net.minecraft.particle.ParticleTypes.SOUL;
			case 6 -> net.minecraft.particle.ParticleTypes.REVERSE_PORTAL;
			case 7 -> net.minecraft.particle.ParticleTypes.END_ROD;
			case 8 -> net.minecraft.particle.ParticleTypes.SNOWFLAKE;
			case 9 -> net.minecraft.particle.ParticleTypes.NOTE;
			case 10 -> net.minecraft.particle.ParticleTypes.CHERRY_LEAVES;
			case 11 -> net.minecraft.particle.ParticleTypes.SCULK_SOUL;
			case 12 -> net.minecraft.particle.ParticleTypes.EXPLOSION;
			default -> net.minecraft.particle.ParticleTypes.SOUL_FIRE_FLAME;
		};
		if (ZenConfig.killEffect() == 4) {
			// A bolt only you see and hear: a jagged column of sparks.
			double x = entity.getX();
			double z = entity.getZ();
			for (int i = 0; i < 60; i++) {
				if (i % 8 == 0) {
					x += (Math.random() - 0.5) * 0.5;
					z += (Math.random() - 0.5) * 0.5;
				}
				client.world.addParticleClient(particle, x, entity.getY() + i * 0.12, z, 0, 0, 0);
			}
			client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.4F));
			return;
		}
		int pieces = ZenConfig.killEffect() == 12 ? 4 : 30;
		for (int i = 0; i < pieces; i++) {
			client.world.addParticleClient(particle,
					entity.getX() + (Math.random() - 0.5) * entity.getWidth(),
					entity.getY() + Math.random() * entity.getHeight(),
					entity.getZ() + (Math.random() - 0.5) * entity.getWidth(),
					(Math.random() - 0.5) * 0.2, Math.random() * 0.2, (Math.random() - 0.5) * 0.2);
		}
	}

	static int pops(LivingEntity living) {
		if (!ZenConfig.isOn(Feature.TOTEM_POPS) || !(living instanceof PlayerEntity)) return 0;
		return pops.getOrDefault(living.getName().getString(), 0);
	}

	/** Numbers that float up from whoever you hit. */
	static void render(DrawContext context) {
		if (numbers.isEmpty() || !ZenConfig.isOn(Feature.DAMAGE_NUMBERS)) return;
		Projection view = Projection.of(context);
		long now = System.currentTimeMillis();
		for (Number number : numbers) {
			Projection.Point point = view.project(number.x(), number.y(), number.z());
			if (point == null) continue;
			float age = Math.min(1.0F, (now - number.at()) / (float) NUMBER_LIFE);
			String text = number.amount() >= 10 || number.amount() == Math.floor(number.amount())
					? String.valueOf(Math.round(number.amount())) : String.format("%.1f", number.amount());
			int color = number.amount() >= 8 ? Ui.BAD : number.amount() >= 4 ? Ui.WARN : Ui.TEXT;
			Matrix3x2fStack matrices = context.getMatrices();
			matrices.pushMatrix();
			matrices.translate((float) (point.x() + 14 + number.drift()), (float) (point.y() - age * 20));
			float scale = age < 0.12F ? 1.5F - age * 4 : 1.0F;
			matrices.scale(scale, scale);
			Ui.drawCentered(context, text, 0, -4, Ui.withAlpha(color, 1.0F - age * age), true, 1.0F);
			matrices.popMatrix();
		}
	}

	/** Repaints the red rows of the game's hurt overlay. */
	private static void paintHurt(MinecraftClient client) {
		int wanted = ZenConfig.isOn(Feature.HIT_COLOR) ? (HIT_COLORS[ZenConfig.hitColor()] & 0xFFFFFF) | 0x80000000 : VANILLA_HURT;
		if (wanted == paintedHurt || client.gameRenderer == null) return;
		NativeImageBackedTexture texture = ((OverlayTextureAccessor) client.gameRenderer.getOverlayTexture()).zen$texture();
		NativeImage image = texture.getImage();
		if (image == null) return;
		for (int y = 0; y < 8; y++) {
			for (int x = 0; x < 16; x++) image.setColorArgb(x, y, wanted);
		}
		texture.upload();
		paintedHurt = wanted;
	}

	/** True when someone else's chat line has your name in it. */
	public static boolean mentions(String line) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.NAME_ALERT) || client.player == null) return false;
		// Only the message counts, not who said it: the part after the first ":" or ">".
		int colon = line.indexOf(':');
		int arrow = line.indexOf('>');
		int split = colon < 0 ? arrow : arrow < 0 ? colon : Math.min(colon, arrow);
		if (split < 0) return false;
		Pattern name = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(client.player.getName().getString()) + "(?![A-Za-z0-9_])",
				Pattern.CASE_INSENSITIVE);
		return !name.matcher(line.substring(0, split)).find() && name.matcher(line.substring(split + 1)).find();
	}

	public static void alert() {
		MinecraftClient.getInstance().getSoundManager()
				.play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_BELL, 1.2F));
		ZenHud.notice("Someone said your name");
	}
}
