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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ExampleMod implements ClientModInitializer {
	private static final int GLASS_BG = 0xE6050B16;
	private static final int GLASS_INNER = 0xCC09182E;
	private static final int GLOW_OUTER = 0x2629B6FF;
	private static final int GLOW_MID = 0x5529B6FF;
	private static final int BORDER_CYAN = 0xFF4CC9FF;
	private static final int BORDER_BLUE = 0xFF1D6FE0;
	private static final int TEXT_PRIMARY = 0xFFF7FAFF;
	private static final int TEXT_MUTED = 0xFFB8CCE0;
	private static final int BAR_TRACK = 0xFF1A222E;
	private static final int BAR_LEFT = 0xFF1456D8;
	private static final int BAR_RIGHT = 0xFF38D6FF;
	private static final int ABS_BAR = 0xFF7CE8FF;

	public static boolean hudVisible = true;
	public static boolean showWatermark = true;
	public static boolean showPotions = true;
	public static boolean showTargetHud = true;
	public static boolean showCombo = true;
	public static boolean soundOnToggle = true;
	public static boolean auraToggleState = false;

	public static boolean bindTrapEnabled = true;
	public static boolean bindDesorEnabled = true;
	public static boolean bindPlastEnabled = true;

	private static KeyMapping menuKey;
	private static KeyMapping toggleHudKey;
	private static KeyMapping auraSoundKey;
	private static KeyMapping trapKey;
	private static KeyMapping desorKey;
	private static KeyMapping plastKey;

	private static LivingEntity lastTarget;
	private static long lastTargetTimeMs = 0L;
	private static float displayedHpRatio = 1.0F;

	private static int comboCount = 0;
	private static long lastComboHitMs = 0L;
	private static int lastKnownHurtTime = 0;

	@Override
	public void onInitializeClient() {
		menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.silenthud.menu",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_KP_0,
				KeyMapping.Category.MISC
		));
		toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.silenthud.hud_toggle",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_G,
				KeyMapping.Category.MISC
		));
		auraSoundKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.silenthud.aura_toggle",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_V,
				KeyMapping.Category.MISC
		));
		trapKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.silenthud.funtime_trap",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_Z,
				KeyMapping.Category.MISC
		));
		desorKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.silenthud.funtime_desor",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_X,
				KeyMapping.Category.MISC
		));
		plastKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.silenthud.funtime_plast",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_C,
				KeyMapping.Category.MISC
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (menuKey.consumeClick()) {
				if (client.screen == null) {
					client.setScreen(new SilentHudMenuScreen(null));
				}
			}

			while (toggleHudKey.consumeClick()) {
				hudVisible = !hudVisible;
				notifyActionBar(client, "SilentHud: " + (hudVisible ? "ON" : "OFF"));
			}

			while (auraSoundKey.consumeClick()) {
				auraToggleState = !auraToggleState;
				if (soundOnToggle) {
					playToggleSound(client, auraToggleState);
				}
				notifyActionBar(client, "Aura: " + (auraToggleState ? "ON" : "OFF"));
			}

			while (trapKey.consumeClick()) {
				if (bindTrapEnabled) {
					useHotbarItemByKeywords(client, "трап", "trap", "огнебор");
				}
			}
			while (desorKey.consumeClick()) {
				if (bindDesorEnabled) {
					useHotbarItemByKeywords(client, "дез", "дезориент", "disorient");
				}
			}
			while (plastKey.consumeClick()) {
				if (bindPlastEnabled) {
					useHotbarItemByKeywords(client, "пласт", "plast", "блок");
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
				} else if (isNewHit) {
					comboCount = Math.max(1, comboCount + 1);
					lastComboHitMs = now;
				}
				lastTarget = living;
				lastTargetTimeMs = now;
			} else if (now - lastTargetTimeMs > 4000L) {
				lastTarget = null;
			}
		});

		HudRenderCallback.EVENT.register(this::renderHud);
	}

	private static void playToggleSound(Minecraft client, boolean enabled) {
		if (client.player == null) {
			return;
		}
		float pitch = enabled ? 1.35F : 0.85F;
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), pitch, 0.7F));
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch * 1.1F, 0.35F));
	}

	private static void useHotbarItemByKeywords(Minecraft client, String... keywords) {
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
			notifyActionBar(client, "Предмет не найден в хотбаре");
			return;
		}

		client.player.getInventory().setSelectedSlot(foundSlot);
		client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
	}

	private static void notifyActionBar(Minecraft client, String text) {
		if (client.player != null) {
			client.player.displayClientMessage(Component.literal(text), true);
		}
	}

	private void renderHud(GuiGraphics graphics, DeltaTracker deltaTracker) {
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
		if (showCombo) {
			renderComboPill(client, graphics);
		}
		if (showPotions) {
			renderPotionCards(client, graphics);
		}
		if (showTargetHud) {
			renderTargetHud(client, graphics);
		}
	}

	private void renderWatermark(Minecraft client, GuiGraphics graphics) {
		String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
		String text = "SILENT » " + client.player.getName().getString() + " » UID: 118930 » " + timeStr;
		int h = 20;
		int w = Math.max(150, client.font.width(text) + 24);
		int x = 10;
		int y = 10;

		drawGlowPill(graphics, x, y, w, h, 9);
		graphics.drawString(client.font, text, x + 12, y + 6, TEXT_PRIMARY, true);
	}

	private void renderComboPill(Minecraft client, GuiGraphics graphics) {
		if (comboCount <= 0) {
			return;
		}
		String text = "COMBO » " + comboCount + "x";
		int w = client.font.width(text) + 22;
		int h = 19;
		int x = 10;
		int y = 36;

		drawGlowPill(graphics, x, y, w, h, 8);
		graphics.drawString(client.font, text, x + 11, y + 6, TEXT_PRIMARY, true);
	}

	private void renderPotionCards(Minecraft client, GuiGraphics graphics) {
		List<MobEffectInstance> effects = new ArrayList<>(client.player.getActiveEffects());
		if (effects.isEmpty()) {
			return;
		}

		int x = 10;
		int y = comboCount > 0 ? 62 : 36;
		int w = 132;
		int h = 34;
		int gap = 6;

		for (int i = 0; i < Math.min(effects.size(), 6); i++) {
			MobEffectInstance effect = effects.get(i);
			drawGlowPill(graphics, x, y, w, h, 8);

			Holder<MobEffect> holder = effect.getEffect();
			String rawName = holder.unwrapKey()
					.map(k -> k.identifier().getPath())
					.orElse("effect");
			String title = formatEffectName(rawName, effect.getAmplifier());
			String duration = formatDuration(effect.getDuration());

			int iconBox = 24;
			int ix = x + 6;
			int iy = y + 5;
			graphics.fill(ix, iy, ix + iconBox, iy + iconBox, 0x66122B4A);
			drawRectBorder(graphics, ix, iy, iconBox, iconBox, 0x884CC9FF);
			graphics.drawCenteredString(client.font, title.substring(0, 1).toUpperCase(Locale.ROOT), ix + iconBox / 2, iy + 8, BORDER_CYAN);

			int tx = x + 36;
			graphics.drawString(client.font, trimToWidth(client.font, title, w - 44), tx, y + 6, TEXT_PRIMARY, true);
			graphics.drawString(client.font, duration, tx, y + 18, TEXT_MUTED, false);

			y += h + gap;
		}
	}

	private void renderTargetHud(Minecraft client, GuiGraphics graphics) {
		LivingEntity target = lastTarget;
		if (target == null || !target.isAlive() || target.isRemoved()) {
			return;
		}

		int screenW = client.getWindow().getGuiScaledWidth();
		int screenH = client.getWindow().getGuiScaledHeight();

		int w = 186;
		int h = 56;
		int x = (screenW - w) / 2;
		int y = screenH - 118;

		drawGlowPill(graphics, x, y, w, h, 9);

		int avatarSize = 40;
		int ax = x + 8;
		int ay = y + 8;
		int avatarBg = target.hurtTime > 0 ? 0xE6B91C1C : 0xCC102238;
		graphics.fill(ax, ay, ax + avatarSize, ay + avatarSize, avatarBg);
		drawRectBorder(graphics, ax, ay, avatarSize, avatarSize, target.hurtTime > 0 ? 0xFFFF6B6B : BORDER_CYAN);

		String initials = getInitials(target.getName().getString());
		graphics.drawCenteredString(client.font, initials, ax + avatarSize / 2, ay + 16, TEXT_PRIMARY);

		int tx = ax + avatarSize + 10;
		String name = trimToWidth(client.font, target.getName().getString(), w - (tx - x) - 8);
		graphics.drawString(client.font, name, tx, y + 8, TEXT_PRIMARY, true);

		float hp = Math.max(0.0F, target.getHealth());
		float maxHp = Math.max(1.0F, target.getMaxHealth());
		float abs = Math.max(0.0F, target.getAbsorptionAmount());

		String hpText = abs > 0.05F
				? String.format(Locale.ROOT, "HP: %.1f (+%.1f)", hp, abs)
				: String.format(Locale.ROOT, "HP: %.1f", hp);
		graphics.drawString(client.font, hpText, tx, y + 20, TEXT_MUTED, true);

		int barX = tx;
		int barY = y + 34;
		int barW = w - (tx - x) - 10;
		int barH = 10;

		float targetRatio = Math.min(1.0F, hp / maxHp);
		displayedHpRatio += (targetRatio - displayedHpRatio) * 0.24F;

		drawRoundedBar(graphics, barX, barY, barW, barH, BAR_TRACK);
		int fillW = Math.round(barW * displayedHpRatio);
		if (fillW > 0) {
			drawGradientBar(graphics, barX, barY, fillW, barH, BAR_LEFT, BAR_RIGHT);
		}
		if (abs > 0.05F) {
			int absW = Math.min(barW, Math.max(2, Math.round(barW * (abs / maxHp))));
			graphics.fill(barX, barY - 2, barX + absW, barY, ABS_BAR);
		}
	}

	private static void drawGlowPill(GuiGraphics graphics, int x, int y, int w, int h, int radius) {
		graphics.fill(x - 3, y - 2, x + w + 3, y + h + 2, GLOW_OUTER);
		graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, GLOW_MID);
		graphics.fill(x, y, x + w, y + h, GLASS_BG);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, GLASS_INNER);
		drawRectBorder(graphics, x, y, w, h, BORDER_BLUE);
		graphics.fill(x + radius, y, x + w - radius, y + 1, BORDER_CYAN);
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
		int steps = Math.max(1, Math.min(24, w));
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

	public static class SilentHudMenuScreen extends Screen {
		private final Screen parent;

		protected SilentHudMenuScreen(Screen parent) {
			super(Component.literal("SilentHud Menu"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			int left = this.width / 2 - 110;
			int top = this.height / 2 - 96;
			int w = 220;
			int h = 20;
			int step = 24;

			addRenderableWidget(Button.builder(flagLabel("Watermark", showWatermark), b -> {
				showWatermark = !showWatermark;
				b.setMessage(flagLabel("Watermark", showWatermark));
			}).bounds(left, top, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("Potions HUD", showPotions), b -> {
				showPotions = !showPotions;
				b.setMessage(flagLabel("Potions HUD", showPotions));
			}).bounds(left, top + step, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("Target HUD", showTargetHud), b -> {
				showTargetHud = !showTargetHud;
				b.setMessage(flagLabel("Target HUD", showTargetHud));
			}).bounds(left, top + step * 2, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("Combo", showCombo), b -> {
				showCombo = !showCombo;
				b.setMessage(flagLabel("Combo", showCombo));
			}).bounds(left, top + step * 3, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("Sound on Toggle (V)", soundOnToggle), b -> {
				soundOnToggle = !soundOnToggle;
				b.setMessage(flagLabel("Sound on Toggle (V)", soundOnToggle));
			}).bounds(left, top + step * 4, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("FunTime Trap (Z)", bindTrapEnabled), b -> {
				bindTrapEnabled = !bindTrapEnabled;
				b.setMessage(flagLabel("FunTime Trap (Z)", bindTrapEnabled));
			}).bounds(left, top + step * 5, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("FunTime Desor (X)", bindDesorEnabled), b -> {
				bindDesorEnabled = !bindDesorEnabled;
				b.setMessage(flagLabel("FunTime Desor (X)", bindDesorEnabled));
			}).bounds(left, top + step * 6, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("FunTime Plast (C)", bindPlastEnabled), b -> {
				bindPlastEnabled = !bindPlastEnabled;
				b.setMessage(flagLabel("FunTime Plast (C)", bindPlastEnabled));
			}).bounds(left, top + step * 7, w, h).build());
		}

		private static Component flagLabel(String name, boolean value) {
			return Component.literal(name + ": " + (value ? "ON" : "OFF"));
		}

		@Override
		public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			graphics.fill(0, 0, this.width, this.height, 0x88040814);
			graphics.drawCenteredString(this.font, "SilentHud SETTINGS", this.width / 2, this.height / 2 - 116, TEXT_PRIMARY);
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
