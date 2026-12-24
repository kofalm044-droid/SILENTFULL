package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ExampleMod implements ClientModInitializer {
	public enum ThemeMode {
		CYAN("Cyan Glass", 0xE6050B16, 0xCC09182E, 0xFF1456D8, 0xFF4CC9FF, 0xFF38D6FF, 0.50F, 0.66F),
		VIOLET("Violet Recode", 0xE6090714, 0xCC16102B, 0xFF6D28D9, 0xFFC084FC, 0xFFD8B4FE, 0.72F, 0.86F),
		AURORA("Aurora Flow", 0xE6041016, 0xCC08222C, 0xFF0EA5E9, 0xFF2DD4BF, 0xFFA78BFA, 0.42F, 0.78F),
		SUNSET("Sunset Neon", 0xE6120714, 0xCC240D22, 0xFFDB2777, 0xFFFB7185, 0xFFF59E0B, 0.92F, 0.12F),
		CYBER_ICE("Cyber Ice", 0xE6040D18, 0xCC081D30, 0xFF0284C7, 0xFF67E8F9, 0xFF38BDF8, 0.53F, 0.58F),
		PLASMA("Plasma Wave", 0xE60B0618, 0xCC190D2E, 0xFF4F46E5, 0xFFEC4899, 0xFF22D3EE, 0.67F, 0.91F),
		TOXIC_MINT("Toxic Mint", 0xE605120E, 0xCC0A241B, 0xFF059669, 0xFF34D399, 0xFFA3E635, 0.40F, 0.23F),
		CRIMSON("Crimson Pulse", 0xE6140608, 0xCC260B10, 0xFF991B1B, 0xFFEF4444, 0xFFF97316, 0.98F, 0.06F),
		COBALT("Royal Cobalt", 0xE6050B1C, 0xCC0B1836, 0xFF1E3A8A, 0xFF3B82F6, 0xFF93C5FD, 0.58F, 0.63F),
		SYNTHWAVE("Synthwave", 0xE611061A, 0xCC210C30, 0xFFC026D3, 0xFFE879F9, 0xFF38BDF8, 0.81F, 0.55F),
		GOLD_NOIR("Gold Noir", 0xE6120D05, 0xCC24190A, 0xFF92400E, 0xFFFBBF24, 0xFFFEF08A, 0.08F, 0.14F),
		JADE("Abyssal Jade", 0xE6041112, 0xCC082124, 0xFF0F766E, 0xFF2DD4BF, 0xFF22D3EE, 0.46F, 0.54F),
		BERRY("Hyper Berry", 0xE6140612, 0xCC260C22, 0xFF9D174D, 0xFFF472B6, 0xFFC084FC, 0.91F, 0.76F),
		SOLAR("Solar Flare", 0xE6140A04, 0xCC261408, 0xFFEA580C, 0xFFFACC15, 0xFFFDE047, 0.06F, 0.15F),
		GHOST_MONO("Ghost Mono", 0xE6080B12, 0xCC111722, 0xFF475569, 0xFFCBD5E1, 0xFF38BDF8, 0.58F, 0.55F);

		final String label;
		final int glassBg;
		final int glassInner;
		final int baseDark;
		final int baseBright;
		final int baseAlt;
		final float hueA;
		final float hueB;

		ThemeMode(String label, int glassBg, int glassInner, int baseDark, int baseBright, int baseAlt, float hueA, float hueB) {
			this.label = label;
			this.glassBg = glassBg;
			this.glassInner = glassInner;
			this.baseDark = baseDark;
			this.baseBright = baseBright;
			this.baseAlt = baseAlt;
			this.hueA = hueA;
			this.hueB = hueB;
		}
	}

	public enum SwapMode {
		TALISMAN_TO_SPHERE("Талик <-> Сфера"),
		TALISMAN_TO_TALISMAN("Талик <-> Талик"),
		SPHERE_TO_SPHERE("Сфера <-> Сфера");

		final String label;
		SwapMode(String label) { this.label = label; }
	}

	private static final int TEXT_PRIMARY = 0xFFF7FAFF;
	private static final int TEXT_MUTED = 0xFFB8CCE0;
	private static final int BAR_TRACK = 0xFF1A222E;
	private static final int ABS_BAR = 0xFF7CE8FF;

	public static ThemeMode activeTheme = ThemeMode.CYAN;
	public static SwapMode activeSwapMode = SwapMode.TALISMAN_TO_SPHERE;
	public static boolean colorFlowEnabled = true;
	public static int flowSpeedLevel = 1;

	public static boolean hudVisible = true;
	public static boolean showWatermark = true;
	public static boolean showPotions = true;
	public static boolean showTargetHud = true;
	public static boolean showCombo = true;
	public static boolean showSwapStatus = true;
	public static boolean soundOnToggle = true;
	public static boolean auraToggleState = false;

	public static boolean bindTrapEnabled = true;
	public static boolean bindDesorEnabled = true;
	public static boolean bindPlastEnabled = true;
	public static boolean bindExtraFtEnabled = true;
	public static boolean pearlReturnSlot = true;

	private static KeyMapping menuKey;
	private static KeyMapping toggleHudKey;
	private static KeyMapping auraSoundKey;
	private static KeyMapping swapKey;
	private static KeyMapping pearlKey;
	private static KeyMapping trapKey;
	private static KeyMapping desorKey;
	private static KeyMapping plastKey;
	private static KeyMapping extraFtKey;

	private static LivingEntity lastTarget;
	private static long lastTargetTimeMs = 0L;
	private static float targetAlpha = 0.0F;
	private static float displayedHpRatio = 1.0F;
	private static float damageFlash = 0.0F;

	private static int comboCount = 0;
	private static long lastComboHitMs = 0L;
	private static int lastKnownHurtTime = 0;
	private static float comboAlpha = 0.0F;

	private static String lastSwapNote = "IDLE";
	private static final Map<String, Float> effectAppearProgress = new HashMap<>();
	private static double smoothFlowClock = 0.0;
	private static long lastFrameNs = System.nanoTime();

	@Override
	public void onInitializeClient() {
		menuKey = registerKey("key.silenthud.menu", GLFW.GLFW_KEY_KP_0);
		toggleHudKey = registerKey("key.silenthud.hud_toggle", GLFW.GLFW_KEY_G);
		auraSoundKey = registerKey("key.silenthud.aura_toggle", GLFW.GLFW_KEY_V);
		swapKey = registerKey("key.silenthud.ft_autoswap", GLFW.GLFW_KEY_R);
		pearlKey = registerKey("key.silenthud.ft_pearl", GLFW.GLFW_KEY_GRAVE_ACCENT);
		trapKey = registerKey("key.silenthud.funtime_trap", GLFW.GLFW_KEY_Z);
		desorKey = registerKey("key.silenthud.funtime_desor", GLFW.GLFW_KEY_X);
		plastKey = registerKey("key.silenthud.funtime_plast", GLFW.GLFW_KEY_C);
		extraFtKey = registerKey("key.silenthud.funtime_extra", GLFW.GLFW_KEY_B);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (menuKey.consumeClick()) {
				if (client.screen == null) {
					client.setScreen(new SilentMenuScreen(null));
				}
			}

			while (toggleHudKey.consumeClick()) {
				hudVisible = !hudVisible;
				notifyActionBar(client, "SILENT HUD: " + (hudVisible ? "ON" : "OFF"));
			}

			while (auraSoundKey.consumeClick()) {
				auraToggleState = !auraToggleState;
				if (soundOnToggle) {
					playToggleSound(client, auraToggleState);
				}
				notifyActionBar(client, "SILENT Sound: " + (auraToggleState ? "ON" : "OFF"));
			}

			while (swapKey.consumeClick()) {
				performAutoSwap(client);
			}

			while (pearlKey.consumeClick()) {
				throwPearlFromAnywhere(client);
			}

			while (trapKey.consumeClick()) {
				if (bindTrapEnabled) {
					useFtItem(client, "трап", "trap", "огнебор");
				}
			}
			while (desorKey.consumeClick()) {
				if (bindDesorEnabled) {
					useFtItem(client, "дез", "дезориент", "disorient");
				}
			}
			while (plastKey.consumeClick()) {
				if (bindPlastEnabled) {
					useFtItem(client, "пласт", "plast", "блок");
				}
			}
			while (extraFtKey.consumeClick()) {
				if (bindExtraFtEnabled) {
					useFtItem(client, "аура", "пыль", "стан", "взрыв");
				}
			}

			if (client.player == null || client.level == null) {
				lastTarget = null;
				comboCount = 0;
				lastKnownHurtTime = 0;
				return;
			}

			long now = System.currentTimeMillis();
			if (client.player.hurtTime > 0 && lastKnownHurtTime == 0) {
				comboCount = 0;
			}
			lastKnownHurtTime = client.player.hurtTime;

			if (comboCount > 0 && now - lastComboHitMs > 3500L) {
				comboCount = 0;
			}

			if (client.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity living) {
				boolean isNewHit = living != lastTarget && living.hurtTime > 0;
				if (living == lastTarget && living.hurtTime == 9) {
					comboCount++;
					lastComboHitMs = now;
					damageFlash = 1.0F;
				} else if (isNewHit) {
					comboCount = Math.max(1, comboCount + 1);
					lastComboHitMs = now;
					damageFlash = 1.0F;
				}
				lastTarget = living;
				lastTargetTimeMs = now;
			} else if (now - lastTargetTimeMs > 4000L) {
				lastTarget = null;
			}
		});

		HudRenderCallback.EVENT.register(this::renderHud);
	}

	private static KeyMapping registerKey(String id, int glfwKey) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping(
				id,
				InputConstants.Type.KEYSYM,
				glfwKey,
				KeyMapping.Category.MISC
		));
	}

	private static void performAutoSwap(Minecraft client) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		ItemStack offhand = client.player.getOffhandItem();
		boolean offHasTalisman = isTalisman(offhand);
		boolean offHasSphere = isSphere(offhand);

		int targetSlot = switch (activeSwapMode) {
			case TALISMAN_TO_SPHERE -> offHasTalisman
					? findInventorySlot(client, true, false, offhand)
					: findInventorySlot(client, false, true, offhand);
			case TALISMAN_TO_TALISMAN -> findInventorySlot(client, false, true, offhand);
			case SPHERE_TO_SPHERE -> findInventorySlot(client, true, false, offhand);
		};

		if (targetSlot == -1) {
			targetSlot = findInventorySlot(client, !offHasSphere, offHasTalisman, offhand);
		}
		if (targetSlot == -1) {
			lastSwapNote = "NO ITEM";
			notifyActionBar(client, "AutoSwap: подходящий предмет не найден");
			return;
		}

		swapSlotWithOffhand(client, targetSlot);
		ItemStack nowOff = client.player.getOffhandItem();
		lastSwapNote = nowOff.isEmpty() ? "EMPTY" : trimToWidth(client.font, nowOff.getHoverName().getString(), 18);
		if (soundOnToggle) {
			playToggleSound(client, true);
		}
		notifyActionBar(client, "AutoSwap -> " + nowOff.getHoverName().getString());
	}

	private static int findInventorySlot(Minecraft client, boolean preferSphere, boolean preferTalisman, ItemStack exclude) {
		int fallback = -1;
		for (int i = 0; i < 36; i++) {
			ItemStack stack = client.player.getInventory().getItem(i);
			if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, exclude)) {
				continue;
			}
			if (preferSphere && isSphere(stack)) {
				return i;
			}
			if (preferTalisman && isTalisman(stack)) {
				return i;
			}
			if (fallback == -1 && (isSphere(stack) || isTalisman(stack))) {
				fallback = i;
			}
		}
		return fallback;
	}

	private static void swapSlotWithOffhand(Minecraft client, int invSlot) {
		int containerId = client.player.inventoryMenu.containerId;
		int syncSlot = invSlot < 9 ? invSlot + 36 : invSlot;
		client.gameMode.handleInventoryMouseClick(containerId, syncSlot, 40, ClickType.SWAP, client.player);
	}

	private static boolean isTalisman(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
		return n.contains("талисман") || n.contains("talisman") || n.contains("талик");
	}

	private static boolean isSphere(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
		return n.contains("сфер") || n.contains("sphere") || n.contains("орб");
	}

	private static void throwPearlFromAnywhere(Minecraft client) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		int previousSelected = client.player.getInventory().getSelectedSlot();

		// 1. Сначала проверяем хотбар
		for (int slot = 0; slot < 9; slot++) {
			if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
				client.player.getInventory().setSelectedSlot(slot);
				client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
				if (pearlReturnSlot) {
					client.player.getInventory().setSelectedSlot(previousSelected);
				}
				return;
			}
		}

		// 2. Ищем в основном инвентаре (9..35) и переносим в текущий слот хотбара
		int invSlot = -1;
		for (int slot = 9; slot < 36; slot++) {
			if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
				invSlot = slot;
				break;
			}
		}
		if (invSlot == -1) {
			notifyActionBar(client, "Перл не найден в инвентаре");
			return;
		}

		int containerId = client.player.inventoryMenu.containerId;
		int hotbarSync = previousSelected + 36;
		client.gameMode.handleInventoryMouseClick(containerId, invSlot, previousSelected, ClickType.SWAP, client.player);
		client.player.getInventory().setSelectedSlot(previousSelected);
		client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
		if (pearlReturnSlot) {
			client.gameMode.handleInventoryMouseClick(containerId, invSlot, previousSelected, ClickType.SWAP, client.player);
			client.player.getInventory().setSelectedSlot(previousSelected);
		}
	}

	private static void useFtItem(Minecraft client, String... keywords) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		int foundSlot = -1;
		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = client.player.getInventory().getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
			for (String kw : keywords) {
				if (name.contains(kw.toLowerCase(Locale.ROOT))) {
					foundSlot = slot;
					break;
				}
			}
			if (foundSlot != -1) {
				break;
			}
		}

		if (foundSlot == -1) {
			notifyActionBar(client, "Предмет FT не найден в хотбаре");
			return;
		}

		client.player.getInventory().setSelectedSlot(foundSlot);
		client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
	}

	private static float frameDeltaSec() {
		long now = System.nanoTime();
		float dt = (now - lastFrameNs) / 1_000_000_000.0F;
		lastFrameNs = now;
		return Math.max(0.001F, Math.min(0.05F, dt));
	}

	private static float damp(float current, float target, float speed, float dt) {
		float factor = 1.0F - (float) Math.exp(-speed * dt);
		return current + (target - current) * factor;
	}

	private static float easeOutCubic(float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		float inv = 1.0F - t;
		return 1.0F - inv * inv * inv;
	}

	private static float flowTimeSec(float dt) {
		float mult = switch (flowSpeedLevel) {
			case 0 -> 0.40F;
			case 2 -> 1.95F;
			default -> 1.05F;
		};
		smoothFlowClock += dt * mult;
		if (smoothFlowClock > 10_000.0) {
			smoothFlowClock %= 628.31853;
		}
		return (float) smoothFlowClock;
	}

	private static String flowSpeedLabel() {
		return switch (flowSpeedLevel) {
			case 0 -> "Slow";
			case 2 -> "Fast";
			default -> "Normal";
		};
	}

	private static void cycleFlowSpeed() {
		flowSpeedLevel = (flowSpeedLevel + 1) % 3;
	}

	private static void cycleSwapMode() {
		SwapMode[] values = SwapMode.values();
		activeSwapMode = values[(activeSwapMode.ordinal() + 1) % values.length];
	}

	private static int withAlpha(int argb, float alpha01) {
		int a = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 0xFF) * alpha01)));
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	private static int flowAccent(float phase, float alpha01) {
		int alpha = Math.max(0, Math.min(255, Math.round(255 * alpha01)));
		if (!colorFlowEnabled) {
			return (alpha << 24) | (activeTheme.baseBright & 0x00FFFFFF);
		}
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.72F, 1.0F, alpha);
	}

	private static int flowDark(float phase, float alpha01) {
		int alpha = Math.max(0, Math.min(255, Math.round(255 * alpha01)));
		if (!colorFlowEnabled) {
			return (alpha << 24) | (activeTheme.baseDark & 0x00FFFFFF);
		}
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.85F, 0.62F, alpha);
	}

	private static int hsvToArgb(float h, float s, float v, int alpha) {
		h = h - (float) Math.floor(h);
		float r = 0, g = 0, b = 0;
		int i = (int) (h * 6.0F);
		float f = h * 6.0F - i;
		float p = v * (1.0F - s);
		float q = v * (1.0F - f * s);
		float t = v * (1.0F - (1.0F - f) * s);
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			case 5 -> { r = v; g = p; b = q; }
		}
		int ri = Math.round(r * 255.0F);
		int gi = Math.round(g * 255.0F);
		int bi = Math.round(b * 255.0F);
		return ((alpha & 0xFF) << 24) | (ri << 16) | (gi << 8) | bi;
	}

	private static void playToggleSound(Minecraft client, boolean enabled) {
		if (client.player == null) {
			return;
		}
		float pitch = enabled ? 1.35F : 0.85F;
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), pitch, 0.7F));
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch * 1.1F, 0.35F));
	}

	private static void notifyActionBar(Minecraft client, String text) {
		if (client.player != null) {
			client.player.displayClientMessage(Component.literal(text), true);
		}
	}

	private void renderHud(GuiGraphics graphics, DeltaTracker deltaTracker) {
		float dt = frameDeltaSec();
		flowTimeSec(dt);

		if (!hudVisible) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.options.hideGui) {
			return;
		}

		if (showWatermark) {
			renderWatermark(client, graphics);
		}
		if (showSwapStatus) {
			renderSwapPill(client, graphics);
		}
		if (showCombo) {
			renderComboPill(client, graphics, dt);
		}
		if (showPotions) {
			renderPotionCards(client, graphics, dt);
		}
		if (showTargetHud) {
			renderTargetHud(client, graphics, dt);
		}
	}

	private void renderWatermark(Minecraft client, GuiGraphics graphics) {
		String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
		String text = "SILENT » " + client.player.getName().getString() + " » UID: 118930 » " + timeStr;
		int h = 20;
		int w = Math.max(150, client.font.width(text) + 24);
		int x = 10;
		int y = 10;

		drawGlowPill(graphics, x, y, w, h, 9, 0.0F, 1.0F);
		graphics.drawString(client.font, text, x + 12, y + 6, TEXT_PRIMARY, true);
	}

	private void renderSwapPill(Minecraft client, GuiGraphics graphics) {
		String text = "SWAP » " + activeSwapMode.label + " [" + lastSwapNote + "]";
		int w = client.font.width(text) + 22;
		int h = 19;
		int x = 10;
		int y = 35;

		drawGlowPill(graphics, x, y, w, h, 8, 0.45F, 1.0F);
		graphics.drawString(client.font, text, x + 11, y + 6, TEXT_PRIMARY, true);
	}

	private void renderComboPill(Minecraft client, GuiGraphics graphics, float dt) {
		float goal = comboCount > 0 ? 1.0F : 0.0F;
		comboAlpha = damp(comboAlpha, goal, 12.0F, dt);
		if (comboAlpha < 0.02F) {
			return;
		}
		float eased = easeOutCubic(comboAlpha);
		String text = "COMBO » " + Math.max(1, comboCount) + "x";
		int w = client.font.width(text) + 22;
		int h = 19;
		int x = 10;
		int y = Math.round(60 - (1.0F - eased) * 6.0F);

		drawGlowPill(graphics, x, y, w, h, 8, 0.8F, eased);
		graphics.drawString(client.font, text, x + 11, y + 6, withAlpha(TEXT_PRIMARY, eased), true);
	}

	private void renderPotionCards(Minecraft client, GuiGraphics graphics, float dt) {
		List<MobEffectInstance> effects = new ArrayList<>(client.player.getActiveEffects());
		List<String> activeKeys = new ArrayList<>();

		float baseY = comboAlpha > 0.15F ? 86.0F : 60.0F;
		float stride = 40.0F;
		int x = 10;
		int w = 132;
		int h = 34;

		for (int i = 0; i < Math.min(effects.size(), 6); i++) {
			MobEffectInstance effect = effects.get(i);
			Holder<MobEffect> holder = effect.getEffect();
			String rawName = holder.unwrapKey()
					.map(k -> k.identifier().getPath())
					.orElse("effect");
			String key = rawName + "#" + effect.getAmplifier();
			activeKeys.add(key);

			float prog = damp(effectAppearProgress.getOrDefault(key, 0.0F), 1.0F, 11.0F, dt);
			effectAppearProgress.put(key, prog);
			float eased = easeOutCubic(prog);

			float phase = i * 0.65F;
			int y = Math.round(baseY + i * stride - (1.0F - eased) * 8.0F);
			drawGlowPill(graphics, x, y, w, h, 8, phase, eased);

			String title = formatEffectName(rawName, effect.getAmplifier());
			String duration = formatDuration(effect.getDuration());

			int iconBox = 24;
			int ix = x + 6;
			int iy = y + 5;
			graphics.fill(ix, iy, ix + iconBox, iy + iconBox, withAlpha(activeTheme.glassInner, eased));
			drawRectBorder(graphics, ix, iy, iconBox, iconBox, flowAccent(phase, 0.8F * eased));
			graphics.drawCenteredString(client.font, title.substring(0, 1).toUpperCase(Locale.ROOT), ix + iconBox / 2, iy + 8, flowAccent(phase, eased));

			int tx = x + 36;
			graphics.drawString(client.font, trimToWidth(client.font, title, w - 44), tx, y + 6, withAlpha(TEXT_PRIMARY, eased), true);
			graphics.drawString(client.font, duration, tx, y + 18, withAlpha(TEXT_MUTED, eased), false);
		}

		effectAppearProgress.keySet().removeIf(k -> !activeKeys.contains(k));
	}

	private void renderTargetHud(Minecraft client, GuiGraphics graphics, float dt) {
		LivingEntity target = lastTarget;
		boolean hasTarget = target != null && target.isAlive() && !target.isRemoved();
		targetAlpha = damp(targetAlpha, hasTarget ? 1.0F : 0.0F, 11.0F, dt);
		damageFlash = damp(damageFlash, 0.0F, 9.5F, dt);

		if (targetAlpha < 0.02F || target == null) {
			return;
		}

		float eased = easeOutCubic(targetAlpha);
		int screenW = client.getWindow().getGuiScaledWidth();
		int screenH = client.getWindow().getGuiScaledHeight();

		int w = 186;
		int h = 56;
		int x = (screenW - w) / 2;
		int y = Math.round(screenH - 118 + (1.0F - eased) * 10.0F);

		drawGlowPill(graphics, x, y, w, h, 9, 1.4F, eased);

		int avatarSize = 40;
		int ax = x + 8;
		int ay = y + 8;
		float hitMix = Math.max(damageFlash, target.hurtTime > 0 ? 0.75F : 0.0F);
		int avatarBg = hitMix > 0.05F
				? lerpColor(activeTheme.glassInner, 0xE6B91C1C, hitMix)
				: activeTheme.glassInner;
		graphics.fill(ax, ay, ax + avatarSize, ay + avatarSize, withAlpha(avatarBg, eased));
		int avatarBorder = hitMix > 0.05F ? lerpColor(flowAccent(1.4F, 1.0F), 0xFFFF6B6B, hitMix) : flowAccent(1.4F, 1.0F);
		drawRectBorder(graphics, ax, ay, avatarSize, avatarSize, withAlpha(avatarBorder, eased));

		String initials = getInitials(target.getName().getString());
		graphics.drawCenteredString(client.font, initials, ax + avatarSize / 2, ay + 16, withAlpha(TEXT_PRIMARY, eased));

		int tx = ax + avatarSize + 10;
		String name = trimToWidth(client.font, target.getName().getString(), w - (tx - x) - 8);
		graphics.drawString(client.font, name, tx, y + 8, withAlpha(TEXT_PRIMARY, eased), true);

		float hp = Math.max(0.0F, target.getHealth());
		float maxHp = Math.max(1.0F, target.getMaxHealth());
		float abs = Math.max(0.0F, target.getAbsorptionAmount());

		String hpText = abs > 0.05F
				? String.format(Locale.ROOT, "HP: %.1f (+%.1f)", hp, abs)
				: String.format(Locale.ROOT, "HP: %.1f", hp);
		graphics.drawString(client.font, hpText, tx, y + 20, withAlpha(TEXT_MUTED, eased), true);

		int barX = tx;
		int barY = y + 34;
		int barW = w - (tx - x) - 10;
		int barH = 10;

		float targetRatio = Math.min(1.0F, hp / maxHp);
		displayedHpRatio = damp(displayedHpRatio, targetRatio, 10.0F, dt);

		drawRoundedBar(graphics, barX, barY, barW, barH, withAlpha(BAR_TRACK, eased));
		int fillW = Math.round(barW * displayedHpRatio);
		if (fillW > 0) {
			drawGradientBar(graphics, barX, barY, fillW, barH, flowDark(1.2F, eased), flowAccent(2.4F, eased));
		}
		if (abs > 0.05F) {
			int absW = Math.min(barW, Math.max(2, Math.round(barW * (abs / maxHp))));
			graphics.fill(barX, barY - 2, barX + absW, barY, withAlpha(ABS_BAR, eased));
		}
	}

	private static void drawGlowPill(GuiGraphics graphics, int x, int y, int w, int h, int radius, float phase, float alpha01) {
		graphics.fill(x - 3, y - 2, x + w + 3, y + h + 2, flowAccent(phase, 0.15F * alpha01));
		graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, flowAccent(phase + 0.4F, 0.33F * alpha01));
		graphics.fill(x, y, x + w, y + h, withAlpha(activeTheme.glassBg, alpha01));
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, withAlpha(activeTheme.glassInner, alpha01));
		drawGradientBorder(graphics, x, y, w, h, phase, alpha01);
		graphics.fill(x + radius, y, x + w - radius, y + 1, flowAccent(phase + 0.8F, alpha01));
	}

	private static void drawGradientBorder(GuiGraphics graphics, int x, int y, int w, int h, float phase, float alpha01) {
		int segments = 18;
		for (int i = 0; i < segments; i++) {
			float t0 = (float) i / segments;
			float t1 = (float) (i + 1) / segments;
			int x0 = x + Math.round(w * t0);
			int x1 = x + Math.round(w * t1);
			int colTop = flowAccent(phase + t0 * 2.2F, 0.90F * alpha01);
			int colBot = flowDark(phase + t0 * 2.2F + 1.1F, 0.90F * alpha01);
			graphics.fill(x0, y, Math.max(x0 + 1, x1), y + 1, colTop);
			graphics.fill(x0, y + h - 1, Math.max(x0 + 1, x1), y + h, colBot);
		}
		for (int i = 0; i < 6; i++) {
			float t0 = (float) i / 6;
			float t1 = (float) (i + 1) / 6;
			int y0 = y + Math.round(h * t0);
			int y1 = y + Math.round(h * t1);
			int col = flowAccent(phase + t0 * 1.4F, 0.82F * alpha01);
			graphics.fill(x, y0, x + 1, Math.max(y0 + 1, y1), col);
			graphics.fill(x + w - 1, y0, x + w, Math.max(y0 + 1, y1), col);
		}
	}

	private static void drawRectBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x, y, x + w, y + 1, color);
		graphics.fill(x, y + h - 1, x + w, y + h, color);
		graphics.fill(x, y + 1, x + 1, y + h - 1, color);
		graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	private static void drawRoundedBar(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x + 2, y, x + w - 2, y + h, color);
		graphics.fill(x, y + 2, x + w, y + h - 2, color);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
	}

	private static void drawGradientBar(GuiGraphics graphics, int x, int y, int w, int h, int left, int right) {
		int steps = Math.max(1, Math.min(28, w));
		for (int i = 0; i < steps; i++) {
			float t0 = (float) i / steps;
			float t1 = (float) (i + 1) / steps;
			int sx0 = x + Math.round(w * t0);
			int sx1 = x + Math.round(w * t1);
			int col = lerpColor(left, right, (t0 + t1) * 0.5F);
			drawRoundedBar(graphics, sx0, y, Math.max(1, sx1 - sx0), h, col);
		}
	}

	private static int lerpColor(int c1, int c2, float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		int a = Math.round(((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
		int r = Math.round(((c1 >>> 16) & 0xFF) + (((c2 >>> 16) & 0xFF) - ((c1 >>> 16) & 0xFF)) * t);
		int g = Math.round(((c1 >>> 8) & 0xFF) + (((c2 >>> 8) & 0xFF) - ((c1 >>> 8) & 0xFF)) * t);
		int b = Math.round((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	private static String formatEffectName(String path, int amp) {
		String base = switch (path) {
			case "strength" -> "Сила";
			case "speed" -> "Скорость";
			case "absorption" -> "Поглощение";
			case "resistance" -> "Сопротивление";
			case "fire_resistance" -> "Огнестойкость";
			case "regeneration" -> "Регенерация";
			default -> path.replace('_', ' ');
		};
		if (amp <= 0) {
			return base;
		}
		return base + " " + toRoman(amp + 1);
	}

	private static String toRoman(int value) {
		return switch (value) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> String.valueOf(value);
		};
	}

	private static String formatDuration(int ticks) {
		if (ticks < 0) {
			return "∞";
		}
		int totalSec = ticks / 20;
		return String.format(Locale.ROOT, "%d:%02d", totalSec / 60, totalSec % 60);
	}

	private static String getInitials(String name) {
		if (name == null || name.isBlank()) {
			return "?";
		}
		return name.substring(0, Math.min(2, name.length())).toUpperCase(Locale.ROOT);
	}

	private static String trimToWidth(net.minecraft.client.gui.Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "…";
		int allowed = Math.max(0, maxWidth - font.width(ellipsis));
		return font.substrByWidth(Component.literal(text), allowed).getString() + ellipsis;
	}

	public static class SilentMenuScreen extends Screen {
		private enum Tab {
			HUD("HUD"),
			FUNTIME("FunTime"),
			VISUALS("Visuals"),
			THEMES("Themes");

			final String label;
			Tab(String label) { this.label = label; }
		}

		private record ModuleItem(Tab tab, String title, String desc, java.util.function.Supplier<String> stateLabel, Runnable toggle) {}

		private final Screen parent;
		private Tab activeTab = Tab.HUD;
		private EditBox searchBox;
		private final List<ModuleItem> modules = new ArrayList<>();

		private float openProgress = 0.0F;
		private float tabIndicatorY = 0.0F;
		private float targetScrollRow = 0.0F;
		private float smoothScrollRow = 0.0F;
		private final Map<String, Float> hoverProgress = new HashMap<>();

		protected SilentMenuScreen(Screen parent) {
			super(Component.literal("SILENT"));
			this.parent = parent;
			initModules();
		}

		private void initModules() {
			modules.add(new ModuleItem(Tab.HUD, "Watermark", "Капсула SILENT с ником, UID и временем", () -> showWatermark ? "ON" : "OFF", () -> showWatermark = !showWatermark));
			modules.add(new ModuleItem(Tab.HUD, "Swap Badge", "Индикатор режима AutoSwap в HUD", () -> showSwapStatus ? "ON" : "OFF", () -> showSwapStatus = !showSwapStatus));
			modules.add(new ModuleItem(Tab.HUD, "Potions HUD", "Карточки активных эффектов и таймеров", () -> showPotions ? "ON" : "OFF", () -> showPotions = !showPotions));
			modules.add(new ModuleItem(Tab.HUD, "Target HUD", "Карточка цели с HP и градиентным баром", () -> showTargetHud ? "ON" : "OFF", () -> showTargetHud = !showTargetHud));
			modules.add(new ModuleItem(Tab.HUD, "Combo Badge", "Счётчик серий попаданий по цели", () -> showCombo ? "ON" : "OFF", () -> showCombo = !showCombo));
			modules.add(new ModuleItem(Tab.HUD, "Color Speed", "Скорость переливания цветов", ExampleMod::flowSpeedLabel, ExampleMod::cycleFlowSpeed));

			modules.add(new ModuleItem(Tab.FUNTIME, "AutoSwap Mode", "Переключает талики и сферы (R)", () -> activeSwapMode.label, ExampleMod::cycleSwapMode));
			modules.add(new ModuleItem(Tab.FUNTIME, "Pearl Return (Ё)", "Возврат слота после броска перла", () -> pearlReturnSlot ? "ON" : "OFF", () -> pearlReturnSlot = !pearlReturnSlot));
			modules.add(new ModuleItem(Tab.FUNTIME, "Bind Trap (Z)", "Быстрый юз трапки из хотбара", () -> bindTrapEnabled ? "ON" : "OFF", () -> bindTrapEnabled = !bindTrapEnabled));
			modules.add(new ModuleItem(Tab.FUNTIME, "Bind Desor (X)", "Быстрый юз дезориента из хотбара", () -> bindDesorEnabled ? "ON" : "OFF", () -> bindDesorEnabled = !bindDesorEnabled));
			modules.add(new ModuleItem(Tab.FUNTIME, "Bind Plast (C)", "Быстрый юз пласта из хотбара", () -> bindPlastEnabled ? "ON" : "OFF", () -> bindPlastEnabled = !bindPlastEnabled));
			modules.add(new ModuleItem(Tab.FUNTIME, "Bind FT Extra (B)", "Аура / пыль / стан из хотбара", () -> bindExtraFtEnabled ? "ON" : "OFF", () -> bindExtraFtEnabled = !bindExtraFtEnabled));

			modules.add(new ModuleItem(Tab.VISUALS, "Master HUD", "Включает или скрывает весь оверлей SILENT", () -> hudVisible ? "ON" : "OFF", () -> hudVisible = !hudVisible));
			modules.add(new ModuleItem(Tab.VISUALS, "Color Flow", "Плавное переливание рамок и градиентов", () -> colorFlowEnabled ? "ON" : "OFF", () -> colorFlowEnabled = !colorFlowEnabled));
			modules.add(new ModuleItem(Tab.VISUALS, "Toggle Sound", "Звуковой отклик при переключении (V)", () -> soundOnToggle ? "ON" : "OFF", () -> soundOnToggle = !soundOnToggle));

			for (ThemeMode theme : ThemeMode.values()) {
				modules.add(new ModuleItem(
						Tab.THEMES,
						theme.label,
						"Пресет переливания темы",
						() -> activeTheme == theme ? "ACTIVE" : "OFF",
						() -> activeTheme = theme
				));
			}
		}

		@Override
		protected void init() {
			clearWidgets();
			int panelW = Math.min(540, this.width - 28);
			int panelH = Math.min(310, this.height - 28);
			int left = (this.width - panelW) / 2;
			int top = (this.height - panelH) / 2;

			int sideW = 128;
			int tabY = top + 46;
			if (tabIndicatorY == 0.0F) {
				tabIndicatorY = tabY;
			}
			for (Tab tab : Tab.values()) {
				final int currentTabY = tabY;
				Button tabBtn = Button.builder(Component.literal(tab.label), b -> {
					activeTab = tab;
					targetScrollRow = 0.0F;
					tabIndicatorY = currentTabY;
					rebuildCards(left, top, panelW, panelH, sideW);
				}).bounds(left + 10, tabY, sideW - 20, 22).build();
				addRenderableWidget(tabBtn);
				tabY += 28;
			}

			searchBox = new EditBox(this.font, left + sideW + 12, top + 12, panelW - sideW - 24, 20, Component.literal("Поиск"));
			searchBox.setHint(Component.literal("Поиск..."));
			searchBox.setResponder(s -> {
				targetScrollRow = 0.0F;
				rebuildCards(left, top, panelW, panelH, sideW);
			});
			addRenderableWidget(searchBox);

			rebuildCards(left, top, panelW, panelH, sideW);
		}

		private List<ModuleItem> filteredModules() {
			String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
			List<ModuleItem> filtered = new ArrayList<>();
			for (ModuleItem item : modules) {
				boolean matchesSearch = !query.isEmpty()
						&& (item.title.toLowerCase(Locale.ROOT).contains(query) || item.desc.toLowerCase(Locale.ROOT).contains(query));
				if (matchesSearch || item.tab == activeTab) {
					filtered.add(item);
				}
			}
			return filtered;
		}

		private void rebuildCards(int left, int top, int panelW, int panelH, int sideW) {
			List<Button> toRemove = new ArrayList<>();
			for (var child : children()) {
				if (child instanceof Button btn && btn.getX() >= left + sideW) {
					toRemove.add(btn);
				}
			}
			for (Button btn : toRemove) {
				removeWidget(btn);
			}

			List<ModuleItem> filtered = filteredModules();
			int contentX = left + sideW + 12;
			int contentY = top + 46;
			int colGap = 10;
			int cardW = (panelW - sideW - 24 - colGap) / 2;
			int cardH = 42;
			int rowGap = 10;
			int rowStride = cardH + rowGap;

			int visibleRows = Math.max(1, (panelH - 58) / rowStride);
			int totalRows = (filtered.size() + 1) / 2;
			int maxScroll = Math.max(0, totalRows - visibleRows);
			targetScrollRow = Math.max(0.0F, Math.min(targetScrollRow, maxScroll));

			for (int i = 0; i < filtered.size(); i++) {
				int col = i % 2;
				int row = i / 2;
				float drawRow = row - smoothScrollRow;
				if (drawRow < -1.0F || drawRow > visibleRows + 0.5F) {
					continue;
				}
				ModuleItem item = filtered.get(i);
				int bx = contentX + col * (cardW + colGap);
				int by = Math.round(contentY + drawRow * rowStride);

				String label = item.title + " [" + item.stateLabel.get() + "]";
				Button cardBtn = Button.builder(Component.literal(label), b -> {
					item.toggle.run();
					rebuildCards(left, top, panelW, panelH, sideW);
				}).bounds(bx, by, cardW, cardH).build();
				addRenderableWidget(cardBtn);
			}
		}

		@Override
		public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
			List<ModuleItem> filtered = filteredModules();
			int panelH = Math.min(310, this.height - 28);
			int visibleRows = Math.max(1, (panelH - 58) / 52);
			int totalRows = (filtered.size() + 1) / 2;
			int maxScroll = Math.max(0, totalRows - visibleRows);

			if (scrollY != 0) {
				targetScrollRow = (float) Math.max(0.0, Math.min(maxScroll, targetScrollRow - scrollY * 0.75));
				return true;
			}
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		}

		@Override
		public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			float dt = frameDeltaSec();
			flowTimeSec(dt);
			openProgress = damp(openProgress, 1.0F, 14.0F, dt);
			smoothScrollRow = damp(smoothScrollRow, targetScrollRow, 16.0F, dt);

			float easedOpen = easeOutCubic(openProgress);
			graphics.fill(0, 0, this.width, this.height, withAlpha(0x9903060E, easedOpen));

			int panelW = Math.min(540, this.width - 28);
			int panelH = Math.min(310, this.height - 28);
			int left = (this.width - panelW) / 2;
			int top = Math.round((this.height - panelH) / 2.0F + (1.0F - easedOpen) * 12.0F);
			int sideW = 128;

			drawGlowPill(graphics, left, top, panelW, panelH, 10, 0.3F, easedOpen);
			graphics.fill(left, top, left + sideW, top + panelH, withAlpha(activeTheme.glassBg, easedOpen));
			graphics.fill(left + sideW, top + 1, left + sideW + 1, top + panelH - 1, flowDark(0.7F, easedOpen));

			int desiredTabY = top + 46 + activeTab.ordinal() * 28;
			tabIndicatorY = damp(tabIndicatorY, desiredTabY, 18.0F, dt);
			graphics.fill(left + 8, Math.round(tabIndicatorY), left + sideW - 8, Math.round(tabIndicatorY) + 22, flowAccent(0.2F, 0.25F * easedOpen));
			graphics.fill(left + 6, Math.round(tabIndicatorY) + 2, left + 9, Math.round(tabIndicatorY) + 20, flowAccent(0.0F, easedOpen));

			graphics.drawString(this.font, "SILENT", left + 16, top + 16, withAlpha(TEXT_PRIMARY, easedOpen), true);
			graphics.drawString(this.font, activeTheme.label, left + 16, top + 30, flowAccent(0.0F, easedOpen), false);

			for (var child : children()) {
				if (child instanceof Button btn) {
					String key = btn.getX() + ":" + btn.getY() + ":" + btn.getMessage().getString();
					float targetHover = btn.isHovered() ? 1.0F : 0.0F;
					float hProg = damp(hoverProgress.getOrDefault(key, 0.0F), targetHover, 15.0F, dt);
					hoverProgress.put(key, hProg);
					if (hProg > 0.02F) {
						drawRectBorder(graphics, btn.getX(), btn.getY(), btn.getWidth(), btn.getHeight(), flowAccent(0.5F, 0.75F * hProg * easedOpen));
					}
				}
			}

			super.render(graphics, mouseX, mouseY, partialTick);
		}

		@Override
		public void onClose() {
			if (this.minecraft != null) {
				this.minecraft.setScreen(this.parent);
			}
		}
	}
}
