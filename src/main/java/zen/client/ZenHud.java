package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PotionItem;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ZenHud {
	private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("h:mm a");

	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND
	};
	private static final Item[] COUNTED_ITEMS = {
			Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW
	};

	private static final float[] keyFade = new float[7];
	private static final int[] fpsHistory = new int[40];
	private static long lastSample;
	private static long lastFrame;
	private static float frameDelta;

	/** Hides everything Zen draws on screen, switched with H. */
	static boolean hidden;

	private static PlayerEntity lastPlayer;
	private static long sessionStart;

	private static String notice;
	private static long noticeAt;

	private ZenHud() {
	}

	public static void notice(String text) {
		notice = text;
		noticeAt = System.currentTimeMillis();
	}

	/** How far the game's pop ups move down so they clear the keystrokes. */
	public static float toastShift(int screenWidth) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (hidden || client.player == null || !ZenConfig.isOn(Feature.KEYSTROKES)) return 0;
		int height = client.getWindow().getScaledHeight();
		double[] keys = HudBox.KEYSTROKES.bounds(screenWidth, height);
		// Only when the keystrokes sit in the pop ups' corner.
		if (keys[0] + keys[2] < screenWidth - 160 || keys[1] > 40) return 0;
		return (float) (keys[1] + keys[3] + 2);
	}

	/**
	 * True for a marker that would be drawn over your own character in third person.
	 */
	static boolean overSelf(double x, double y, int width, int height) {
		return MinecraftClient.getInstance().options.getPerspective() == net.minecraft.client.option.Perspective.THIRD_PERSON_BACK
				&& Math.abs(x - width / 2.0) < height * 0.11 && y > height * 0.36 && y < height * 0.80;
	}

	public static void render(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		PlayerEntity player = client.player;
		if (player == null || client.options.hudHidden || client.debugHudEntryList.isF3Enabled()) return;

		if (hidden) {
			renderNotice(context);
			return;
		}

		// Under everything else: the warning glow, then the markers out in the world.
		renderLowHealth(context, player);
		HealthBars.render(context, client.getRenderTickCounter().getTickProgress(false));
		LootBeams.names(context, client.getRenderTickCounter().getTickProgress(false));
		TntTimer.render(context, client.getRenderTickCounter().getTickProgress(false));
		Waypoints.renderMarkers(context);
		Combat.render(context);

		long now = System.nanoTime();
		frameDelta = Math.min(0.1F, (now - lastFrame) / 1.0e9F);
		lastFrame = now;

		if (player != lastPlayer) {
			lastPlayer = player;
			sessionStart = System.currentTimeMillis();
		}

		renderLines(context, client, player);
		if (ZenConfig.isOn(Feature.POTIONS)) scoped(context, HudBox.POTIONS, () -> renderEffects(context, player));
		if (ZenConfig.isOn(Feature.MINIMAP)) scoped(context, HudBox.MINIMAP, () -> Minimap.render(context, client));
		if (ZenConfig.isOn(Feature.COMPASS)) scoped(context, HudBox.COMPASS, () -> renderCompass(context, player));
		if (ZenConfig.isOn(Feature.FPS_GRAPH)) scoped(context, HudBox.GRAPH, () -> renderGraph(context, client));
		if (ZenConfig.isOn(Feature.KEYSTROKES)) scoped(context, HudBox.KEYSTROKES, () -> renderKeystrokes(context));
		if (ZenConfig.isOn(Feature.ARMOR)) scoped(context, HudBox.ARMOR, () -> renderArmor(context, player));
		if (ZenConfig.isOn(Feature.ITEM_COUNTS) || ZenConfig.isOn(Feature.POTION_COUNT)) scoped(context, HudBox.ITEMS, () -> renderItemCounts(context, player));
		if (ZenConfig.isOn(Feature.INVENTORY)) scoped(context, HudBox.INVENTORY, () -> renderInventory(context, client, player));
		if (ZenConfig.isOn(Feature.PICKUPS)) scoped(context, HudBox.PICKUPS, () -> renderPickups(context));
		if (ZenConfig.isOn(Feature.TARGET_HUD)) scoped(context, HudBox.TARGET, () -> renderTarget(context, client, player));
		// With the armor box on, the warning is drawn as part of it.
		if (ZenConfig.isOn(Feature.LOW_ARMOR) && !ZenConfig.isOn(Feature.ARMOR)) renderArmorWarning(context, player);
		if (ZenConfig.isOn(Feature.COMBO)) renderCombo(context);
		renderCombatAids(context, client, player);
		renderNotice(context);
	}

	/** Draws one HUD box at its own size and with its own glass look. */
	private static void scoped(DrawContext context, HudBox box, Runnable draw) {
		float scale = (float) box.scale();
		context.getMatrices().pushMatrix();
		if (scale != 1.0F) context.getMatrices().scale(scale, scale);
		Ui.beginBox(box);
		try {
			draw.run();
		} finally {
			Ui.endBox();
			context.getMatrices().popMatrix();
		}
	}

	// ------------------------------------------------------------ text lines

	private static final double LINE = 13;

	/** One line of text in a box of its own: a quiet label and a value. */
	record Line(String label, String value, int color) {
		Line(String label, String value) {
			this(label, value, Ui.TEXT);
		}
	}

	/** What a text box says right now, or null when it has nothing to say. */
	static Line line(HudBox box, MinecraftClient client, PlayerEntity player) {
		return switch (box) {
			case FPS -> {
				int fps = client.getCurrentFps();
				yield new Line("FPS", String.valueOf(fps), fps >= 60 ? Ui.GOOD : fps >= 30 ? Ui.WARN : Ui.BAD);
			}
			case PING -> {
				if (client.getNetworkHandler() == null) yield null;
				PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(player.getUuid());
				if (entry == null) yield null;
				int ping = entry.getLatency();
				yield new Line("Ping", ping + " ms", ping <= 80 ? Ui.GOOD : ping <= 150 ? Ui.WARN : Ui.BAD);
			}
			case CPS -> new Line("CPS", ClickCounter.LEFT.perSecond() + "  |  " + ClickCounter.RIGHT.perSecond());
			case COORDS -> {
				// The way you face sits on the same line to save space.
				String facing = player.getHorizontalFacing().asString().substring(0, 1).toUpperCase();
				yield new Line("XYZ", String.format("%.0f  %.0f  %.0f  %s", player.getX(), player.getY(), player.getZ(), facing));
			}
			case REACH -> client.targetedEntity instanceof LivingEntity && client.crosshairTarget != null
					? new Line("Reach", String.format("%.1f m", client.crosshairTarget.getPos().distanceTo(player.getEyePos())), Ui.accent())
					: null;
			case BLOCKS -> player.getMainHandStack().getItem() instanceof net.minecraft.item.BlockItem block
					? new Line("Blocks", String.valueOf(player.getInventory().count(block))) : null;
			case SATURATION -> new Line("Saturation", String.format("%.1f", player.getHungerManager().getSaturationLevel()));
			case ROTATION -> new Line("Look", String.format("%.0f  %.0f", MathHelper.wrapDegrees(player.getYaw()), player.getPitch()));
			case FALL -> player.fallDistance > 0.5
					? new Line("Falling", String.format("%.1f m", player.fallDistance), player.fallDistance > 3 ? Ui.WARN : Ui.TEXT)
					: null;
			case HEIGHT -> {
				// Only near the top: lower down there is nothing to worry about.
				int room = client.world.getTopYInclusive() - player.getBlockY();
				yield room <= 32 ? new Line("Build room", String.valueOf(Math.max(0, room)), room <= 5 ? Ui.BAD : Ui.WARN) : null;
			}
			case TPS -> {
				double tps = ServerClock.tps();
				yield tps < 0 ? null : new Line("TPS", String.format("%.1f", tps), tps >= 18 ? Ui.GOOD : tps >= 12 ? Ui.WARN : Ui.BAD);
			}
			case LAG -> {
				double quiet = ServerClock.quietSeconds();
				yield quiet < 2.5 ? null : new Line("Server quiet", String.format("%.0f s", quiet), Ui.BAD);
			}
			case LOOKING -> client.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult hit
					&& hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK
					? new Line("Block", client.world.getBlockState(hit.getBlockPos()).getBlock().getName().getString())
					: null;
			case ENTITIES -> {
				int count = 0;
				for (Entity ignored : client.world.getEntities()) count++;
				yield new Line("Entities", String.valueOf(count));
			}
			case BORDER -> {
				double room = client.world.getWorldBorder().getDistanceInsideBorder(player.getX(), player.getZ());
				yield room <= 64 ? new Line("Border", String.format("%.0f m", Math.max(0, room)), room <= 10 ? Ui.BAD : Ui.WARN) : null;
			}
			case CLOCK -> new Line("Time", LocalTime.now().format(CLOCK_FORMAT));
			case DAY -> {
				long time = ZenConfig.isOn(Feature.ALWAYS_DAY) ? ZenClient.realTimeOfDay : client.world.getTimeOfDay();
				yield new Line("Day", String.valueOf(time / 24000L));
			}
			case BIOME -> new Line("Biome", client.world.getBiome(player.getBlockPos()).getKey()
					.map(key -> capitalize(key.getValue().getPath().replace('_', ' ')))
					.orElse("Unknown"));
			case SPEED -> new Line("Speed", String.format("%.1f b/s", ZenClient.speed));
			case SERVER -> client.getCurrentServerEntry() == null ? null
					: new Line("Server", client.getCurrentServerEntry().address);
			case DATE -> new Line("Date", java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy")));
			case PLAYERS -> client.getNetworkHandler() == null ? null
					: new Line("Players", String.valueOf(client.getNetworkHandler().getPlayerList().size()));
			case DEATHS -> new Line("Deaths", String.valueOf(ZenClient.deaths));
			case TRAVELLED -> new Line("Travelled", String.format("%.0f m", ZenClient.travelled));
			case DEATH -> {
				double[] death = ZenClient.deathPos;
				yield death == null ? null
						: new Line("Died at", String.format("%.0f  %.0f  %.0f", death[0], death[1], death[2]), Ui.BAD);
			}
			case SESSION -> {
				long seconds = (System.currentTimeMillis() - sessionStart) / 1000;
				yield new Line("Session", seconds >= 3600
						? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
						: String.format("%d:%02d", seconds / 60, seconds % 60));
			}
			case LIGHT -> {
				int light = client.world.getLightLevel(player.getBlockPos());
				yield new Line("Light", String.valueOf(light), light >= 8 ? Ui.GOOD : light > 0 ? Ui.WARN : Ui.BAD);
			}
			case NETHER -> {
				boolean inNether = client.world.getRegistryKey() == World.NETHER;
				double factor = inNether ? 8.0 : 1.0 / 8.0;
				yield new Line(inNether ? "Overworld" : "Nether",
						String.format("%.0f  %.0f", player.getX() * factor, player.getZ() * factor));
			}
			case MEMORY -> {
				Runtime runtime = Runtime.getRuntime();
				long used = (runtime.totalMemory() - runtime.freeMemory()) / 1_048_576;
				yield new Line("Memory", used + " / " + runtime.maxMemory() / 1_048_576 + " MB");
			}
			case SPRINT -> movement(client, player);
			default -> null;
		};
	}

	/** Whether you are sprinting or sneaking, and whether a toggle is doing it. */
	private static Line movement(MinecraftClient client, PlayerEntity player) {
		String state = null;
		boolean toggled = false;
		if (player.getAbilities().flying) {
			state = "Flying";
		} else if (player.isSneaking()) {
			toggled = ZenConfig.isOn(Feature.TOGGLE_SNEAK) || client.options.getSneakToggled().getValue();
			state = "Sneaking (" + (toggled ? "Toggled" : "Held") + ")";
		} else if (ZenConfig.isOn(Feature.TOGGLE_SPRINT) || client.options.getSprintToggled().getValue() && client.options.sprintKey.isPressed()) {
			toggled = true;
			state = "Sprinting (Toggled)";
		} else if (player.isSprinting()) {
			state = client.options.sprintKey.isPressed() ? "Sprinting (Held)" : "Sprinting";
		}
		return state == null ? null : new Line("", state, toggled ? Ui.accent() : Ui.TEXT);
	}

	/** Something to show in the menu while the real value is not there. */
	static Line sample(HudBox box) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player != null && client.world != null) {
			Line real = line(box, client, client.player);
			if (real != null) return real;
		}
		return box == HudBox.SPRINT ? new Line("", "Sprinting (Toggled)", Ui.accent()) : new Line(box.label, "123");
	}

	static double lineWidth(HudBox box, Line line) {
		double width = Ui.width(line.value(), true, 1.0F) + 11;
		if (ZenConfig.boxLabel(box) && !line.label().isEmpty()) width += Ui.width(line.label(), false, 1.0F) + 8;
		return width;
	}

	/** Draws one text box. Call between {@link Ui#beginBox} and {@link Ui#endBox}. */
	static void drawLine(DrawContext context, HudBox box, Line line, double x, double y, double width) {
		boolean panel = Ui.hasPanel();
		if (panel) Ui.glass(context, x, y, width, LINE, 5);
		// Text over see-through glass needs a drop shadow and brighter labels to stay readable.
		boolean liquid = panel && Glass.ready();
		boolean shadowed = !panel || liquid || Ui.backdropOpacity() < 0.15F;
		int chosen = ZenConfig.boxTextColor(box);
		int color = chosen == 0 ? line.color() : ZenConfig.textColors()[chosen];
		if (ZenConfig.boxLabel(box) && !line.label().isEmpty()) {
			Ui.draw(context, line.label(), x + 5.5, y + 2.6, liquid ? 0xFFD4D4D4 : Ui.MUTED, false, 1.0F, shadowed);
			Ui.draw(context, line.value(), x + width - 5.5 - Ui.width(line.value(), true, 1.0F), y + 2.6, color, true, 1.0F, shadowed);
		} else {
			Ui.draw(context, line.value(), x + (width - Ui.width(line.value(), true, 1.0F)) / 2, y + 2.6, color, true, 1.0F, shadowed);
		}
	}

	/** The text boxes: the ones you have not moved stack up in two columns of one width each. */
	private static void renderLines(DrawContext context, MinecraftClient client, PlayerEntity player) {
		int screenWidth = context.getScaledWindowWidth();
		int screenHeight = context.getScaledWindowHeight();
		List<HudBox> boxes = new ArrayList<>();
		List<Line> lines = new ArrayList<>();
		double[] widest = new double[2];
		double[] tall = new double[2];
		for (HudBox box : HudBox.values()) {
			if (!box.isText() || !box.enabled()) continue;
			Line line = line(box, client, player);
			if (line == null) continue;
			boxes.add(box);
			lines.add(line);
			if (box.stack >= 0 && !ZenConfig.moved(box)) {
				widest[box.stack] = Math.max(widest[box.stack], lineWidth(box, line) * box.scale());
				tall[box.stack] += LINE * box.scale() + 1;
			}
		}
		double[] next = {HudBox.MARGIN, Math.max(HudBox.MARGIN + tall[0] + 4, (screenHeight - tall[1]) / 2.0)};

		for (int i = 0; i < boxes.size(); i++) {
			HudBox box = boxes.get(i);
			Line line = lines.get(i);
			double scale = box.scale();
			double x;
			double y;
			double width;
			if (box.stack >= 0 && !ZenConfig.moved(box)) {
				width = widest[box.stack];
				x = HudBox.MARGIN;
				y = next[box.stack];
				next[box.stack] += LINE * scale + 1;
			} else {
				width = lineWidth(box, line) * scale;
				x = box.placeX(screenWidth, width);
				y = box.placeY(screenHeight, LINE * scale);
			}
			box.drawnAt(x, y, width, LINE * scale);
			double atX = x / scale;
			double atY = y / scale;
			double units = width / scale;
			scoped(context, box, () -> drawLine(context, box, line, atX, atY, units));
		}
	}

	/** Where a box of this size goes, in the box's own units. Also noted for the HUD editor. */
	static double[] place(DrawContext context, HudBox box, double width, double height) {
		double scale = box.scale();
		double x = box.placeX(context.getScaledWindowWidth(), width * scale);
		double y = box.placeY(context.getScaledWindowHeight(), height * scale);
		box.drawnAt(x, y, width * scale, height * scale);
		return new double[]{x / scale, y / scale};
	}

	/** The longest each running effect has been seen with, so its bar can empty. */
	private static final java.util.Map<Object, Integer> longest = new java.util.HashMap<>();

	/** Active effects, each with the game's own icon and a bar for the time left. */
	private static void renderEffects(DrawContext context, PlayerEntity player) {
		List<StatusEffectInstance> effects = new ArrayList<>(player.getStatusEffects());
		if (effects.isEmpty()) {
			longest.clear();
			return;
		}
		List<Line> rows = new ArrayList<>();
		float nameWidth = 0;
		float timeWidth = 0;
		for (StatusEffectInstance effect : effects) {
			String name = effect.getEffectType().value().getName().getString();
			int level = effect.getAmplifier() + 1;
			String time = effect.isInfinite() ? "\u221E" : time(effect.getDuration());
			boolean ending = !effect.isInfinite() && effect.getDuration() < 200;
			Line row = new Line(name + (level > 1 ? " " + level : ""), time, ending ? Ui.BAD : Ui.TEXT);
			rows.add(row);
			nameWidth = Math.max(nameWidth, Ui.width(row.label(), false, 1.0F));
			timeWidth = Math.max(timeWidth, Ui.width(row.value(), true, 1.0F));
		}

		boolean bars = ZenConfig.potionBars();
		double step = bars ? 15 : 13;
		double width = nameWidth + timeWidth + 32;
		double height = rows.size() * step + 5;
		double[] at = place(context, HudBox.POTIONS, width, height);
		double x = at[0];
		double y = at[1];
		// Short screens: tuck the list right under the keystrokes, leaving room for the item counter.
		if (context.getScaledWindowHeight() < 200 && ZenConfig.isOn(Feature.KEYSTROKES) && !ZenConfig.moved(HudBox.POTIONS)) {
			double[] keys = HudBox.KEYSTROKES.bounds(context.getScaledWindowWidth(), context.getScaledWindowHeight());
			double scale = HudBox.POTIONS.scale();
			y = (keys[1] + keys[3] + 2) / scale;
			HudBox.POTIONS.drawnAt(x * scale, y * scale, width * scale, height * scale);
		}
		background(context, x, y, width, height);

		double rowY = y + 3;
		for (int i = 0; i < rows.size(); i++) {
			Line row = rows.get(i);
			StatusEffectInstance effect = effects.get(i);
			context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(effect.getEffectType()),
					(int) Math.round(x + 5), (int) Math.round(rowY), 12, 12);
			int chosen = ZenConfig.boxTextColor(HudBox.POTIONS);
			int name = chosen == 0 ? Ui.TEXT : ZenConfig.textColors()[chosen];
			Ui.draw(context, row.label(), x + 21, rowY + (bars ? 0.8 : 2), name, false, 1.0F, true);
			Ui.draw(context, row.value(), x + width - 6 - Ui.width(row.value(), true, 1.0F), rowY + (bars ? 0.8 : 2), row.color(), true, 1.0F, true);
			if (bars) {
				int most = longest.merge(effect.getEffectType(), effect.getDuration(), Math::max);
				double share = effect.isInfinite() || most <= 0 ? 1.0 : Math.clamp(effect.getDuration() / (double) most, 0.0, 1.0);
				Ui.rrect(context, x + 21, rowY + 11, width - 27, 1.6, 0.8, Ui.withAlpha(0xFFFFFF, 0.14F));
				Ui.rrect(context, x + 21, rowY + 11, (width - 27) * share, 1.6, 0.8, Ui.accent(), Ui.accentDeep());
			}
			rowY += step;
		}
		longest.keySet().removeIf(key -> effects.stream().noneMatch(effect -> effect.getEffectType().equals(key)));
	}

	private static String time(int ticks) {
		int seconds = ticks / 20;
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	private static String capitalize(String text) {
		return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}

	private static void background(DrawContext context, double x, double y, double width, double height) {
		Ui.glass(context, x, y, width, height, 6);
	}

	// ------------------------------------------------------------ target panel

	private static LivingEntity target;
	private static long targetSeen;

	/** Who is under the crosshair: name, health, distance and gear. Stays a moment after you look away. */
	private static void renderTarget(DrawContext context, MinecraftClient client, PlayerEntity player) {
		long now = System.currentTimeMillis();
		if (client.targetedEntity instanceof LivingEntity living
				&& !(living instanceof net.minecraft.entity.decoration.ArmorStandEntity)
				&& !living.isInvisibleTo(player)) {
			target = living;
			targetSeen = now;
		}
		if (target == null) return;
		if (now - targetSeen > 1500 || !target.isAlive() || target.isRemoved()
				|| client.world.getEntityById(target.getId()) != target || target.isInvisibleTo(player)) {
			target = null;
			return;
		}

		double width = HudBox.TARGET.width;
		double height = HudBox.TARGET.height;
		double[] at = place(context, HudBox.TARGET, width, height);
		double x = at[0];
		double y = at[1];
		background(context, x, y, width, height);

		float health = target.getHealth() + target.getAbsorptionAmount();
		float max = Math.max(1.0F, target.getMaxHealth());
		double share = Math.clamp(health / (double) max, 0.0, 1.0);
		int color = share > 0.5 ? Ui.GOOD : share > 0.25 ? Ui.WARN : Ui.BAD;

		String distance = String.format("%.1f m", player.distanceTo(target));
		double room = width - 20 - Ui.width(distance, false, 0.85F);
		String name = Ui.fit(target.getDisplayName().getString(), true, 0.9F, (int) room);
		Ui.draw(context, name, x + 6, y + 4, Ui.TEXT, true, 0.9F, true);
		Ui.drawRight(context, distance, x + width - 6, y + 4.4, Ui.MUTED, false, 0.85F);

		Ui.rrect(context, x + 6, y + 15, width - 12, 3, 1.5, Ui.withAlpha(0xFFFFFF, 0.14F));
		Ui.rrect(context, x + 6, y + 15, (width - 12) * share, 3, 1.5, color);
		Ui.draw(context, String.format("%.1f", health), x + 6, y + 29, color, true, 0.85F, true);

		int slotX = (int) Math.round(x + width - 6 - 5 * 17);
		int slotY = (int) Math.round(y + 24);
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack stack = target.getEquippedStack(slot);
			if (!stack.isEmpty()) {
				context.drawItem(stack, slotX, slotY);
				context.drawStackOverlay(client.textRenderer, stack, slotX, slotY);
			}
			slotX += 17;
		}
	}

	// ------------------------------------------------------------ keystrokes

	private static void renderKeystrokes(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		boolean mouse = ZenConfig.keyMouse();
		boolean space = ZenConfig.keySpace();
		double height = 42 + (mouse ? 22 : 0) + (space ? 16 : 0);
		double[] at = place(context, HudBox.KEYSTROKES, 64, height);
		double x = at[0];
		double y = at[1];
		boolean cps = ZenConfig.isOn(Feature.CPS);
		int left = ClickCounter.LEFT.perSecond();
		int right = ClickCounter.RIGHT.perSecond();

		key(context, 0, client.options.forwardKey, "W", x + 22, y, 20, 20);
		key(context, 1, client.options.leftKey, "A", x, y + 22, 20, 20);
		key(context, 2, client.options.backKey, "S", x + 22, y + 22, 20, 20);
		key(context, 3, client.options.rightKey, "D", x + 44, y + 22, 20, 20);
		double below = y + 44;
		if (mouse) {
			key(context, 4, client.options.attackKey, cps && left > 0 ? left + " CPS" : "LMB", x, below, 31, 20);
			key(context, 5, client.options.useKey, cps && right > 0 ? right + " CPS" : "RMB", x + 33, below, 31, 20);
			below += 22;
		}
		if (space) key(context, 6, client.options.jumpKey, "SPACE", x, below, 64, 14);
	}

	private static void key(DrawContext context, int index, KeyBinding binding, String label,
							double x, double y, double width, double height) {
		float target = binding.isPressed() ? 1.0F : 0.0F;
		keyFade[index] += (target - keyFade[index]) * Math.min(1.0F, frameDelta * 22);
		float fade = keyFade[index];

		boolean panel = Ui.hasPanel();
		if (panel) Ui.glass(context, x, y, width, height, 5);
		if (fade > 0.01F) {
			// The pressed colour grows out from the middle of the key.
			double grow = (1.0 - fade) * 3;
			Ui.rrect(context, x + grow, y + grow, width - 2 * grow, height - 2 * grow, 5,
					Ui.withAlpha(Ui.accent(), 0.95F * fade), Ui.withAlpha(Ui.accentDeep(), 0.95F * fade));
		}
		float scale = 0.85F;
		int chosen = ZenConfig.boxTextColor(HudBox.KEYSTROKES);
		int color = chosen == 0 ? Ui.TEXT : ZenConfig.textColors()[chosen];
		// Without a panel the letters need a shadow to stay readable.
		Ui.draw(context, label, x + (width - Ui.width(label, true, scale)) / 2.0, y + (height - 9 * scale) / 2.0 + 0.3,
				Ui.mix(color, 0xFF0D0D0D, fade), true, scale, !panel && fade < 0.5F);
	}

	// ------------------------------------------------------------ gear

	private static void renderArmor(DrawContext context, PlayerEntity player) {
		List<ItemStack> worn = new ArrayList<>();
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack stack = player.getEquippedStack(slot);
			if (!stack.isEmpty()) worn.add(stack);
		}
		if (worn.isEmpty()) return;

		boolean row = ZenConfig.armorLayout() == 1;
		double width = row ? worn.size() * 24 + 4 : 50;
		double height = row ? 30 : worn.size() * 18 + 5;
		double[] at = place(context, HudBox.ARMOR, width, height);
		double x = at[0];
		double y = at[1];
		background(context, x, y, width, height);
		if (ZenConfig.isOn(Feature.LOW_ARMOR) && lowArmor(player)) {
			double pill = x + Math.min(width - 56, 0);
			Ui.rrect(context, pill, y - 15, 56, 13, 6.5, Ui.withAlpha(0xC0283C, 0.92F));
			Ui.drawCentered(context, "Low armor", pill + 28, y - 11.8, Ui.TEXT, true, 0.75F);
		}

		double offset = 3;
		for (ItemStack stack : worn) {
			int itemX = (int) Math.round(row ? x + offset + 3 : x + width - 20);
			int itemY = (int) Math.round(row ? y + 3 : y + offset);
			context.drawItem(stack, itemX, itemY);
			if (stack.isDamageable()) {
				int left = stack.getMaxDamage() - stack.getDamage();
				float share = left / (float) stack.getMaxDamage();
				int color = share > 0.5F ? Ui.GOOD : share > 0.25F ? Ui.WARN : Ui.BAD;
				String value = ZenConfig.armorValue() == 1 ? Math.round(share * 100) + "%" : String.valueOf(left);
				if (row) Ui.drawCentered(context, value, itemX + 8, itemY + 20.5, color, true, 0.7F);
				else Ui.drawRight(context, value, itemX - 3, itemY + 4, color, true, 0.9F);
				Ui.rrect(context, itemX, itemY + 17, 16, 2, 1, Ui.withAlpha(0xFFFFFF, 0.12F));
				Ui.rrect(context, itemX, itemY + 17, Math.max(2, 16 * share), 2, 1, color);
			}
			offset += row ? 24 : 18;
		}
	}

	/** One line of the item counter: what to show and how many you carry. */
	private record Count(ItemStack icon, int amount) {
	}

	/** Totems and friends, then every kind of potion you carry, each with its own bottle. */
	private static List<Count> counts(PlayerEntity player) {
		List<Count> counts = new ArrayList<>();
		if (ZenConfig.isOn(Feature.ITEM_COUNTS)) {
			for (Item item : COUNTED_ITEMS) {
				int amount = player.getInventory().count(item);
				if (amount > 0) counts.add(new Count(new ItemStack(item), amount));
			}
		}
		if (!ZenConfig.isOn(Feature.POTION_COUNT)) return counts;

		List<Count> potions = new ArrayList<>();
		List<ItemStack> carried = new ArrayList<>(player.getInventory().getMainStacks());
		carried.add(player.getOffHandStack());
		for (ItemStack stack : carried) {
			if (!(stack.getItem() instanceof PotionItem)) continue;
			int same = -1;
			for (int i = 0; i < potions.size(); i++) {
				if (ItemStack.areItemsAndComponentsEqual(potions.get(i).icon(), stack)) same = i;
			}
			if (same < 0) potions.add(new Count(stack, stack.getCount()));
			else potions.set(same, new Count(potions.get(same).icon(), potions.get(same).amount() + stack.getCount()));
		}
		potions.sort(Comparator.comparingInt(Count::amount).reversed());
		counts.addAll(potions.subList(0, Math.min(5, potions.size())));
		return counts;
	}

	private static void renderItemCounts(DrawContext context, PlayerEntity player) {
		List<Count> counts = counts(player);
		if (counts.isEmpty()) return;

		int columns = counts.size() > 1 ? 2 : 1;
		double width = columns * 32 + 4;
		double height = (counts.size() + columns - 1) / columns * 18 + 4;
		double[] at = place(context, HudBox.ITEMS, width, height);
		double x = at[0];
		double y = at[1];
		// On narrow screens the usual corner runs into the hotbar, so the box steps up above it.
		double scale = HudBox.ITEMS.scale();
		if (!ZenConfig.moved(HudBox.ITEMS) && x * scale < context.getScaledWindowWidth() / 2.0 + 93) {
			y = Math.min(y, (context.getScaledWindowHeight() - 42) / scale - height);
			HudBox.ITEMS.drawnAt(x * scale, y * scale, width * scale, height * scale);
		}
		background(context, x, y, width, height);

		for (int i = 0; i < counts.size(); i++) {
			Count count = counts.get(i);
			int itemX = (int) Math.round(x + 3 + i % columns * 32);
			int itemY = (int) Math.round(y + 3 + (i / columns) * 18);
			context.drawItem(count.icon(), itemX, itemY);
			Ui.draw(context, String.valueOf(count.amount()), itemX + 18, itemY + 4.5, Ui.TEXT, true, 0.85F, true);
		}
	}

	/** Below a tenth of its durability. */
	private static boolean lowArmor(PlayerEntity player) {
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack stack = player.getEquippedStack(slot);
			if (slot != EquipmentSlot.MAINHAND && stack.isDamageable()
					&& (stack.getMaxDamage() - stack.getDamage()) * 10 < stack.getMaxDamage()) return true;
		}
		return false;
	}

	private static void renderArmorWarning(DrawContext context, PlayerEntity player) {
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			if (slot == EquipmentSlot.MAINHAND) continue;
			ItemStack stack = player.getEquippedStack(slot);
			// Warn below 10% durability.
			if (!stack.isDamageable() || (stack.getMaxDamage() - stack.getDamage()) * 10 >= stack.getMaxDamage()) continue;

			float pulse = 0.75F + 0.25F * (float) Math.sin(System.currentTimeMillis() / 250.0);
			// Shrinks with the other boxes on small screens, and sits just above the health bar.
			float fit = (float) Math.clamp(context.getScaledWindowHeight() / 240.0, 0.62, 1.0);
			context.getMatrices().pushMatrix();
			context.getMatrices().translate(context.getScaledWindowWidth() / 2.0F, context.getScaledWindowHeight() - 72.0F);
			context.getMatrices().scale(fit, fit);
			Ui.rrect(context, -40, -8, 80, 16, 8, Ui.withAlpha(0xC0283C, 0.88F * pulse), Ui.withAlpha(0x8A1A2B, 0.88F * pulse));
			Ui.ring(context, -40, -8, 80, 16, 8, 1, Ui.withAlpha(0xFF8A96, 0.5F * pulse));
			Ui.drawCentered(context, "Low armor", 0, -4.2, Ui.TEXT, true, 0.9F);
			context.getMatrices().popMatrix();
			return;
		}
	}

	// ------------------------------------------------------------ compass and graph

	private static void renderCompass(DrawContext context, PlayerEntity player) {
		HudBox box = HudBox.COMPASS;
		double[] at = place(context, box, box.width, box.height);
		double x = at[0];
		double y = at[1];
		background(context, x, y, box.width, 18);

		float heading = MathHelper.wrapDegrees(player.getYaw() + 180.0F);
		double pixelsPerDegree = box.width / 180.0;
		double centerX = x + box.width / 2.0;
		String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

		for (int angle = 0; angle < 360; angle += 15) {
			float diff = MathHelper.wrapDegrees(angle - heading);
			if (Math.abs(diff) >= 84) continue;
			double markX = centerX + diff * pixelsPerDegree;
			float strength = 1.0F - (float) Math.pow(Math.abs(diff) / 84.0F, 2.0);

			if (angle % 45 == 0) {
				String name = names[angle / 45];
				int color = angle == 0 ? Ui.BAD : Ui.TEXT;
				Ui.drawCentered(context, name, markX, y + 4.8, Ui.withAlpha(color, strength), true, 0.92F);
			} else {
				Ui.rrect(context, markX - 0.5, y + 7, 1, 4, 0, Ui.withAlpha(0xFFFFFF, 0.35F * strength));
			}
		}
		Waypoints.renderCompassMarks(context, heading, centerX, y, pixelsPerDegree);
		Ui.rrect(context, centerX - 4, y + 15.5, 8, 2, 1, Ui.accent(), Ui.accentDeep());
		long degrees = Math.round(heading < 0 ? heading + 360 : heading) % 360;
		String heading360 = degrees + "\u00B0";
		Ui.draw(context, heading360, centerX - Ui.width(heading360, true, 0.8F) / 2, y + 21, Ui.TEXT, true, 0.8F, true);
	}

	private static void renderGraph(DrawContext context, MinecraftClient client) {
		long now = System.currentTimeMillis();
		if (now - lastSample >= 100) {
			System.arraycopy(fpsHistory, 1, fpsHistory, 0, fpsHistory.length - 1);
			fpsHistory[fpsHistory.length - 1] = client.getCurrentFps();
			lastSample = now;
		}

		HudBox box = HudBox.GRAPH;
		double[] at = place(context, box, box.width, box.height);
		double x = at[0];
		double y = at[1];
		background(context, x, y, box.width, box.height);

		int fps = client.getCurrentFps();
		int color = fps >= 60 ? Ui.GOOD : fps >= 30 ? Ui.WARN : Ui.BAD;
		Ui.draw(context, "FPS", x + 9, y + 5, Ui.TEXT, false, 0.85F, true);
		Ui.drawRight(context, String.valueOf(fps), x + box.width - 9, y + 4.6, color, true, 0.95F);

		int chartLeft = (int) Math.round(x + 9);
		int chartWidth = box.width - 18;
		int base = (int) Math.round(y + box.height - 6);
		int chartHeight = 17;
		int peak = 60;
		for (int sample : fpsHistory) peak = Math.max(peak, sample);

		int accent = Ui.accent();
		for (int column = 0; column < chartWidth; column++) {
			double position = column * (fpsHistory.length - 1) / (double) (chartWidth - 1);
			int index = (int) Math.floor(position);
			double sample = fpsHistory[index];
			if (index + 1 < fpsHistory.length) {
				sample += (fpsHistory[index + 1] - sample) * (position - index);
			}
			int barHeight = (int) Math.round(Math.min(1.0, sample / peak) * chartHeight);
			if (sample <= 0 || barHeight < 1) continue;
			context.fillGradient(chartLeft + column, base - barHeight, chartLeft + column + 1, base,
					Ui.fade(Ui.withAlpha(accent, 0.55F)), Ui.fade(Ui.withAlpha(accent, 0.04F)));
			context.fill(chartLeft + column, base - barHeight, chartLeft + column + 1, base - barHeight + 1, Ui.fade(accent));
		}
	}

	// ------------------------------------------------------------ backpack, pickups, combat

	private static void renderInventory(DrawContext context, MinecraftClient client, PlayerEntity player) {
		double width = 9 * 17 + 7;
		double height = 3 * 17 + 7;
		double[] at = place(context, HudBox.INVENTORY, width, height);
		double x = at[0];
		double y = at[1];
		background(context, x, y, width, height);

		List<ItemStack> stacks = player.getInventory().getMainStacks();
		// The first nine are the hotbar, which is already on screen.
		for (int slot = 9; slot < 36; slot++) {
			int slotX = (int) Math.round(x + 4) + (slot - 9) % 9 * 17;
			int slotY = (int) Math.round(y + 4) + (slot - 9) / 9 * 17;
			Ui.rrect(context, slotX, slotY, 16, 16, 3, Ui.withAlpha(0xFFFFFF, 0.06F));
			ItemStack stack = stacks.get(slot);
			if (stack.isEmpty()) continue;
			context.drawItem(stack, slotX, slotY);
			context.drawStackOverlay(client.textRenderer, stack, slotX, slotY);
		}
	}

	private static void renderPickups(DrawContext context) {
		List<Pickups.Entry> entries = Pickups.recent();
		if (entries.isEmpty()) return;

		double[] at = place(context, HudBox.PICKUPS, HudBox.PICKUPS.width, entries.size() * 18);
		double boxX = at[0];
		double y = at[1];
		boolean rightSide = ZenConfig.position(HudBox.PICKUPS)[0] > 0.5;
		long now = System.currentTimeMillis();

		for (Pickups.Entry entry : entries) {
			// Fades out over the last half second.
			float left = Math.min(1.0F, (Pickups.SHOWN_FOR - (now - entry.at)) / 500.0F);
			String text = "+" + entry.amount + "  " + new ItemStack(entry.item).getName().getString();
			text = Ui.fit(text, true, 0.85F, HudBox.PICKUPS.width - 24);
			double width = Ui.width(text, true, 0.85F) + 27;
			double x = rightSide ? boxX + HudBox.PICKUPS.width - width : boxX;

			Ui.setAlpha(Math.max(0.05F, left));
			if (Ui.hasPanel()) Ui.glass(context, x, y, width, 17, 8.5);
			context.drawItem(new ItemStack(entry.item), (int) Math.round(x + 3), (int) Math.round(y));
			Ui.draw(context, text, x + 22, y + 4.6, Ui.TEXT, true, 0.85F, true);
			Ui.setAlpha(1.0F);
			y += 18;
		}
	}

	private static void renderCombo(DrawContext context) {
		int hits = Combo.hits();
		if (hits < 2) return;
		String text = hits + " COMBO";
		double width = Ui.width(text, true, 0.8F) + 12;
		double x = context.getScaledWindowWidth() / 2.0;
		double y = context.getScaledWindowHeight() / 2.0 + 13;
		Ui.rrect(context, x - width / 2, y, width, 12, 6, Ui.withAlpha(0x0D0D0D, 0.66F));
		Ui.drawCentered(context, text, x, y + 2.4, Ui.accent(), true, 0.8F);
	}

	private static void renderLowHealth(DrawContext context, PlayerEntity player) {
		if (!ZenConfig.isOn(Feature.LOW_HEALTH) || player.getAbilities().invulnerable
				|| !player.isAlive() || player.getHealth() > 6.0F) return;

		float pulse = 0.75F + 0.25F * (float) Math.sin(System.currentTimeMillis() / 200.0);
		int width = context.getScaledWindowWidth();
		int height = context.getScaledWindowHeight();
		int depth = Math.max(16, height / 7);
		// A soft red frame, built from thin strips that fade toward the middle.
		for (int step = 0; step < depth; step += 2) {
			float strength = (float) Math.pow(1.0 - step / (double) depth, 2.0) * 0.5F * pulse;
			int color = Ui.withAlpha(0xE0203A, strength);
			context.fill(0, step, width, step + 2, color);
			context.fill(0, height - step - 2, width, height - step, color);
			context.fill(step, depth, step + 2, height - depth, color);
			context.fill(width - step - 2, depth, width - step, height - depth, color);
		}
	}

	// ------------------------------------------------------------ combat aids

	private static void renderCombatAids(DrawContext context, MinecraftClient client, PlayerEntity player) {
		double x = context.getScaledWindowWidth() / 2.0;
		double y = context.getScaledWindowHeight() / 2.0;

		if (ZenConfig.isOn(Feature.HIT_MARKER) && Combo.justLanded()) {
			for (int i = 3; i < 7; i++) {
				for (int sx = -1; sx <= 1; sx += 2) {
					for (int sy = -1; sy <= 1; sy += 2) {
						Ui.rrect(context, x + sx * i - 0.5, y + sy * i - 0.5, 1, 1, 0, 0xFFFFFFFF);
					}
				}
			}
		}
		if (ZenConfig.isOn(Feature.ATTACK_COOLDOWN)) {
			float charge = player.getAttackCooldownProgress(0.0F);
			if (charge < 1.0F) {
				Ui.rrect(context, x - 9, y + 9, 18, 2, 1, Ui.withAlpha(0x000000, 0.55F));
				Ui.rrect(context, x - 9, y + 9, 18 * charge, 2, 1, Ui.accent());
			}
		}
		if (ZenConfig.isOn(Feature.ITEM_COOLDOWN)) {
			float left = 0;
			for (ItemStack stack : new ItemStack[]{player.getMainHandStack(), player.getOffHandStack()}) {
				if (!stack.isEmpty()) left = Math.max(left, player.getItemCooldownManager().getCooldownProgress(stack, 0.0F));
			}
			if (left > 0) {
				Ui.drawCentered(context, "Cooldown " + Math.round(left * 100) + "%", x, y + 28, Ui.WARN, true, 0.75F);
			}
		}
		if (ZenConfig.isOn(Feature.TOTEM_WARNING) && player.getInventory().count(Items.TOTEM_OF_UNDYING) > 0
				&& !player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING)
				&& !player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
			// On small screens there is no room between the crosshair and your hearts, so it goes above.
			double row = context.getScaledWindowHeight() < 200 ? y - 34 : y + 38;
			Ui.drawCentered(context, "Totem not in hand", x, row, Ui.BAD, true, 0.85F);
		}
	}

	// ------------------------------------------------------------ notices and crosshair

	private static void renderNotice(DrawContext context) {
		long age = System.currentTimeMillis() - noticeAt;
		if (notice == null || age > 1700) return;

		// Slides up on arrival and back down before leaving.
		float shown = Math.min(1.0F, Math.min(age / 180.0F, (1700 - age) / 180.0F));
		shown = shown * shown * (3 - 2 * shown);
		double width = Ui.width(notice, true, 0.95F) + 30;
		double x = (context.getScaledWindowWidth() - width) / 2.0;
		double y = context.getScaledWindowHeight() - 104 + (1 - shown) * 8;

		Ui.setAlpha(shown);
		Ui.shadow(context, x, y, width, 20, 10, 3, 0.4F);
		Ui.rrect(context, x, y, width, 20, 10, 0xF01E1E1E, 0xF0101010);
		Ui.ring(context, x, y, width, 20, 10, 1, Ui.withAlpha(0xFFFFFF, 0.14F));
		Ui.rrect(context, x + 9, y + 7, 6, 6, 3, Ui.accent(), Ui.accentDeep());
		Ui.draw(context, notice, x + 21, y + 5.6, Ui.TEXT, true, 0.95F);
		Ui.setAlpha(1.0F);
	}

	/** Draws Zen's crosshair. Returns false when the normal one should show. */
	public static boolean renderCrosshair(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.CROSSHAIR) || client.options.hudHidden
				|| client.debugHudEntryList.isF3Enabled()
				|| !client.options.getPerspective().isFirstPerson()) return false;

		boolean aiming = client.targetedEntity != null;
		int color = aiming ? Ui.BAD : 0xFFFFFFFF;
		int edge = Ui.withAlpha(0x000000, 0.55F);
		float size = (float) ZenConfig.crosshairSize();

		context.getMatrices().pushMatrix();
		context.getMatrices().translate(context.getScaledWindowWidth() / 2.0F, context.getScaledWindowHeight() / 2.0F);
		context.getMatrices().scale(size, size);
		switch (ZenConfig.crosshairShape()) {
			case 1 -> { // Plus: four arms around a gap
				Ui.rrect(context, -6.5, -1, 5, 2, 0.5, edge);
				Ui.rrect(context, 1.5, -1, 5, 2, 0.5, edge);
				Ui.rrect(context, -1, -6.5, 2, 5, 0.5, edge);
				Ui.rrect(context, -1, 1.5, 2, 5, 0.5, edge);
				Ui.rrect(context, -6, -0.5, 4, 1, 0, color);
				Ui.rrect(context, 2, -0.5, 4, 1, 0, color);
				Ui.rrect(context, -0.5, -6, 1, 4, 0, color);
				Ui.rrect(context, -0.5, 2, 1, 4, 0, color);
			}
			case 2 -> { // Circle with a centre dot
				Ui.ring(context, -5, -5, 10, 10, 5, 1, color);
				Ui.rrect(context, -1, -1, 2, 2, 1, color);
			}
			case 3 -> { // Small square
				Ui.ring(context, -3.5, -3.5, 7, 7, 0.5, 1, color);
			}
			default -> {
				Ui.rrect(context, -2.5, -2.5, 5, 5, 2.5, edge);
				Ui.rrect(context, -1.5, -1.5, 3, 3, 1.5, color);
				if (aiming) {
					// Four short ticks appear around the dot while an entity is in your sights.
					Ui.rrect(context, -7, -0.5, 3, 1, 0.5, color);
					Ui.rrect(context, 4, -0.5, 3, 1, 0.5, color);
					Ui.rrect(context, -0.5, -7, 1, 3, 0.5, color);
					Ui.rrect(context, -0.5, 4, 1, 3, 0.5, color);
				}
			}
		}
		context.getMatrices().popMatrix();
		return true;
	}
}
