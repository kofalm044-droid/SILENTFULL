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
import net.minecraft.world.entity.EquipmentSlot;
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
	private static final int BG_DARK = 0xD4040710;
	private static final int BG_BLUE = 0xC2091E42;
	private static final int TEXT_MAIN = 0xFFF5F9FF;
	private static final int TEXT_SUB = 0xFFA4BEDB;
	private static final int HP_BG = 0xFF0A1424;
	private static final int ABS_COLOR = 0xFF67E8F9;

	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD,
			EquipmentSlot.CHEST,
			EquipmentSlot.LEGS,
			EquipmentSlot.FEET
	};

	public static boolean hudVisible = true;
	public static boolean showWatermark = true;
	public static boolean showPotions = true;
	public static boolean showTargetHud = true;
	public static boolean showCombo = true;
	public static boolean threeColorBorder = true;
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
					playNiceToggleSound(client, auraToggleState);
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

	private static void playNiceToggleSound(Minecraft client, boolean enabled) {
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

		float timeSec = (System.currentTimeMillis() % 1_000_000L) / 1000.0F;

		if (showWatermark) {
			renderWatermark(client, graphics, timeSec);
		}
		if (showCombo) {
			renderComboBadge(client, graphics, timeSec);
		}
		if (showPotions) {
			renderPotionList(client, graphics, timeSec);
		}
		if (showTargetHud) {
			renderTargetHud(client, graphics, timeSec);
		}
	}

	private void renderWatermark(Minecraft client, GuiGraphics graphics, float timeSec) {
		String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
		String text = "SILENT » " + client.player.getName().getString() + " » " + timeStr;
		int w = client.font.width(text) + 16;
		int h = 18;
		int x = 10;
		int y = 10;

		drawStyledCard(graphics, x, y, w, h, timeSec, 0.0F);
		graphics.drawString(client.font, text, x + 8, y + 5, TEXT_MAIN, true);
	}

	private void renderComboBadge(Minecraft client, GuiGraphics graphics, float timeSec) {
		if (comboCount <= 0) {
			return;
		}
		int x = 10;
		int y = 106;
		int w = 98;
		int h = 22;

		drawStyledCard(graphics, x, y, w, h, timeSec, 0.4F);
		graphics.drawString(client.font, "COMBO: " + comboCount + "x", x + 8, y + 7, TEXT_MAIN, true);
	}

	private void renderPotionList(Minecraft client, GuiGraphics graphics, float timeSec) {
		List<MobEffectInstance> effects = new ArrayList<>(client.player.getActiveEffects());
		if (effects.isEmpty()) {
			return;
		}

		int x = 10;
		int y = 135;
		int cardW = 118;
		int cardH = 24;
		int gap = 4;

		for (int i = 0; i < effects.size(); i++) {
			MobEffectInstance effect = effects.get(i);
			float phase = i * 0.35F;
			drawStyledCard(graphics, x, y, cardW, cardH, timeSec, phase);

			Holder<MobEffect> holder = effect.getEffect();
			String name = holder.value().getClass().getSimpleName();
			int amp = effect.getAmplifier();
			String title = amp > 0 ? name + " " + toRoman(amp + 1) : name;
			String time = formatDuration(effect.getDuration());

			graphics.fill(x + 6, y + 6, x + 18, y + 18, 0xFF38D6FF);
			graphics.drawString(client.font, trimToWidth(client.font, title, cardW - 28), x + 23, y + 4, TEXT_MAIN, false);
			graphics.drawString(client.font, time, x + 23, y + 14, TEXT_SUB, false);

			y += cardH + gap;
		}
	}

	private void renderTargetHud(Minecraft client, GuiGraphics graphics, float timeSec) {
		LivingEntity target = lastTarget;
		if (target == null || !target.isAlive() || target.isRemoved()) {
			return;
		}

		int screenW = client.getWindow().getGuiScaledWidth();
		int screenH = client.getWindow().getGuiScaledHeight();

		int w = 182;
		int h = 60;
		int x = (int) (screenW * 0.60F);
		int y = screenH - 98;

		drawStyledCard(graphics, x, y, w, h, timeSec, 0.8F);

		int faceSize = 30;
		int faceX = x + 7;
		int faceY = y + 7;
		graphics.fill(faceX, faceY, faceX + faceSize, faceY + faceSize, 0xFF102444);
		drawThreeColorBorder(graphics, faceX - 1, faceY - 1, faceSize + 2, faceSize + 2, timeSec, 1.1F);

		String name = target.getName().getString();
		graphics.drawString(client.font, trimToWidth(client.font, name, 104), x + 43, y + 6, TEXT_MAIN, true);

		int equipX = x + 43;
		int equipY = y + 17;
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			renderMiniItem(graphics, target.getItemBySlot(slot), equipX, equipY);
			equipX += 14;
		}
		renderMiniItem(graphics, target.getMainHandItem(), equipX + 2, equipY);
		renderMiniItem(graphics, target.getOffhandItem(), equipX + 16, equipY);

		float hp = Math.max(0.0F, target.getHealth());
		float maxHp = Math.max(1.0F, target.getMaxHealth());
		float abs = Math.max(0.0F, target.getAbsorptionAmount());

		String hpNumbers = abs > 0.05F
				? String.format(Locale.ROOT, "%.1f HP  +%.1f AB", hp, abs)
				: String.format(Locale.ROOT, "%.1f / %.1f HP", hp, maxHp);

		int barX = x + 7;
		int barY = y + 48;
		int barW = w - 14;
		int barH = 6;

		graphics.drawString(client.font, hpNumbers, barX, barY - 10, TEXT_MAIN, true);

		float targetRatio = Math.min(1.0F, hp / maxHp);
		displayedHpRatio += (targetRatio - displayedHpRatio) * 0.22F;

		graphics.fill(barX, barY, barX + barW, barY + barH, HP_BG);
		int hpFillW = Math.round(barW * displayedHpRatio);
		drawHorizontalGradient(
				graphics,
				barX,
				barY,
				barX + hpFillW,
				barY + barH,
				blueberryTripleColor(timeSec, 0.2F),
				blueberryTripleColor(timeSec, 1.4F)
		);

		if (abs > 0.05F) {
			float absRatio = Math.min(1.0F, abs / maxHp);
			int absW = Math.max(2, Math.round(barW * absRatio));
			graphics.fill(barX, barY - 2, barX + absW, barY, ABS_COLOR);
		}
	}

	private void renderMiniItem(GuiGraphics graphics, ItemStack stack, int x, int y) {
		graphics.fill(x, y, x + 12, y + 12, 0x66060C18);
		if (stack == null || stack.isEmpty()) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(0.75F, 0.75F);
		graphics.renderItem(stack, 0, 0);
		graphics.pose().popMatrix();
	}

	private void drawStyledCard(GuiGraphics graphics, int x, int y, int w, int h, float timeSec, float phase) {
		float wave = 0.5F + 0.5F * (float) Math.sin(timeSec * 1.8F + phase);
		int bgColor = lerpColor(BG_DARK, BG_BLUE, wave * 0.6F);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bgColor);
		drawThreeColorBorder(graphics, x, y, w, h, timeSec, phase);
	}

	private static void drawThreeColorBorder(GuiGraphics graphics, int x, int y, int w, int h, float timeSec, float phase) {
		if (!threeColorBorder) {
			int c = blueberryTripleColor(timeSec, phase);
			graphics.fill(x + 1, y, x + w - 1, y + 1, c);
			graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, c);
			graphics.fill(x, y + 1, x + 1, y + h - 1, c);
			graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
			return;
		}

		int c1 = blueberryTripleColor(timeSec, phase);
		int c2 = blueberryTripleColor(timeSec, phase + 1.2F);
		int c3 = blueberryTripleColor(timeSec, phase + 2.4F);

		drawHorizontalGradient(graphics, x + 1, y, x + w - 1, y + 1, c1, c2);
		drawHorizontalGradient(graphics, x + 1, y + h - 1, x + w - 1, y + h, c3, c1);
		graphics.fill(x, y + 1, x + 1, y + h - 1, c1);
		graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, c3);
	}

	private static void drawHorizontalGradient(GuiGraphics graphics, int x0, int y0, int x1, int y1, int leftColor, int rightColor) {
		if (x1 <= x0 || y1 <= y0) {
			return;
		}
		int steps = Math.max(1, Math.min(24, x1 - x0));
		for (int i = 0; i < steps; i++) {
			float t0 = (float) i / steps;
			float t1 = (float) (i + 1) / steps;
			int sx0 = x0 + Math.round((x1 - x0) * t0);
			int sx1 = x0 + Math.round((x1 - x0) * t1);
			graphics.fill(sx0, y0, sx1, y1, lerpColor(leftColor, rightColor, (t0 + t1) * 0.5F));
		}
	}

	private static int blueberryTripleColor(float timeSec, float phase) {
		float t = 0.5F + 0.5F * (float) Math.sin(timeSec * 2.2F + phase);
		int deepBlackBlue = 0xFF071124;
		int cobalt = 0xFF1648A8;
		int neonCyan = 0xFF38D6FF;
		if (t < 0.5F) {
			return lerpColor(deepBlackBlue, cobalt, t * 2.0F);
		}
		return lerpColor(cobalt, neonCyan, (t - 0.5F) * 2.0F);
	}

	private static int lerpColor(int c1, int c2, float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		int a = Math.round(((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
		int r = Math.round(((c1 >>> 16) & 0xFF) + (((c2 >>> 16) & 0xFF) - ((c1 >>> 16) & 0xFF)) * t);
		int g = Math.round(((c1 >>> 8) & 0xFF) + (((c2 >>> 8) & 0xFF) - ((c1 >>> 8) & 0xFF)) * t);
		int b = Math.round((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	private static String formatDuration(int ticks) {
		if (ticks < 0) {
			return "∞";
		}
		int totalSec = ticks / 20;
		return String.format(Locale.ROOT, "%d:%02d", totalSec / 60, totalSec % 60);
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

	private static String trimToWidth(net.minecraft.client.gui.Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "…";
		int allowed = Math.max(0, maxWidth - font.width(ellipsis));
		String trimmed = font.substrByWidth(Component.literal(text), allowed).getString();
		return trimmed + ellipsis;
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

			addRenderableWidget(Button.builder(flagLabel("3-Color Border", threeColorBorder), b -> {
				threeColorBorder = !threeColorBorder;
				b.setMessage(flagLabel("3-Color Border", threeColorBorder));
			}).bounds(left, top + step * 4, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("Sound on Toggle (V)", soundOnToggle), b -> {
				soundOnToggle = !soundOnToggle;
				b.setMessage(flagLabel("Sound on Toggle (V)", soundOnToggle));
			}).bounds(left, top + step * 5, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("FunTime Trap (Z)", bindTrapEnabled), b -> {
				bindTrapEnabled = !bindTrapEnabled;
				b.setMessage(flagLabel("FunTime Trap (Z)", bindTrapEnabled));
			}).bounds(left, top + step * 6, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("FunTime Desor (X)", bindDesorEnabled), b -> {
				bindDesorEnabled = !bindDesorEnabled;
				b.setMessage(flagLabel("FunTime Desor (X)", bindDesorEnabled));
			}).bounds(left, top + step * 7, w, h).build());

			addRenderableWidget(Button.builder(flagLabel("FunTime Plast (C)", bindPlastEnabled), b -> {
				bindPlastEnabled = !bindPlastEnabled;
				b.setMessage(flagLabel("FunTime Plast (C)", bindPlastEnabled));
			}).bounds(left, top + step * 8, w, h).build());
		}

		private static Component flagLabel(String name, boolean value) {
			return Component.literal(name + ": " + (value ? "ON" : "OFF"));
		}

		@Override
		public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			graphics.fill(0, 0, this.width, this.height, 0x88040814);
			graphics.drawCenteredString(this.font, "SilentHud SETTINGS", this.width / 2, this.height / 2 - 116, TEXT_MAIN);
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
