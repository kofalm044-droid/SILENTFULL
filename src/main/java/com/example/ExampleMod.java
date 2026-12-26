package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class ExampleMod implements ClientModInitializer {
    private enum Bind {
        PANIC("Panic hide / restore", GLFW.GLFW_KEY_PAGE_UP),
        AIR_HELPER("Air Helper toggle", GLFW.GLFW_KEY_H),
        TRIGGER_BOT("TriggerBot toggle", GLFW.GLFW_KEY_V),
        AUTO_SWAP("AutoSwap", GLFW.GLFW_KEY_R),
        PEARL("Pearl from inventory", GLFW.GLFW_KEY_GRAVE_ACCENT),
        TRAP("FunTime: Trap", GLFW.GLFW_KEY_Z),
        DESOR("FunTime: Disorient", GLFW.GLFW_KEY_X),
        PLAST("FunTime: Charka (Berestya)", GLFW.GLFW_KEY_C),
        EXTRA("FunTime: Extra item", GLFW.GLFW_KEY_B);

        final String description;
        final int defaultKey;
        KeyMapping mapping;
        boolean wasDown;

        Bind(String description, int defaultKey) {
            this.description = description;
            this.defaultKey = defaultKey;
        }
    }

    private enum SwapMode { TALISMAN_TO_SPHERE, TALISMAN_TO_TALISMAN, SPHERE_TO_SPHERE }

    private enum AirMode { MATRIX, SNAP, MATRIX_SNAP, LOCK_HIT }

    private enum TriggerMode { CRITS_ONLY, SMART_CRITS, ANY_READY }

    private static final Map<Bind, KeyMapping> KEYS = new EnumMap<>(Bind.class);
    private static KeyMapping menuKey;
    private static KeyMapping menuKeyAlt;
    private static SwapMode swapMode = SwapMode.TALISMAN_TO_SPHERE;
    private static AirMode airMode = AirMode.MATRIX;
    private static TriggerMode triggerMode = TriggerMode.CRITS_ONLY;
    private static boolean airHelperEnabled;
    private static boolean triggerBotEnabled;
    private static boolean smartCritsEnabled = true;
    private static boolean throughWallsEnabled;
    private static boolean panicHidden;
    private static boolean savedAirHelper;
    private static boolean savedTriggerBot;
    private static int airCooldown;
    private static int triggerCooldown;
    private static int sprintBlockTicks;
    private static int actionPauseTicks;
    private static int rotAttackDelayTicks;
    private static int smartCritsHitCounter;
    private static final int SMART_CRITS_BYPASS_COUNT = 3;
    private static boolean hitThisFall;
    private static boolean triggerHitThisFall;
    private static boolean pearlReturnSlot = true;

    private static final double MIN_RANGE = 2.40;
    private static final double MAX_RANGE = 4.50;
    private static double combatRange = 3.25;

    private static final float MAX_STEP_YAW = 12.0F;
    private static final float MAX_STEP_PITCH = 8.0F;

    @Override
    public void onInitializeClient() {
        loadConfig();

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.silenthud.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));
        menuKeyAlt = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.silenthud.open_menu_p", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_P, KeyMapping.Category.MISC));

        for (Bind bind : Bind.values()) {
            KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.silenthud." + bind.name().toLowerCase(Locale.ROOT),
                    InputConstants.Type.KEYSYM,
                    bind.defaultKey,
                    KeyMapping.Category.MISC));
            bind.mapping = key;
            KEYS.put(bind, key);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (actionPauseTicks > 0) actionPauseTicks--;
            if (rotAttackDelayTicks > 0) rotAttackDelayTicks--;

            if (sprintBlockTicks > 0) {
                sprintBlockTicks--;
                if (client.player != null) {
                    client.player.setSprinting(false);
                }
            }

            boolean openMenu = (menuKey != null && menuKey.consumeClick())
                    || (menuKeyAlt != null && menuKeyAlt.consumeClick());
            if (openMenu && client.screen == null) {
                client.setScreen(new BindScreen());
            }
            if (client.screen instanceof BindScreen) return;

            if (pressed(client, Bind.PANIC)) {
                panicHidden = !panicHidden;
                if (panicHidden) {
                    savedAirHelper = airHelperEnabled;
                    savedTriggerBot = triggerBotEnabled;
                    airHelperEnabled = false;
                    triggerBotEnabled = false;
                    resetAirHelper();
                    resetTriggerBot();
                    action(client, "Мод скрыт (PgUp — вернуть)");
                } else {
                    airHelperEnabled = savedAirHelper;
                    triggerBotEnabled = savedTriggerBot;
                    action(client, "Мод восстановлен");
                }
            }
            if (panicHidden) return;

            if (pressed(client, Bind.AIR_HELPER)) {
                airHelperEnabled = !airHelperEnabled;
                resetAirHelper();
                saveConfig();
                action(client, "Air Helper: " + (airHelperEnabled ? "ON" : "OFF") + " [" + BindScreen.airModeName() + "]");
            }
            if (pressed(client, Bind.TRIGGER_BOT)) {
                triggerBotEnabled = !triggerBotEnabled;
                resetTriggerBot();
                saveConfig();
                action(client, "TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF") + " [" + BindScreen.triggerModeName() + "]");
            }
            if (pressed(client, Bind.AUTO_SWAP)) {
                actionPauseTicks = 4;
                autoSwap(client);
            }
            if (pressed(client, Bind.PEARL)) {
                actionPauseTicks = 5;
                usePearlFromInventory(client);
            }
            if (pressed(client, Bind.TRAP)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "трап", "trap", "огнебор");
            }
            if (pressed(client, Bind.DESOR)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "дез", "дезориент", "disorient");
            }
            if (pressed(client, Bind.PLAST)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "берест", "чарк", "berest", "charka");
            }
            if (pressed(client, Bind.EXTRA)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "аура", "пыль", "стан", "взрыв");
            }

            if (client.player == null || client.level == null) {
                resetAirHelper();
                resetTriggerBot();
                return;
            }

            boolean lockFeedsTrigger = airHelperEnabled && airMode == AirMode.LOCK_HIT;

            if (airHelperEnabled) {
                tickAirHelper(client, client.player, lockFeedsTrigger);
            } else {
                resetAirHelper();
            }

            if (triggerBotEnabled || lockFeedsTrigger) {
                tickTriggerBot(client, client.player);
            } else {
                resetTriggerBot();
            }
        });
    }

    private static boolean pressed(Minecraft client, Bind bind) {
        KeyMapping key = bind.mapping;
        boolean down = key != null && key.isDown();
        boolean result = down && !bind.wasDown;
        bind.wasDown = down;
        if (key != null) while (key.consumeClick()) { /* clear queued presses */ }
        return result;
    }

    private static void action(Minecraft client, String message) {
        if (client.player != null) client.player.displayClientMessage(Component.literal(message), true);
    }

    private static void resetAirHelper() {
        airCooldown = 0;
        sprintBlockTicks = 0;
        actionPauseTicks = 0;
        rotAttackDelayTicks = 0;
        smartCritsHitCounter = 0;
        hitThisFall = false;
    }

    private static void resetTriggerBot() {
        triggerCooldown = 0;
        triggerHitThisFall = false;
    }

    private static void blockSprintAfterHit(Minecraft client, Player player, int ticks) {
        sprintBlockTicks = Math.max(sprintBlockTicks, ticks);
        player.setSprinting(false);
        if (client.options != null && client.options.keySprint != null && client.options.keySprint.isDown()) {
            client.options.keySprint.setDown(false);
        }
    }

    private static void tickTriggerBot(Minecraft client, Player player) {
        if (triggerCooldown > 0) triggerCooldown--;
        if (player.onGround()) {
            triggerHitThisFall = false;
            smartCritsHitCounter = 0;
        }
        if (client.gameMode == null || client.screen != null || actionPauseTicks > 0) return;

        boolean isLockHit = airHelperEnabled && airMode == AirMode.LOCK_HIT;
        boolean requireLos = !(isLockHit || throughWallsEnabled);
        LivingEntity target = findNearestTarget(client, player, combatRange, requireLos);
        if (target == null) return;

        if (triggerCooldown > 0 || player.swingTime > 0) return;

        float strength = player.getAttackStrengthScale(0.5F);
        boolean readyToHit;
        if (isLockHit) {
            boolean smartCritsActive = smartCritsEnabled && smartCritsHitCounter >= SMART_CRITS_BYPASS_COUNT;
            if (smartCritsActive) {
                readyToHit = !player.onGround() && strength >= 0.88F && canCritStrike(player);
            } else {
                readyToHit = strength >= 0.85F;
            }
        } else {
            readyToHit = switch (triggerMode) {
                case CRITS_ONLY -> !player.onGround() && !triggerHitThisFall
                        && strength >= 0.92F
                        && canCritStrike(player);
                case SMART_CRITS -> !player.onGround() && !triggerHitThisFall
                        && strength >= 0.88F
                        && canCritStrike(player);
                case ANY_READY -> strength >= 0.94F;
            };
        }
        if (!readyToHit) return;

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        blockSprintAfterHit(client, player, isLockHit ? 3 : 7);
        triggerHitThisFall = true;
        hitThisFall = true;
        if (isLockHit && smartCritsEnabled) {
            smartCritsHitCounter++;
        }
        triggerCooldown = isLockHit
                ? Math.max(4, weaponCooldown(player.getMainHandItem()) - 3)
                : weaponCooldown(player.getMainHandItem());
    }

    private static void tickAirHelper(Minecraft client, Player player, boolean aimOnlyForTrigger) {
        if (airCooldown > 0) airCooldown--;
        if (player.onGround()) hitThisFall = false;
        if (client.level == null || client.gameMode == null || client.screen != null) return;
        if (actionPauseTicks > 0) return;

        boolean requireLos = !(aimOnlyForTrigger || throughWallsEnabled);
        LivingEntity target = findNearestTarget(client, player, combatRange, requireLos);
        if (target == null) return;

        AABB box = target.getBoundingBox();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vec3 aimPoint = new Vec3(
                (box.minX + box.maxX) * 0.5 + rng.nextDouble(-0.05, 0.05),
                Mth.lerp(rng.nextDouble(0.48, 0.66), box.minY, box.maxY),
                (box.minZ + box.maxZ) * 0.5 + rng.nextDouble(-0.05, 0.05)
        );

        if (aimOnlyForTrigger) {
            gentleAssist(player, aimPoint, 0.85F, true);
            return;
        }

        float strength = player.getAttackStrengthScale(0.5F);
        if (player.onGround() || hitThisFall || airCooldown > 0 || player.swingTime > 0
                || strength < 0.92F || !canCritStrike(player)) return;

        if (airMode == AirMode.MATRIX_SNAP) {
            if (gentleAssist(player, aimPoint, 0.22F, false)) {
                rotAttackDelayTicks = 1;
                return;
            }
        } else if (airMode == AirMode.SNAP) {
            if (gentleAssist(player, aimPoint, 0.35F, false)) {
                rotAttackDelayTicks = 1;
                return;
            }
        }

        if (rotAttackDelayTicks > 0) return;

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        blockSprintAfterHit(client, player, 8);
        hitThisFall = true;
        triggerHitThisFall = true;
        airCooldown = weaponCooldown(player.getMainHandItem());
    }

    private static LivingEntity findNearestTarget(Minecraft client, Player player, double range, boolean requireLineOfSight) {
        double rangeSq = range * range;
        return client.level.getEntitiesOfClass(
                        LivingEntity.class,
                        player.getBoundingBox().inflate(range),
                        entity -> entity.isAlive() && entity != player
                                && entity.distanceToSqr(player) <= rangeSq
                                && (!requireLineOfSight || player.hasLineOfSight(entity)))
                .stream()
                .min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player)))
                .orElse(null);
    }

    private static boolean gentleAssist(Player player, Vec3 targetPos, float factor, boolean full360) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = Mth.clamp((float) (-Math.toDegrees(Math.atan2(dy, Math.max(horiz, 1.0e-4)))), -80.0F, 80.0F);

        float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
        float pitchDiff = Mth.wrapDegrees(targetPitch - player.getXRot());

        if (Math.abs(yawDiff) < 1.2F && Math.abs(pitchDiff) < 1.2F) return false;

        if (full360) {
            player.setYRot(player.getYRot() + yawDiff * factor);
            player.setXRot(Mth.clamp(player.getXRot() + pitchDiff * factor, -85.0F, 85.0F));
            return true;
        }

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        float yawStep = Mth.clamp(yawDiff * factor, -MAX_STEP_YAW, MAX_STEP_YAW) + rng.nextFloat(-0.6F, 0.6F);
        float pitchStep = Mth.clamp(pitchDiff * factor, -MAX_STEP_PITCH, MAX_STEP_PITCH) + rng.nextFloat(-0.4F, 0.4F);

        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -85.0F, 85.0F));
        return true;
    }

    private static boolean canCritStrike(Player player) {
        return !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && !player.isPassenger() && !player.isFallFlying()
                && player.getDeltaMovement().y < -0.02 && player.fallDistance > 0.0F;
    }

    private static int weaponCooldown(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 5;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        if (id.contains("netherite_axe") || id.contains("diamond_axe")) return 13;
        if (id.endsWith("_axe")) return 15;
        if (id.endsWith("_sword")) return 8;
        if (id.contains("trident") || id.contains("spear")) return 11;
        if (id.endsWith("_pickaxe") || id.endsWith("_shovel")) return 12;
        return 7;
    }

    private static void autoSwap(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        ItemStack offhand = client.player.getOffhandItem();
        boolean wantSphere;
        boolean wantTalisman;

        switch (swapMode) {
            case TALISMAN_TO_SPHERE -> {
                if (isTalisman(offhand)) {
                    wantSphere = true;
                    wantTalisman = false;
                } else {
                    wantSphere = false;
                    wantTalisman = true;
                }
            }
            case TALISMAN_TO_TALISMAN -> {
                wantSphere = false;
                wantTalisman = true;
            }
            case SPHERE_TO_SPHERE -> {
                wantSphere = true;
                wantTalisman = false;
            }
            default -> { return; }
        }

        int target = findSlot(client, wantSphere, wantTalisman, offhand);
        if (target < 0) {
            action(client, wantSphere
                    ? "AutoSwap: сфера не найдена в инвентаре"
                    : "AutoSwap: талисман не найден в инвентаре");
            return;
        }

        int syncSlot = target < 9 ? target + 36 : target;
        client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                syncSlot, 40, ClickType.SWAP, client.player);
    }

    private static int findSlot(Minecraft client, boolean preferSphere, boolean preferTalisman, ItemStack exclude) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, exclude)) continue;
            if (preferSphere && isSphere(stack)) return i;
            if (preferTalisman && isTalisman(stack)) return i;
        }
        return -1;
    }

    private static boolean isTalisman(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("талисман") || name.contains("talisman") || name.contains("талик");
    }

    private static boolean isSphere(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("сфер") || name.contains("sphere") || name.contains("орб");
    }

    private static void usePearlFromInventory(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        int previous = client.player.getInventory().getSelectedSlot();
        for (int slot = 0; slot < 9; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
                client.player.getInventory().setSelectedSlot(slot);
                client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                if (pearlReturnSlot) client.player.getInventory().setSelectedSlot(previous);
                return;
            }
        }
        int inventorySlot = -1;
        for (int slot = 9; slot < 36; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
                inventorySlot = slot;
                break;
            }
        }
        if (inventorySlot < 0) {
            action(client, "Перл не найден в инвентаре");
            return;
        }
        int container = client.player.inventoryMenu.containerId;
        client.gameMode.handleInventoryMouseClick(container, inventorySlot, previous, ClickType.SWAP, client.player);
        client.player.getInventory().setSelectedSlot(previous);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
        if (pearlReturnSlot) {
            client.gameMode.handleInventoryMouseClick(container, inventorySlot, previous, ClickType.SWAP, client.player);
            client.player.getInventory().setSelectedSlot(previous);
        }
    }

    private static void useFunTimeItem(Minecraft client, String... keywords) {
        if (client.player == null || client.gameMode == null) return;
        int found = -1;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            for (String keyword : keywords) {
                if (name.contains(keyword.toLowerCase(Locale.ROOT))) {
                    found = slot;
                    break;
                }
            }
            if (found >= 0) break;
        }
        if (found < 0) {
            action(client, "Предмет FunTime не найден в хотбаре");
            return;
        }
        client.player.getInventory().setSelectedSlot(found);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("silenthud.json");
    }

    private static void loadConfig() {
        try {
            Path path = configPath();
            if (!Files.exists(path)) return;
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            swapMode = parseEnum(raw, "swapMode", SwapMode.class, swapMode);
            airMode = parseEnum(raw, "airMode", AirMode.class, airMode);
            triggerMode = parseEnum(raw, "triggerMode", TriggerMode.class, triggerMode);
            airHelperEnabled = parseBool(raw, "airHelperEnabled", airHelperEnabled);
            triggerBotEnabled = parseBool(raw, "triggerBotEnabled", triggerBotEnabled);
            smartCritsEnabled = parseBool(raw, "smartCritsEnabled", smartCritsEnabled);
            throughWallsEnabled = parseBool(raw, "throughWallsEnabled", throughWallsEnabled);
            pearlReturnSlot = parseBool(raw, "pearlReturnSlot", pearlReturnSlot);
            combatRange = Mth.clamp(parseDouble(raw, "combatRange", combatRange), MIN_RANGE, MAX_RANGE);
        } catch (Exception ignored) {
        }
    }

    private static void saveConfig() {
        try {
            Path path = configPath();
            Files.createDirectories(path.getParent());
            String json = "{\n"
                    + "  \"swapMode\": \"" + swapMode.name() + "\",\n"
                    + "  \"airMode\": \"" + airMode.name() + "\",\n"
                    + "  \"triggerMode\": \"" + triggerMode.name() + "\",\n"
                    + "  \"airHelperEnabled\": " + airHelperEnabled + ",\n"
                    + "  \"triggerBotEnabled\": " + triggerBotEnabled + ",\n"
                    + "  \"smartCritsEnabled\": " + smartCritsEnabled + ",\n"
                    + "  \"throughWallsEnabled\": " + throughWallsEnabled + ",\n"
                    + "  \"pearlReturnSlot\": " + pearlReturnSlot + ",\n"
                    + "  \"combatRange\": " + String.format(Locale.ROOT, "%.2f", combatRange) + "\n"
                    + "}\n";
            Files.writeString(path, json, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static <E extends Enum<E>> E parseEnum(String json, String key, Class<E> type, E fallback) {
        String marker = "\"" + key + "\": \"";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int start = idx + marker.length();
        int end = json.indexOf('"', start);
        if (end < 0) return fallback;
        try {
            return Enum.valueOf(type, json.substring(start, end));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static boolean parseBool(String json, String key, boolean fallback) {
        String marker = "\"" + key + "\": ";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        String rest = json.substring(idx + marker.length()).trim();
        if (rest.startsWith("true")) return true;
        if (rest.startsWith("false")) return false;
        return fallback;
    }

    private static double parseDouble(String json, String key, double fallback) {
        String marker = "\"" + key + "\": ";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int start = idx + marker.length();
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '.' || json.charAt(end) == '-')) {
            end++;
        }
        try {
            return Double.parseDouble(json.substring(start, end));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static final class RangeSlider extends AbstractSliderButton {
        private RangeSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), toNormalized(combatRange));
            updateMessage();
        }

        private static double toNormalized(double value) {
            return Mth.clamp((value - MIN_RANGE) / (MAX_RANGE - MIN_RANGE), 0.0, 1.0);
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(
                    String.format(Locale.ROOT, "Дальность: %.2f м", combatRange)));
        }

        @Override
        protected void applyValue() {
            double raw = MIN_RANGE + this.value * (MAX_RANGE - MIN_RANGE);
            combatRange = Math.round(raw * 20.0) / 20.0;
            this.value = toNormalized(combatRange);
            updateMessage();
            saveConfig();
        }
    }

    private static final class BindScreen extends Screen {
        private Bind waitingFor;
        private final Map<Bind, Button> bindButtons = new EnumMap<>(Bind.class);

        private BindScreen() {
            super(Component.literal("Бинды"));
        }

        private static String airModeName() {
            return airMode == AirMode.LOCK_HIT ? "LOCK_HIT (360°)" : airMode.name();
        }

        private static String triggerModeName() {
            return triggerMode.name();
        }

        private static String swapModeName() {
            return swapMode.name();
        }

        @Override
        protected void init() {
            bindButtons.clear();
            int panelWidth = 310;
            int rowHeight = 25;
            int panelHeight = 258 + Bind.values().length * rowHeight + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;

            addRenderableWidget(Button.builder(
                    Component.literal("Air Helper: " + (airHelperEnabled ? "ON" : "OFF")), button -> {
                        airHelperEnabled = !airHelperEnabled;
                        resetAirHelper();
                        saveConfig();
                        button.setMessage(Component.literal("Air Helper: " + (airHelperEnabled ? "ON" : "OFF")));
                    }).bounds(left + 12, top + 35, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Pearl Return: " + (pearlReturnSlot ? "ON" : "OFF")), button -> {
                        pearlReturnSlot = !pearlReturnSlot;
                        saveConfig();
                        button.setMessage(Component.literal("Pearl Return: " + (pearlReturnSlot ? "ON" : "OFF")));
                    }).bounds(left + 18 + (panelWidth - 30) / 2, top + 35, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF")), button -> {
                        triggerBotEnabled = !triggerBotEnabled;
                        resetTriggerBot();
                        saveConfig();
                        button.setMessage(Component.literal("TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF")));
                    }).bounds(left + 12, top + 60, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Smart Crits: " + (smartCritsEnabled ? "ON" : "OFF")), button -> {
                        smartCritsEnabled = !smartCritsEnabled;
                        smartCritsHitCounter = 0;
                        saveConfig();
                        button.setMessage(Component.literal("Smart Crits: " + (smartCritsEnabled ? "ON" : "OFF")));
                    }).bounds(left + 18 + (panelWidth - 30) / 2, top + 60, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Through Walls: " + (throughWallsEnabled ? "ON" : "OFF")), button -> {
                        throughWallsEnabled = !throughWallsEnabled;
                        saveConfig();
                        button.setMessage(Component.literal("Through Walls: " + (throughWallsEnabled ? "ON" : "OFF")));
                    }).bounds(left + 12, top + 85, panelWidth - 24, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Trigger Mode: " + triggerModeName()), button -> {
                        triggerMode = TriggerMode.values()[(triggerMode.ordinal() + 1) % TriggerMode.values().length];
                        resetTriggerBot();
                        saveConfig();
                        button.setMessage(Component.literal("Trigger Mode: " + triggerModeName()));
                    }).bounds(left + 12, top + 110, panelWidth - 24, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal(swapModeName()), button -> {
                        swapMode = SwapMode.values()[(swapMode.ordinal() + 1) % SwapMode.values().length];
                        saveConfig();
                        button.setMessage(Component.literal(swapModeName()));
                    }).bounds(left + 12, top + 135, panelWidth - 24, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Air Mode: " + airModeName()), button -> {
                        airMode = AirMode.values()[(airMode.ordinal() + 1) % AirMode.values().length];
                        smartCritsHitCounter = 0;
                        saveConfig();
                        button.setMessage(Component.literal("Air Mode: " + airModeName()));
                    }).bounds(left + 12, top + 160, panelWidth - 24, 20).build());

            addRenderableWidget(new RangeSlider(left + 12, top + 185, panelWidth - 24, 20));

            int y = top + 214;

            for (Bind bind : Bind.values()) {
                final Bind selected = bind;
                addRenderableWidget(Button.builder(
                        Component.literal(bind.description), button -> {
                            waitingFor = selected;
                            refreshButtons();
                        }).bounds(left + 12, y, 190, 21).build());
                Button keyButton = addRenderableWidget(Button.builder(
                        Component.literal(keyName(bind)), button -> {
                            waitingFor = selected;
                            refreshButtons();
                        }).bounds(left + 208, y, 90, 21).build());
                bindButtons.put(bind, keyButton);
                y += rowHeight;
            }

            addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                    .bounds(left + panelWidth - 102, top + panelHeight - 29, 90, 20).build());
            refreshButtons();
        }

        private void refreshButtons() {
            for (Bind bind : Bind.values()) {
                Button button = bindButtons.get(bind);
                if (button != null) {
                    button.setMessage(Component.literal(waitingFor == bind
                            ? "Нажми клавишу…" : keyName(bind)));
                }
            }
        }

        private String keyName(Bind bind) {
            return bind.mapping != null ? bind.mapping.getTranslatedKeyMessage().getString() : "NONE";
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(graphics, mouseX, mouseY, partialTick);
            int panelWidth = 310;
            int panelHeight = 258 + Bind.values().length * 25 + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;
            graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xF0181818);
            graphics.fill(left, top, left + panelWidth, top + 2, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "KEYBINDS", this.width / 2, top + 12, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "PROFILES & MODES", this.width / 2, top + 25, 0xFFB8B8B8);
            graphics.drawCenteredString(this.font, waitingFor == null
                    ? "Нажми на клавишу справа, чтобы изменить бинт"
                    : "Нажми новую клавишу (ESC — отмена)", this.width / 2, top + panelHeight - 43, 0xFFB8B8B8);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (waitingFor != null) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    waitingFor = null;
                    refreshButtons();
                    return true;
                }
                waitingFor.mapping.setKey(InputConstants.getKey(event));
                KeyMapping.resetMapping();
                Minecraft.getInstance().options.save();
                waitingFor = null;
                refreshButtons();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_P || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                onClose();
                return true;
            }
            return super.keyPressed(event);
        }
    }
}package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class ExampleMod implements ClientModInitializer {
    private enum Bind {
        PANIC("Panic hide / restore", GLFW.GLFW_KEY_PAGE_UP),
        AIR_HELPER("Air Helper toggle", GLFW.GLFW_KEY_H),
        TRIGGER_BOT("TriggerBot toggle", GLFW.GLFW_KEY_V),
        AUTO_SWAP("AutoSwap", GLFW.GLFW_KEY_R),
        PEARL("Pearl from inventory", GLFW.GLFW_KEY_GRAVE_ACCENT),
        TRAP("FunTime: Trap", GLFW.GLFW_KEY_Z),
        DESOR("FunTime: Disorient", GLFW.GLFW_KEY_X),
        PLAST("FunTime: Charka (Berestya)", GLFW.GLFW_KEY_C),
        EXTRA("FunTime: Extra item", GLFW.GLFW_KEY_B);

        final String description;
        final int defaultKey;
        KeyMapping mapping;
        boolean wasDown;

        Bind(String description, int defaultKey) {
            this.description = description;
            this.defaultKey = defaultKey;
        }
    }

    private enum SwapMode { TALISMAN_TO_SPHERE, TALISMAN_TO_TALISMAN, SPHERE_TO_SPHERE }

    private enum AirMode { MATRIX, SNAP, MATRIX_SNAP, LOCK_HIT }

    private enum TriggerMode { CRITS_ONLY, SMART_CRITS, ANY_READY }

    private static final Map<Bind, KeyMapping> KEYS = new EnumMap<>(Bind.class);
    private static KeyMapping menuKey;
    private static KeyMapping menuKeyAlt;
    private static SwapMode swapMode = SwapMode.TALISMAN_TO_SPHERE;
    private static AirMode airMode = AirMode.MATRIX;
    private static TriggerMode triggerMode = TriggerMode.CRITS_ONLY;
    private static boolean airHelperEnabled;
    private static boolean triggerBotEnabled;
    private static boolean smartCritsEnabled = true;
    private static boolean throughWallsEnabled;
    private static boolean panicHidden;
    private static boolean savedAirHelper;
    private static boolean savedTriggerBot;
    private static int airCooldown;
    private static int triggerCooldown;
    private static int sprintBlockTicks;
    private static int actionPauseTicks;
    private static int rotAttackDelayTicks;
    private static int smartCritsHitCounter;
    private static final int SMART_CRITS_BYPASS_COUNT = 3;
    private static boolean hitThisFall;
    private static boolean triggerHitThisFall;
    private static boolean pearlReturnSlot = true;

    private static final double MIN_RANGE = 2.40;
    private static final double MAX_RANGE = 4.50;
    private static double combatRange = 3.25;

    private static final float MAX_STEP_YAW = 12.0F;
    private static final float MAX_STEP_PITCH = 8.0F;

    @Override
    public void onInitializeClient() {
        loadConfig();

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.silenthud.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));
        menuKeyAlt = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.silenthud.open_menu_p", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_P, KeyMapping.Category.MISC));

        for (Bind bind : Bind.values()) {
            KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.silenthud." + bind.name().toLowerCase(Locale.ROOT),
                    InputConstants.Type.KEYSYM,
                    bind.defaultKey,
                    KeyMapping.Category.MISC));
            bind.mapping = key;
            KEYS.put(bind, key);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (actionPauseTicks > 0) actionPauseTicks--;
            if (rotAttackDelayTicks > 0) rotAttackDelayTicks--;

            if (sprintBlockTicks > 0) {
                sprintBlockTicks--;
                if (client.player != null) {
                    client.player.setSprinting(false);
                }
            }

            boolean openMenu = (menuKey != null && menuKey.consumeClick())
                    || (menuKeyAlt != null && menuKeyAlt.consumeClick());
            if (openMenu && client.screen == null) {
                client.setScreen(new BindScreen());
            }
            if (client.screen instanceof BindScreen) return;

            if (pressed(client, Bind.PANIC)) {
                panicHidden = !panicHidden;
                if (panicHidden) {
                    savedAirHelper = airHelperEnabled;
                    savedTriggerBot = triggerBotEnabled;
                    airHelperEnabled = false;
                    triggerBotEnabled = false;
                    resetAirHelper();
                    resetTriggerBot();
                    action(client, "Мод скрыт (PgUp — вернуть)");
                } else {
                    airHelperEnabled = savedAirHelper;
                    triggerBotEnabled = savedTriggerBot;
                    action(client, "Мод восстановлен");
                }
            }
            if (panicHidden) return;

            if (pressed(client, Bind.AIR_HELPER)) {
                airHelperEnabled = !airHelperEnabled;
                resetAirHelper();
                saveConfig();
                action(client, "Air Helper: " + (airHelperEnabled ? "ON" : "OFF") + " [" + BindScreen.airModeName() + "]");
            }
            if (pressed(client, Bind.TRIGGER_BOT)) {
                triggerBotEnabled = !triggerBotEnabled;
                resetTriggerBot();
                saveConfig();
                action(client, "TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF") + " [" + BindScreen.triggerModeName() + "]");
            }
            if (pressed(client, Bind.AUTO_SWAP)) {
                actionPauseTicks = 4;
                autoSwap(client);
            }
            if (pressed(client, Bind.PEARL)) {
                actionPauseTicks = 5;
                usePearlFromInventory(client);
            }
            if (pressed(client, Bind.TRAP)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "трап", "trap", "огнебор");
            }
            if (pressed(client, Bind.DESOR)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "дез", "дезориент", "disorient");
            }
            if (pressed(client, Bind.PLAST)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "берест", "чарк", "berest", "charka");
            }
            if (pressed(client, Bind.EXTRA)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "аура", "пыль", "стан", "взрыв");
            }

            if (client.player == null || client.level == null) {
                resetAirHelper();
                resetTriggerBot();
                return;
            }

            boolean lockFeedsTrigger = airHelperEnabled && airMode == AirMode.LOCK_HIT;

            if (airHelperEnabled) {
                tickAirHelper(client, client.player, lockFeedsTrigger);
            } else {
                resetAirHelper();
            }

            if (triggerBotEnabled || lockFeedsTrigger) {
                tickTriggerBot(client, client.player);
            } else {
                resetTriggerBot();
            }
        });
    }

    private static boolean pressed(Minecraft client, Bind bind) {
        KeyMapping key = bind.mapping;
        boolean down = key != null && key.isDown();
        boolean result = down && !bind.wasDown;
        bind.wasDown = down;
        if (key != null) while (key.consumeClick()) { /* clear queued presses */ }
        return result;
    }

    private static void action(Minecraft client, String message) {
        if (client.player != null) client.player.displayClientMessage(Component.literal(message), true);
    }

    private static void resetAirHelper() {
        airCooldown = 0;
        sprintBlockTicks = 0;
        actionPauseTicks = 0;
        rotAttackDelayTicks = 0;
        smartCritsHitCounter = 0;
        hitThisFall = false;
    }

    private static void resetTriggerBot() {
        triggerCooldown = 0;
        triggerHitThisFall = false;
    }

    private static void blockSprintAfterHit(Minecraft client, Player player, int ticks) {
        sprintBlockTicks = Math.max(sprintBlockTicks, ticks);
        player.setSprinting(false);
        if (client.options != null && client.options.keySprint != null && client.options.keySprint.isDown()) {
            client.options.keySprint.setDown(false);
        }
    }

    private static void tickTriggerBot(Minecraft client, Player player) {
        if (triggerCooldown > 0) triggerCooldown--;
        if (player.onGround()) {
            triggerHitThisFall = false;
            smartCritsHitCounter = 0;
        }
        if (client.gameMode == null || client.screen != null || actionPauseTicks > 0) return;

        boolean isLockHit = airHelperEnabled && airMode == AirMode.LOCK_HIT;
        boolean requireLos = !(isLockHit || throughWallsEnabled);
        LivingEntity target = findNearestTarget(client, player, combatRange, requireLos);
        if (target == null) return;

        if (triggerCooldown > 0 || player.swingTime > 0) return;

        float strength = player.getAttackStrengthScale(0.5F);
        boolean readyToHit;
        if (isLockHit) {
            boolean smartCritsActive = smartCritsEnabled && smartCritsHitCounter >= SMART_CRITS_BYPASS_COUNT;
            if (smartCritsActive) {
                readyToHit = !player.onGround() && strength >= 0.88F && canCritStrike(player);
            } else {
                readyToHit = strength >= 0.85F;
            }
        } else {
            readyToHit = switch (triggerMode) {
                case CRITS_ONLY -> !player.onGround() && !triggerHitThisFall
                        && strength >= 0.92F
                        && canCritStrike(player);
                case SMART_CRITS -> !player.onGround() && !triggerHitThisFall
                        && strength >= 0.88F
                        && canCritStrike(player);
                case ANY_READY -> strength >= 0.94F;
            };
        }
        if (!readyToHit) return;

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        blockSprintAfterHit(client, player, isLockHit ? 3 : 7);
        triggerHitThisFall = true;
        hitThisFall = true;
        if (isLockHit && smartCritsEnabled) {
            smartCritsHitCounter++;
        }
        triggerCooldown = isLockHit
                ? Math.max(4, weaponCooldown(player.getMainHandItem()) - 3)
                : weaponCooldown(player.getMainHandItem());
    }

    private static void tickAirHelper(Minecraft client, Player player, boolean aimOnlyForTrigger) {
        if (airCooldown > 0) airCooldown--;
        if (player.onGround()) hitThisFall = false;
        if (client.level == null || client.gameMode == null || client.screen != null) return;
        if (actionPauseTicks > 0) return;

        boolean requireLos = !(aimOnlyForTrigger || throughWallsEnabled);
        LivingEntity target = findNearestTarget(client, player, combatRange, requireLos);
        if (target == null) return;

        AABB box = target.getBoundingBox();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vec3 aimPoint = new Vec3(
                (box.minX + box.maxX) * 0.5 + rng.nextDouble(-0.05, 0.05),
                Mth.lerp(rng.nextDouble(0.48, 0.66), box.minY, box.maxY),
                (box.minZ + box.maxZ) * 0.5 + rng.nextDouble(-0.05, 0.05)
        );

        if (aimOnlyForTrigger) {
            gentleAssist(player, aimPoint, 0.85F, true);
            return;
        }

        float strength = player.getAttackStrengthScale(0.5F);
        if (player.onGround() || hitThisFall || airCooldown > 0 || player.swingTime > 0
                || strength < 0.92F || !canCritStrike(player)) return;

        if (airMode == AirMode.MATRIX_SNAP) {
            if (gentleAssist(player, aimPoint, 0.22F, false)) {
                rotAttackDelayTicks = 1;
                return;
            }
        } else if (airMode == AirMode.SNAP) {
            if (gentleAssist(player, aimPoint, 0.35F, false)) {
                rotAttackDelayTicks = 1;
                return;
            }
        }

        if (rotAttackDelayTicks > 0) return;

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        blockSprintAfterHit(client, player, 8);
        hitThisFall = true;
        triggerHitThisFall = true;
        airCooldown = weaponCooldown(player.getMainHandItem());
    }

    private static LivingEntity findNearestTarget(Minecraft client, Player player, double range, boolean requireLineOfSight) {
        double rangeSq = range * range;
        return client.level.getEntitiesOfClass(
                        LivingEntity.class,
                        player.getBoundingBox().inflate(range),
                        entity -> entity.isAlive() && entity != player
                                && entity.distanceToSqr(player) <= rangeSq
                                && (!requireLineOfSight || player.hasLineOfSight(entity)))
                .stream()
                .min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player)))
                .orElse(null);
    }

    private static boolean gentleAssist(Player player, Vec3 targetPos, float factor, boolean full360) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = Mth.clamp((float) (-Math.toDegrees(Math.atan2(dy, Math.max(horiz, 1.0e-4)))), -80.0F, 80.0F);

        float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
        float pitchDiff = Mth.wrapDegrees(targetPitch - player.getXRot());

        if (Math.abs(yawDiff) < 1.2F && Math.abs(pitchDiff) < 1.2F) return false;

        if (full360) {
            player.setYRot(player.getYRot() + yawDiff * factor);
            player.setXRot(Mth.clamp(player.getXRot() + pitchDiff * factor, -85.0F, 85.0F));
            return true;
        }

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        float yawStep = Mth.clamp(yawDiff * factor, -MAX_STEP_YAW, MAX_STEP_YAW) + rng.nextFloat(-0.6F, 0.6F);
        float pitchStep = Mth.clamp(pitchDiff * factor, -MAX_STEP_PITCH, MAX_STEP_PITCH) + rng.nextFloat(-0.4F, 0.4F);

        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -85.0F, 85.0F));
        return true;
    }

    private static boolean canCritStrike(Player player) {
        return !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && !player.isPassenger() && !player.isFallFlying()
                && player.getDeltaMovement().y < -0.02 && player.fallDistance > 0.0F;
    }

    private static int weaponCooldown(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 5;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        if (id.contains("netherite_axe") || id.contains("diamond_axe")) return 13;
        if (id.endsWith("_axe")) return 15;
        if (id.endsWith("_sword")) return 8;
        if (id.contains("trident") || id.contains("spear")) return 11;
        if (id.endsWith("_pickaxe") || id.endsWith("_shovel")) return 12;
        return 7;
    }

    private static void autoSwap(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        ItemStack offhand = client.player.getOffhandItem();
        boolean wantSphere;
        boolean wantTalisman;

        switch (swapMode) {
            case TALISMAN_TO_SPHERE -> {
                if (isTalisman(offhand)) {
                    wantSphere = true;
                    wantTalisman = false;
                } else {
                    wantSphere = false;
                    wantTalisman = true;
                }
            }
            case TALISMAN_TO_TALISMAN -> {
                wantSphere = false;
                wantTalisman = true;
            }
            case SPHERE_TO_SPHERE -> {
                wantSphere = true;
                wantTalisman = false;
            }
            default -> { return; }
        }

        int target = findSlot(client, wantSphere, wantTalisman, offhand);
        if (target < 0) {
            action(client, wantSphere
                    ? "AutoSwap: сфера не найдена в инвентаре"
                    : "AutoSwap: талисман не найден в инвентаре");
            return;
        }

        int syncSlot = target < 9 ? target + 36 : target;
        client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                syncSlot, 40, ClickType.SWAP, client.player);
    }

    private static int findSlot(Minecraft client, boolean preferSphere, boolean preferTalisman, ItemStack exclude) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, exclude)) continue;
            if (preferSphere && isSphere(stack)) return i;
            if (preferTalisman && isTalisman(stack)) return i;
        }
        return -1;
    }

    private static boolean isTalisman(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("талисман") || name.contains("talisman") || name.contains("талик");
    }

    private static boolean isSphere(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("сфер") || name.contains("sphere") || name.contains("орб");
    }

    private static void usePearlFromInventory(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        int previous = client.player.getInventory().getSelectedSlot();
        for (int slot = 0; slot < 9; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
                client.player.getInventory().setSelectedSlot(slot);
                client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                if (pearlReturnSlot) client.player.getInventory().setSelectedSlot(previous);
                return;
            }
        }
        int inventorySlot = -1;
        for (int slot = 9; slot < 36; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
                inventorySlot = slot;
                break;
            }
        }
        if (inventorySlot < 0) {
            action(client, "Перл не найден в инвентаре");
            return;
        }
        int container = client.player.inventoryMenu.containerId;
        client.gameMode.handleInventoryMouseClick(container, inventorySlot, previous, ClickType.SWAP, client.player);
        client.player.getInventory().setSelectedSlot(previous);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
        if (pearlReturnSlot) {
            client.gameMode.handleInventoryMouseClick(container, inventorySlot, previous, ClickType.SWAP, client.player);
            client.player.getInventory().setSelectedSlot(previous);
        }
    }

    private static void useFunTimeItem(Minecraft client, String... keywords) {
        if (client.player == null || client.gameMode == null) return;
        int found = -1;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            for (String keyword : keywords) {
                if (name.contains(keyword.toLowerCase(Locale.ROOT))) {
                    found = slot;
                    break;
                }
            }
            if (found >= 0) break;
        }
        if (found < 0) {
            action(client, "Предмет FunTime не найден в хотбаре");
            return;
        }
        client.player.getInventory().setSelectedSlot(found);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("silenthud.json");
    }

    private static void loadConfig() {
        try {
            Path path = configPath();
            if (!Files.exists(path)) return;
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            swapMode = parseEnum(raw, "swapMode", SwapMode.class, swapMode);
            airMode = parseEnum(raw, "airMode", AirMode.class, airMode);
            triggerMode = parseEnum(raw, "triggerMode", TriggerMode.class, triggerMode);
            airHelperEnabled = parseBool(raw, "airHelperEnabled", airHelperEnabled);
            triggerBotEnabled = parseBool(raw, "triggerBotEnabled", triggerBotEnabled);
            smartCritsEnabled = parseBool(raw, "smartCritsEnabled", smartCritsEnabled);
            throughWallsEnabled = parseBool(raw, "throughWallsEnabled", throughWallsEnabled);
            pearlReturnSlot = parseBool(raw, "pearlReturnSlot", pearlReturnSlot);
            combatRange = Mth.clamp(parseDouble(raw, "combatRange", combatRange), MIN_RANGE, MAX_RANGE);
        } catch (Exception ignored) {
        }
    }

    private static void saveConfig() {
        try {
            Path path = configPath();
            Files.createDirectories(path.getParent());
            String json = "{\n"
                    + "  \"swapMode\": \"" + swapMode.name() + "\",\n"
                    + "  \"airMode\": \"" + airMode.name() + "\",\n"
                    + "  \"triggerMode\": \"" + triggerMode.name() + "\",\n"
                    + "  \"airHelperEnabled\": " + airHelperEnabled + ",\n"
                    + "  \"triggerBotEnabled\": " + triggerBotEnabled + ",\n"
                    + "  \"smartCritsEnabled\": " + smartCritsEnabled + ",\n"
                    + "  \"throughWallsEnabled\": " + throughWallsEnabled + ",\n"
                    + "  \"pearlReturnSlot\": " + pearlReturnSlot + ",\n"
                    + "  \"combatRange\": " + String.format(Locale.ROOT, "%.2f", combatRange) + "\n"
                    + "}\n";
            Files.writeString(path, json, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static <E extends Enum<E>> E parseEnum(String json, String key, Class<E> type, E fallback) {
        String marker = "\"" + key + "\": \"";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int start = idx + marker.length();
        int end = json.indexOf('"', start);
        if (end < 0) return fallback;
        try {
            return Enum.valueOf(type, json.substring(start, end));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static boolean parseBool(String json, String key, boolean fallback) {
        String marker = "\"" + key + "\": ";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        String rest = json.substring(idx + marker.length()).trim();
        if (rest.startsWith("true")) return true;
        if (rest.startsWith("false")) return false;
        return fallback;
    }

    private static double parseDouble(String json, String key, double fallback) {
        String marker = "\"" + key + "\": ";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int start = idx + marker.length();
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '.' || json.charAt(end) == '-')) {
            end++;
        }
        try {
            return Double.parseDouble(json.substring(start, end));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static final class RangeSlider extends AbstractSliderButton {
        private RangeSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), toNormalized(combatRange));
            updateMessage();
        }

        private static double toNormalized(double value) {
            return Mth.clamp((value - MIN_RANGE) / (MAX_RANGE - MIN_RANGE), 0.0, 1.0);
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(
                    String.format(Locale.ROOT, "Дальность: %.2f м", combatRange)));
        }

        @Override
        protected void applyValue() {
            double raw = MIN_RANGE + this.value * (MAX_RANGE - MIN_RANGE);
            combatRange = Math.round(raw * 20.0) / 20.0;
            this.value = toNormalized(combatRange);
            updateMessage();
            saveConfig();
        }
    }

    private static final class BindScreen extends Screen {
        private Bind waitingFor;
        private final Map<Bind, Button> bindButtons = new EnumMap<>(Bind.class);

        private BindScreen() {
            super(Component.literal("Бинды"));
        }

        private static String airModeName() {
            return airMode == AirMode.LOCK_HIT ? "LOCK_HIT (360°)" : airMode.name();
        }

        private static String triggerModeName() {
            return triggerMode.name();
        }

        private static String swapModeName() {
            return swapMode.name();
        }

        @Override
        protected void init() {
            bindButtons.clear();
            int panelWidth = 310;
            int rowHeight = 25;
            int panelHeight = 258 + Bind.values().length * rowHeight + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;

            addRenderableWidget(Button.builder(
                    Component.literal("Air Helper: " + (airHelperEnabled ? "ON" : "OFF")), button -> {
                        airHelperEnabled = !airHelperEnabled;
                        resetAirHelper();
                        saveConfig();
                        button.setMessage(Component.literal("Air Helper: " + (airHelperEnabled ? "ON" : "OFF")));
                    }).bounds(left + 12, top + 35, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Pearl Return: " + (pearlReturnSlot ? "ON" : "OFF")), button -> {
                        pearlReturnSlot = !pearlReturnSlot;
                        saveConfig();
                        button.setMessage(Component.literal("Pearl Return: " + (pearlReturnSlot ? "ON" : "OFF")));
                    }).bounds(left + 18 + (panelWidth - 30) / 2, top + 35, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF")), button -> {
                        triggerBotEnabled = !triggerBotEnabled;
                        resetTriggerBot();
                        saveConfig();
                        button.setMessage(Component.literal("TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF")));
                    }).bounds(left + 12, top + 60, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Smart Crits: " + (smartCritsEnabled ? "ON" : "OFF")), button -> {
                        smartCritsEnabled = !smartCritsEnabled;
                        smartCritsHitCounter = 0;
                        saveConfig();
                        button.setMessage(Component.literal("Smart Crits: " + (smartCritsEnabled ? "ON" : "OFF")));
                    }).bounds(left + 18 + (panelWidth - 30) / 2, top + 60, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Through Walls: " + (throughWallsEnabled ? "ON" : "OFF")), button -> {
                        throughWallsEnabled = !throughWallsEnabled;
                        saveConfig();
                        button.setMessage(Component.literal("Through Walls: " + (throughWallsEnabled ? "ON" : "OFF")));
                    }).bounds(left + 12, top + 85, panelWidth - 24, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Trigger Mode: " + triggerModeName()), button -> {
                        triggerMode = TriggerMode.values()[(triggerMode.ordinal() + 1) % TriggerMode.values().length];
                        resetTriggerBot();
                        saveConfig();
                        button.setMessage(Component.literal("Trigger Mode: " + triggerModeName()));
                    }).bounds(left + 12, top + 110, panelWidth - 24, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal(swapModeName()), button -> {
                        swapMode = SwapMode.values()[(swapMode.ordinal() + 1) % SwapMode.values().length];
                        saveConfig();
                        button.setMessage(Component.literal(swapModeName()));
                    }).bounds(left + 12, top + 135, panelWidth - 24, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Air Mode: " + airModeName()), button -> {
                        airMode = AirMode.values()[(airMode.ordinal() + 1) % AirMode.values().length];
                        smartCritsHitCounter = 0;
                        saveConfig();
                        button.setMessage(Component.literal("Air Mode: " + airModeName()));
                    }).bounds(left + 12, top + 160, panelWidth - 24, 20).build());

            addRenderableWidget(new RangeSlider(left + 12, top + 185, panelWidth - 24, 20));

            int y = top + 214;

            for (Bind bind : Bind.values()) {
                final Bind selected = bind;
                addRenderableWidget(Button.builder(
                        Component.literal(bind.description), button -> {
                            waitingFor = selected;
                            refreshButtons();
                        }).bounds(left + 12, y, 190, 21).build());
                Button keyButton = addRenderableWidget(Button.builder(
                        Component.literal(keyName(bind)), button -> {
                            waitingFor = selected;
                            refreshButtons();
                        }).bounds(left + 208, y, 90, 21).build());
                bindButtons.put(bind, keyButton);
                y += rowHeight;
            }

            addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                    .bounds(left + panelWidth - 102, top + panelHeight - 29, 90, 20).build());
            refreshButtons();
        }

        private void refreshButtons() {
            for (Bind bind : Bind.values()) {
                Button button = bindButtons.get(bind);
                if (button != null) {
                    button.setMessage(Component.literal(waitingFor == bind
                            ? "Нажми клавишу…" : keyName(bind)));
                }
            }
        }

        private String keyName(Bind bind) {
            return bind.mapping != null ? bind.mapping.getTranslatedKeyMessage().getString() : "NONE";
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(graphics, mouseX, mouseY, partialTick);
            int panelWidth = 310;
            int panelHeight = 258 + Bind.values().length * 25 + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;
            graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xF0181818);
            graphics.fill(left, top, left + panelWidth, top + 2, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "KEYBINDS", this.width / 2, top + 12, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "PROFILES & MODES", this.width / 2, top + 25, 0xFFB8B8B8);
            graphics.drawCenteredString(this.font, waitingFor == null
                    ? "Нажми на клавишу справа, чтобы изменить бинт"
                    : "Нажми новую клавишу (ESC — отмена)", this.width / 2, top + panelHeight - 43, 0xFFB8B8B8);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (waitingFor != null) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    waitingFor = null;
                    refreshButtons();
                    return true;
                }
                waitingFor.mapping.setKey(InputConstants.getKey(event));
                KeyMapping.resetMapping();
                Minecraft.getInstance().options.save();
                waitingFor = null;
                refreshButtons();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_P || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                onClose();
                return true;
            }
            return super.keyPressed(event);
        }
    }
}package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class ExampleMod implements ClientModInitializer {
    private enum Bind {
        PANIC("Panic hide / restore", GLFW.GLFW_KEY_PAGE_UP),
        AIR_HELPER("Air Helper toggle", GLFW.GLFW_KEY_H),
        TRIGGER_BOT("TriggerBot toggle", GLFW.GLFW_KEY_V),
        AUTO_SWAP("AutoSwap", GLFW.GLFW_KEY_R),
        PEARL("Pearl from inventory", GLFW.GLFW_KEY_GRAVE_ACCENT),
        TRAP("FunTime: Trap", GLFW.GLFW_KEY_Z),
        DESOR("FunTime: Disorient", GLFW.GLFW_KEY_X),
        PLAST("FunTime: Charka (Berestya)", GLFW.GLFW_KEY_C),
        EXTRA("FunTime: Extra item", GLFW.GLFW_KEY_B);

        final String description;
        final int defaultKey;
        KeyMapping mapping;
        boolean wasDown;

        Bind(String description, int defaultKey) {
            this.description = description;
            this.defaultKey = defaultKey;
        }
    }

    private enum SwapMode { TALISMAN_TO_SPHERE, TALISMAN_TO_TALISMAN, SPHERE_TO_SPHERE }

    private enum AirMode { MATRIX, SNAP, MATRIX_SNAP, LOCK_HIT }

    private enum TriggerMode { CRITS_ONLY, SMART_CRITS, ANY_READY }

    private static final Map<Bind, KeyMapping> KEYS = new EnumMap<>(Bind.class);
    private static KeyMapping menuKey;
    private static KeyMapping menuKeyAlt;
    private static SwapMode swapMode = SwapMode.TALISMAN_TO_SPHERE;
    private static AirMode airMode = AirMode.MATRIX;
    private static TriggerMode triggerMode = TriggerMode.CRITS_ONLY;
    private static boolean airHelperEnabled;
    private static boolean triggerBotEnabled;
    private static boolean smartCritsEnabled = true;
    private static boolean panicHidden;
    private static boolean savedAirHelper;
    private static boolean savedTriggerBot;
    private static int airCooldown;
    private static int triggerCooldown;
    private static int sprintBlockTicks;
    private static int actionPauseTicks;
    private static int rotAttackDelayTicks;
    private static int smartCritsHitCounter;
    private static final int SMART_CRITS_BYPASS_COUNT = 3;
    private static boolean hitThisFall;
    private static boolean triggerHitThisFall;
    private static boolean pearlReturnSlot = true;

    private static final double MIN_RANGE = 2.40;
    private static final double MAX_RANGE = 4.50;
    private static double combatRange = 3.25;

    private static final float MAX_STEP_YAW = 12.0F;
    private static final float MAX_STEP_PITCH = 8.0F;

    @Override
    public void onInitializeClient() {
        loadConfig();

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.silenthud.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));
        menuKeyAlt = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.silenthud.open_menu_p", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_P, KeyMapping.Category.MISC));

        for (Bind bind : Bind.values()) {
            KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.silenthud." + bind.name().toLowerCase(Locale.ROOT),
                    InputConstants.Type.KEYSYM,
                    bind.defaultKey,
                    KeyMapping.Category.MISC));
            bind.mapping = key;
            KEYS.put(bind, key);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (actionPauseTicks > 0) actionPauseTicks--;
            if (rotAttackDelayTicks > 0) rotAttackDelayTicks--;

            if (sprintBlockTicks > 0) {
                sprintBlockTicks--;
                if (client.player != null) {
                    client.player.setSprinting(false);
                }
            }

            boolean openMenu = (menuKey != null && menuKey.consumeClick())
                    || (menuKeyAlt != null && menuKeyAlt.consumeClick());
            if (openMenu && client.screen == null) {
                client.setScreen(new BindScreen());
            }
            if (client.screen instanceof BindScreen) return;

            if (pressed(client, Bind.PANIC)) {
                panicHidden = !panicHidden;
                if (panicHidden) {
                    savedAirHelper = airHelperEnabled;
                    savedTriggerBot = triggerBotEnabled;
                    airHelperEnabled = false;
                    triggerBotEnabled = false;
                    resetAirHelper();
                    resetTriggerBot();
                    action(client, "Мод скрыт (PgUp — вернуть)");
                } else {
                    airHelperEnabled = savedAirHelper;
                    triggerBotEnabled = savedTriggerBot;
                    action(client, "Мод восстановлен");
                }
            }
            if (panicHidden) return;

            if (pressed(client, Bind.AIR_HELPER)) {
                airHelperEnabled = !airHelperEnabled;
                resetAirHelper();
                saveConfig();
                action(client, "Air Helper: " + (airHelperEnabled ? "ON" : "OFF") + " [" + BindScreen.airModeName() + "]");
            }
            if (pressed(client, Bind.TRIGGER_BOT)) {
                triggerBotEnabled = !triggerBotEnabled;
                resetTriggerBot();
                saveConfig();
                action(client, "TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF") + " [" + BindScreen.triggerModeName() + "]");
            }
            if (pressed(client, Bind.AUTO_SWAP)) {
                actionPauseTicks = 4;
                autoSwap(client);
            }
            if (pressed(client, Bind.PEARL)) {
                actionPauseTicks = 5;
                usePearlFromInventory(client);
            }
            if (pressed(client, Bind.TRAP)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "трап", "trap", "огнебор");
            }
            if (pressed(client, Bind.DESOR)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "дез", "дезориент", "disorient");
            }
            if (pressed(client, Bind.PLAST)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "берест", "чарк", "berest", "charka");
            }
            if (pressed(client, Bind.EXTRA)) {
                actionPauseTicks = 3;
                useFunTimeItem(client, "аура", "пыль", "стан", "взрыв");
            }

            if (client.player == null || client.level == null) {
                resetAirHelper();
                resetTriggerBot();
                return;
            }

            boolean lockFeedsTrigger = airHelperEnabled && airMode == AirMode.LOCK_HIT;

            if (airHelperEnabled) {
                tickAirHelper(client, client.player, lockFeedsTrigger);
            } else {
                resetAirHelper();
            }

            if (triggerBotEnabled || lockFeedsTrigger) {
                tickTriggerBot(client, client.player);
            } else {
                resetTriggerBot();
            }
        });
    }

    private static boolean pressed(Minecraft client, Bind bind) {
        KeyMapping key = bind.mapping;
        boolean down = key != null && key.isDown();
        boolean result = down && !bind.wasDown;
        bind.wasDown = down;
        if (key != null) while (key.consumeClick()) { /* clear queued presses */ }
        return result;
    }

    private static void action(Minecraft client, String message) {
        if (client.player != null) client.player.displayClientMessage(Component.literal(message), true);
    }

    private static void resetAirHelper() {
        airCooldown = 0;
        sprintBlockTicks = 0;
        actionPauseTicks = 0;
        rotAttackDelayTicks = 0;
        smartCritsHitCounter = 0;
        hitThisFall = false;
    }

    private static void resetTriggerBot() {
        triggerCooldown = 0;
        triggerHitThisFall = false;
    }

    private static void blockSprintAfterHit(Minecraft client, Player player, int ticks) {
        sprintBlockTicks = Math.max(sprintBlockTicks, ticks);
        player.setSprinting(false);
        if (client.options != null && client.options.keySprint != null && client.options.keySprint.isDown()) {
            client.options.keySprint.setDown(false);
        }
    }

    private static void tickTriggerBot(Minecraft client, Player player) {
        if (triggerCooldown > 0) triggerCooldown--;
        if (player.onGround()) {
            triggerHitThisFall = false;
            smartCritsHitCounter = 0;
        }
        if (client.gameMode == null || client.screen != null || actionPauseTicks > 0) return;

        boolean isLockHit = airHelperEnabled && airMode == AirMode.LOCK_HIT;
        LivingEntity target = findNearestTarget(client, player, combatRange, !isLockHit);
        if (target == null) return;

        if (triggerCooldown > 0 || player.swingTime > 0) return;

        float strength = player.getAttackStrengthScale(0.5F);
        boolean readyToHit;
        if (isLockHit) {
            boolean smartCritsActive = smartCritsEnabled && smartCritsHitCounter >= SMART_CRITS_BYPASS_COUNT;
            if (smartCritsActive) {
                readyToHit = !player.onGround() && strength >= 0.88F && canCritStrike(player);
            } else {
                readyToHit = strength >= 0.85F;
            }
        } else {
            readyToHit = switch (triggerMode) {
                case CRITS_ONLY -> !player.onGround() && !triggerHitThisFall
                        && strength >= 0.92F
                        && canCritStrike(player);
                case SMART_CRITS -> !player.onGround() && !triggerHitThisFall
                        && strength >= 0.88F
                        && canCritStrike(player);
                case ANY_READY -> strength >= 0.94F;
            };
        }
        if (!readyToHit) return;

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        blockSprintAfterHit(client, player, isLockHit ? 3 : 7);
        triggerHitThisFall = true;
        hitThisFall = true;
        if (isLockHit && smartCritsEnabled) {
            smartCritsHitCounter++;
        }
        triggerCooldown = isLockHit
                ? Math.max(4, weaponCooldown(player.getMainHandItem()) - 3)
                : weaponCooldown(player.getMainHandItem());
    }

    private static void tickAirHelper(Minecraft client, Player player, boolean aimOnlyForTrigger) {
        if (airCooldown > 0) airCooldown--;
        if (player.onGround()) hitThisFall = false;
        if (client.level == null || client.gameMode == null || client.screen != null) return;
        if (actionPauseTicks > 0) return;

        boolean requireLos = !aimOnlyForTrigger;
        LivingEntity target = findNearestTarget(client, player, combatRange, requireLos);
        if (target == null) return;

        AABB box = target.getBoundingBox();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vec3 aimPoint = new Vec3(
                (box.minX + box.maxX) * 0.5 + rng.nextDouble(-0.05, 0.05),
                Mth.lerp(rng.nextDouble(0.48, 0.66), box.minY, box.maxY),
                (box.minZ + box.maxZ) * 0.5 + rng.nextDouble(-0.05, 0.05)
        );

        if (aimOnlyForTrigger) {
            gentleAssist(player, aimPoint, 0.85F, true);
            return;
        }

        float strength = player.getAttackStrengthScale(0.5F);
        if (player.onGround() || hitThisFall || airCooldown > 0 || player.swingTime > 0
                || strength < 0.92F || !canCritStrike(player)) return;

        if (airMode == AirMode.MATRIX_SNAP) {
            if (gentleAssist(player, aimPoint, 0.22F, false)) {
                rotAttackDelayTicks = 1;
                return;
            }
        } else if (airMode == AirMode.SNAP) {
            if (gentleAssist(player, aimPoint, 0.35F, false)) {
                rotAttackDelayTicks = 1;
                return;
            }
        }

        if (rotAttackDelayTicks > 0) return;

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        blockSprintAfterHit(client, player, 8);
        hitThisFall = true;
        triggerHitThisFall = true;
        airCooldown = weaponCooldown(player.getMainHandItem());
    }

    private static LivingEntity findNearestTarget(Minecraft client, Player player, double range, boolean requireLineOfSight) {
        double rangeSq = range * range;
        return client.level.getEntitiesOfClass(
                        LivingEntity.class,
                        player.getBoundingBox().inflate(range),
                        entity -> entity.isAlive() && entity != player
                                && entity.distanceToSqr(player) <= rangeSq
                                && (!requireLineOfSight || player.hasLineOfSight(entity)))
                .stream()
                .min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player)))
                .orElse(null);
    }

    private static boolean gentleAssist(Player player, Vec3 targetPos, float factor, boolean full360) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = Mth.clamp((float) (-Math.toDegrees(Math.atan2(dy, Math.max(horiz, 1.0e-4)))), -80.0F, 80.0F);

        float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
        float pitchDiff = Mth.wrapDegrees(targetPitch - player.getXRot());

        if (Math.abs(yawDiff) < 1.2F && Math.abs(pitchDiff) < 1.2F) return false;

        if (full360) {
            player.setYRot(player.getYRot() + yawDiff * factor);
            player.setXRot(Mth.clamp(player.getXRot() + pitchDiff * factor, -85.0F, 85.0F));
            return true;
        }

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        float yawStep = Mth.clamp(yawDiff * factor, -MAX_STEP_YAW, MAX_STEP_YAW) + rng.nextFloat(-0.6F, 0.6F);
        float pitchStep = Mth.clamp(pitchDiff * factor, -MAX_STEP_PITCH, MAX_STEP_PITCH) + rng.nextFloat(-0.4F, 0.4F);

        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -85.0F, 85.0F));
        return true;
    }

    private static boolean canCritStrike(Player player) {
        return !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && !player.isPassenger() && !player.isFallFlying()
                && player.getDeltaMovement().y < -0.02 && player.fallDistance > 0.0F;
    }

    private static int weaponCooldown(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 5;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        if (id.contains("netherite_axe") || id.contains("diamond_axe")) return 13;
        if (id.endsWith("_axe")) return 15;
        if (id.endsWith("_sword")) return 8;
        if (id.contains("trident") || id.contains("spear")) return 11;
        if (id.endsWith("_pickaxe") || id.endsWith("_shovel")) return 12;
        return 7;
    }

    private static void autoSwap(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        ItemStack offhand = client.player.getOffhandItem();
        boolean wantSphere;
        boolean wantTalisman;

        switch (swapMode) {
            case TALISMAN_TO_SPHERE -> {
                if (isTalisman(offhand)) {
                    wantSphere = true;
                    wantTalisman = false;
                } else {
                    wantSphere = false;
                    wantTalisman = true;
                }
            }
            case TALISMAN_TO_TALISMAN -> {
                wantSphere = false;
                wantTalisman = true;
            }
            case SPHERE_TO_SPHERE -> {
                wantSphere = true;
                wantTalisman = false;
            }
            default -> { return; }
        }

        int target = findSlot(client, wantSphere, wantTalisman, offhand);
        if (target < 0) {
            action(client, wantSphere
                    ? "AutoSwap: сфера не найдена в инвентаре"
                    : "AutoSwap: талисман не найден в инвентаре");
            return;
        }

        int syncSlot = target < 9 ? target + 36 : target;
        client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                syncSlot, 40, ClickType.SWAP, client.player);
    }

    private static int findSlot(Minecraft client, boolean preferSphere, boolean preferTalisman, ItemStack exclude) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, exclude)) continue;
            if (preferSphere && isSphere(stack)) return i;
            if (preferTalisman && isTalisman(stack)) return i;
        }
        return -1;
    }

    private static boolean isTalisman(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("талисман") || name.contains("talisman") || name.contains("талик");
    }

    private static boolean isSphere(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("сфер") || name.contains("sphere") || name.contains("орб");
    }

    private static void usePearlFromInventory(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        int previous = client.player.getInventory().getSelectedSlot();
        for (int slot = 0; slot < 9; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
                client.player.getInventory().setSelectedSlot(slot);
                client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                if (pearlReturnSlot) client.player.getInventory().setSelectedSlot(previous);
                return;
            }
        }
        int inventorySlot = -1;
        for (int slot = 9; slot < 36; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
                inventorySlot = slot;
                break;
            }
        }
        if (inventorySlot < 0) {
            action(client, "Перл не найден в инвентаре");
            return;
        }
        int container = client.player.inventoryMenu.containerId;
        client.gameMode.handleInventoryMouseClick(container, inventorySlot, previous, ClickType.SWAP, client.player);
        client.player.getInventory().setSelectedSlot(previous);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
        if (pearlReturnSlot) {
            client.gameMode.handleInventoryMouseClick(container, inventorySlot, previous, ClickType.SWAP, client.player);
            client.player.getInventory().setSelectedSlot(previous);
        }
    }

    private static void useFunTimeItem(Minecraft client, String... keywords) {
        if (client.player == null || client.gameMode == null) return;
        int found = -1;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            for (String keyword : keywords) {
                if (name.contains(keyword.toLowerCase(Locale.ROOT))) {
                    found = slot;
                    break;
                }
            }
            if (found >= 0) break;
        }
        if (found < 0) {
            action(client, "Предмет FunTime не найден в хотбаре");
            return;
        }
        client.player.getInventory().setSelectedSlot(found);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("silenthud.json");
    }

    private static void loadConfig() {
        try {
            Path path = configPath();
            if (!Files.exists(path)) return;
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            swapMode = parseEnum(raw, "swapMode", SwapMode.class, swapMode);
            airMode = parseEnum(raw, "airMode", AirMode.class, airMode);
            triggerMode = parseEnum(raw, "triggerMode", TriggerMode.class, triggerMode);
            airHelperEnabled = parseBool(raw, "airHelperEnabled", airHelperEnabled);
            triggerBotEnabled = parseBool(raw, "triggerBotEnabled", triggerBotEnabled);
            smartCritsEnabled = parseBool(raw, "smartCritsEnabled", smartCritsEnabled);
            pearlReturnSlot = parseBool(raw, "pearlReturnSlot", pearlReturnSlot);
            combatRange = Mth.clamp(parseDouble(raw, "combatRange", combatRange), MIN_RANGE, MAX_RANGE);
        } catch (Exception ignored) {
        }
    }

    private static void saveConfig() {
        try {
            Path path = configPath();
            Files.createDirectories(path.getParent());
            String json = "{\n"
                    + "  \"swapMode\": \"" + swapMode.name() + "\",\n"
                    + "  \"airMode\": \"" + airMode.name() + "\",\n"
                    + "  \"triggerMode\": \"" + triggerMode.name() + "\",\n"
                    + "  \"airHelperEnabled\": " + airHelperEnabled + ",\n"
                    + "  \"triggerBotEnabled\": " + triggerBotEnabled + ",\n"
                    + "  \"smartCritsEnabled\": " + smartCritsEnabled + ",\n"
                    + "  \"pearlReturnSlot\": " + pearlReturnSlot + ",\n"
                    + "  \"combatRange\": " + String.format(Locale.ROOT, "%.2f", combatRange) + "\n"
                    + "}\n";
            Files.writeString(path, json, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static <E extends Enum<E>> E parseEnum(String json, String key, Class<E> type, E fallback) {
        String marker = "\"" + key + "\": \"";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int start = idx + marker.length();
        int end = json.indexOf('"', start);
        if (end < 0) return fallback;
        try {
            return Enum.valueOf(type, json.substring(start, end));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static boolean parseBool(String json, String key, boolean fallback) {
        String marker = "\"" + key + "\": ";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        String rest = json.substring(idx + marker.length()).trim();
        if (rest.startsWith("true")) return true;
        if (rest.startsWith("false")) return false;
        return fallback;
    }

    private static double parseDouble(String json, String key, double fallback) {
        String marker = "\"" + key + "\": ";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int start = idx + marker.length();
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '.' || json.charAt(end) == '-')) {
            end++;
        }
        try {
            return Double.parseDouble(json.substring(start, end));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static final class RangeSlider extends AbstractSliderButton {
        private RangeSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), toNormalized(combatRange));
            updateMessage();
        }

        private static double toNormalized(double value) {
            return Mth.clamp((value - MIN_RANGE) / (MAX_RANGE - MIN_RANGE), 0.0, 1.0);
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(
                    String.format(Locale.ROOT, "Дальность: %.2f м", combatRange)));
        }

        @Override
        protected void applyValue() {
            double raw = MIN_RANGE + this.value * (MAX_RANGE - MIN_RANGE);
            combatRange = Math.round(raw * 20.0) / 20.0;
            this.value = toNormalized(combatRange);
            updateMessage();
            saveConfig();
        }
    }

    private static final class BindScreen extends Screen {
        private Bind waitingFor;
        private final Map<Bind, Button> bindButtons = new EnumMap<>(Bind.class);

        private BindScreen() {
            super(Component.literal("Бинды"));
        }

        private static String airModeName() {
            return airMode == AirMode.LOCK_HIT ? "LOCK_HIT (360°)" : airMode.name();
        }

        private static String triggerModeName() {
            return triggerMode.name();
        }

        private static String swapModeName() {
            return swapMode.name();
        }

        @Override
        protected void init() {
            bindButtons.clear();
            int panelWidth = 310;
            int rowHeight = 25;
            int panelHeight = 233 + Bind.values().length * rowHeight + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;

            addRenderableWidget(Button.builder(
                    Component.literal("Air Helper: " + (airHelperEnabled ? "ON" : "OFF")), button -> {
                        airHelperEnabled = !airHelperEnabled;
                        resetAirHelper();
                        saveConfig();
                        button.setMessage(Component.literal("Air Helper: " + (airHelperEnabled ? "ON" : "OFF")));
                    }).bounds(left + 12, top + 35, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Pearl Return: " + (pearlReturnSlot ? "ON" : "OFF")), button -> {
                        pearlReturnSlot = !pearlReturnSlot;
                        saveConfig();
                        button.setMessage(Component.literal("Pearl Return: " + (pearlReturnSlot ? "ON" : "OFF")));
                    }).bounds(left + 18 + (panelWidth - 30) / 2, top + 35, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF")), button -> {
                        triggerBotEnabled = !triggerBotEnabled;
                        resetTriggerBot();
                        saveConfig();
                        button.setMessage(Component.literal("TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF")));
                    }).bounds(left + 12, top + 60, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Smart Crits: " + (smartCritsEnabled ? "ON" : "OFF")), button -> {
                        smartCritsEnabled = !smartCritsEnabled;
                        smartCritsHitCounter = 0;
                        saveConfig();
                        button.setMessage(Component.literal("Smart Crits: " + (smartCritsEnabled ? "ON" : "OFF")));
                    }).bounds(left + 18 + (panelWidth - 30) / 2, top + 60, (panelWidth - 30) / 2, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Trigger Mode: " + triggerModeName()), button -> {
                        triggerMode = TriggerMode.values()[(triggerMode.ordinal() + 1) % TriggerMode.values().length];
                        resetTriggerBot();
                        saveConfig();
                        button.setMessage(Component.literal("Trigger Mode: " + triggerModeName()));
                    }).bounds(left + 12, top + 85, panelWidth - 24, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal(swapModeName()), button -> {
                        swapMode = SwapMode.values()[(swapMode.ordinal() + 1) % SwapMode.values().length];
                        saveConfig();
                        button.setMessage(Component.literal(swapModeName()));
                    }).bounds(left + 12, top + 110, panelWidth - 24, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Air Mode: " + airModeName()), button -> {
                        airMode = AirMode.values()[(airMode.ordinal() + 1) % AirMode.values().length];
                        smartCritsHitCounter = 0;
                        saveConfig();
                        button.setMessage(Component.literal("Air Mode: " + airModeName()));
                    }).bounds(left + 12, top + 135, panelWidth - 24, 20).build());

            addRenderableWidget(new RangeSlider(left + 12, top + 160, panelWidth - 24, 20));

            int y = top + 189;

            for (Bind bind : Bind.values()) {
                final Bind selected = bind;
                addRenderableWidget(Button.builder(
                        Component.literal(bind.description), button -> {
                            waitingFor = selected;
                            refreshButtons();
                        }).bounds(left + 12, y, 190, 21).build());
                Button keyButton = addRenderableWidget(Button.builder(
                        Component.literal(keyName(bind)), button -> {
                            waitingFor = selected;
                            refreshButtons();
                        }).bounds(left + 208, y, 90, 21).build());
                bindButtons.put(bind, keyButton);
                y += rowHeight;
            }

            addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                    .bounds(left + panelWidth - 102, top + panelHeight - 29, 90, 20).build());
            refreshButtons();
        }

        private void refreshButtons() {
            for (Bind bind : Bind.values()) {
                Button button = bindButtons.get(bind);
                if (button != null) {
                    button.setMessage(Component.literal(waitingFor == bind
                            ? "Нажми клавишу…" : keyName(bind)));
                }
            }
        }

        private String keyName(Bind bind) {
            return bind.mapping != null ? bind.mapping.getTranslatedKeyMessage().getString() : "NONE";
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(graphics, mouseX, mouseY, partialTick);
            int panelWidth = 310;
            int panelHeight = 233 + Bind.values().length * 25 + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;
            graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xF0181818);
            graphics.fill(left, top, left + panelWidth, top + 2, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "KEYBINDS", this.width / 2, top + 12, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "PROFILES & MODES", this.width / 2, top + 25, 0xFFB8B8B8);
            graphics.drawCenteredString(this.font, waitingFor == null
                    ? "Нажми на клавишу справа, чтобы изменить бинт"
                    : "Нажми новую клавишу (ESC — отмена)", this.width / 2, top + panelHeight - 43, 0xFFB8B8B8);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (waitingFor != null) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    waitingFor = null;
                    refreshButtons();
                    return true;
                }
                waitingFor.mapping.setKey(InputConstants.getKey(event));
                KeyMapping.resetMapping();
                Minecraft.getInstance().options.save();
                waitingFor = null;
                refreshButtons();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_P || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                onClose();
                return true;
            }
            return super.keyPressed(event);
        }
    }
}
