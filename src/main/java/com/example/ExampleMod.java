package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class ExampleMod implements ClientModInitializer {
    private enum Category {
        COMBAT("Combat"),
        MOVEMENT("Movement"),
        PLAYER("Player"),
        RENDER("Render"),
        MISC("Misc");

        final String title;

        Category(String title) {
            this.title = title;
        }
    }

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
    private enum FovMode { ON_SCOPE, ALWAYS, DYNAMIC }

    private enum SettingKind { TOGGLE, SLIDER, CYCLE, BIND }

    private static final class ModuleSetting {
        final String label;
        final SettingKind kind;
        final java.util.function.Supplier<String> valueGetter;
        final java.util.function.Supplier<Double> sliderGetter;
        final java.util.function.DoubleConsumer sliderSetter;
        final Runnable onAction;
        final Bind bind;

        static ModuleSetting toggle(String label, java.util.function.BooleanSupplier getter, Runnable toggleFn) {
            return new ModuleSetting(label, SettingKind.TOGGLE,
                    () -> getter.getAsBoolean() ? "ON" : "OFF", null, null, toggleFn, null);
        }

        static ModuleSetting cycle(String label, java.util.function.Supplier<String> getter, Runnable nextFn) {
            return new ModuleSetting(label, SettingKind.CYCLE, getter, null, null, nextFn, null);
        }

        static ModuleSetting slider(String label, java.util.function.Supplier<String> textGetter,
                                    java.util.function.Supplier<Double> normGetter,
                                    java.util.function.DoubleConsumer normSetter) {
            return new ModuleSetting(label, SettingKind.SLIDER, textGetter, normGetter, normSetter, null, null);
        }

        static ModuleSetting bind(Bind bind) {
            return new ModuleSetting("Keybind", SettingKind.BIND,
                    () -> bind.mapping != null ? bind.mapping.getTranslatedKeyMessage().getString() : "NONE",
                    null, null, null, bind);
        }

        private ModuleSetting(String label, SettingKind kind,
                              java.util.function.Supplier<String> valueGetter,
                              java.util.function.Supplier<Double> sliderGetter,
                              java.util.function.DoubleConsumer sliderSetter,
                              Runnable onAction, Bind bind) {
            this.label = label;
            this.kind = kind;
            this.valueGetter = valueGetter;
            this.sliderGetter = sliderGetter;
            this.sliderSetter = sliderSetter;
            this.onAction = onAction;
            this.bind = bind;
        }
    }

    private static final class ModuleEntry {
        final String name;
        final Category category;
        final String description;
        final java.util.function.BooleanSupplier enabledGetter;
        final java.util.function.Consumer<Boolean> enabledSetter;
        final List<ModuleSetting> settings;
        boolean expanded;

        ModuleEntry(String name, Category category, String description,
                    java.util.function.BooleanSupplier enabledGetter,
                    java.util.function.Consumer<Boolean> enabledSetter,
                    List<ModuleSetting> settings) {
            this.name = name;
            this.category = category;
            this.description = description;
            this.enabledGetter = enabledGetter;
            this.enabledSetter = enabledSetter;
            this.settings = settings;
        }
    }

    private static final Map<Bind, KeyMapping> KEYS = new EnumMap<>(Bind.class);
    private static final List<ModuleEntry> MODULES = new ArrayList<>();

    private static KeyMapping menuKey;
    private static KeyMapping menuKeyAlt;

    // Combat
    private static boolean airHelperEnabled;
    private static boolean triggerBotEnabled;
    private static boolean autoSwapEnabled = true;
    private static boolean swapOnHotbar = true;
    private static boolean autoTotemEnabled;
    private static boolean autoWeaponEnabled;
    private static boolean fakeRotationsEnabled;
    private static boolean hitBoxesEnabled;
    private static boolean killAuraEnabled;
    private static boolean packetCriticalsEnabled = true;
    private static boolean smartCritsEnabled = true;
    private static boolean throughWallsEnabled;

    // Movement
    private static boolean antiVoidEnabled;
    private static boolean autoJumpEnabled;
    private static boolean autoSprintEnabled;
    private static boolean edgeJumpEnabled;
    private static boolean eagleEnabled;
    private static boolean elytraBoosterEnabled;
    private static boolean elytraTargetEnabled;
    private static boolean flightEnabled;
    private static boolean followEnabled;
    private static boolean freeCameraEnabled;

    // Player
    private static boolean autoRespawnEnabled;
    private static boolean autoToolEnabled;
    private static boolean switchBackEnabled = true;
    private static double switchDelay = 1.9;
    private static boolean clickPearlEnabled = true;
    private static boolean pearlReturnSlot = true;
    private static boolean effectsRemoverEnabled;
    private static boolean fastBreakEnabled;
    private static boolean fastExperienceEnabled;
    private static boolean fastUseEnabled;

    // Render
    private static boolean aspectRatioEnabled;
    private static boolean blockEspEnabled;
    private static boolean chinaHatEnabled;
    private static boolean crosshairEnabled = true;
    private static boolean dynamicCrosshair = true;
    private static double crosshairSize = 1.0;
    private static double crosshairGap = 0.5;
    private static boolean customFovEnabled;
    private static boolean applyOnSpeed = true;
    private static FovMode fovMode = FovMode.ON_SCOPE;

    // Misc
    private static boolean autoSetupEnabled;
    private static boolean chestStealerEnabled;
    private static boolean chatMacrosEnabled;
    private static boolean showPrefix = true;
    private static boolean showSuffix;
    private static boolean cleanerExpEnabled;
    private static boolean disablerEnabled;
    private static boolean disablerBypass;
    private static double disablerThreshold = 2.9;

    // Modes & state
    private static SwapMode swapMode = SwapMode.TALISMAN_TO_SPHERE;
    private static AirMode airMode = AirMode.MATRIX;
    private static TriggerMode triggerMode = TriggerMode.CRITS_ONLY;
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

    // Toast
    private static String toastMessage = "";
    private static boolean toastPositive = true;
    private static int toastTicks;
    private static final int TOAST_MAX_TICKS = 45;

    // Combat range
    private static final double MIN_RANGE = 2.40;
    private static final double MAX_RANGE = 4.50;
    private static double combatRange = 3.25;

    private static final float MAX_STEP_YAW = 12.0F;
    private static final float MAX_STEP_PITCH = 8.0F;

    @Override
    public void onInitializeClient() {
        initModules();
        loadConfig();

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.nofire.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));
        menuKeyAlt = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.nofire.open_menu_p", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_P, KeyMapping.Category.MISC));

        for (Bind bind : Bind.values()) {
            KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.nofire." + bind.name().toLowerCase(Locale.ROOT),
                    InputConstants.Type.KEYSYM,
                    bind.defaultKey,
                    KeyMapping.Category.MISC));
            bind.mapping = key;
            KEYS.put(bind, key);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (toastTicks > 0) toastTicks--;
            if (actionPauseTicks > 0) actionPauseTicks--;
            if (rotAttackDelayTicks > 0) rotAttackDelayTicks--;

            if (sprintBlockTicks > 0) {
                sprintBlockTicks--;
                if (client.player != null) client.player.setSprinting(false);
            }

            boolean openMenu = (menuKey != null && menuKey.consumeClick())
                    || (menuKeyAlt != null && menuKeyAlt.consumeClick());
            if (openMenu && client.screen == null) {
                client.setScreen(new ClickGuiScreen());
            }
            if (client.screen instanceof ClickGuiScreen) return;

            if (pressed(client, Bind.PANIC)) {
                panicHidden = !panicHidden;
                if (panicHidden) {
                    savedAirHelper = airHelperEnabled;
                    savedTriggerBot = triggerBotEnabled;
                    airHelperEnabled = false;
                    triggerBotEnabled = false;
                    killAuraEnabled = false;
                    resetAirHelper();
                    resetTriggerBot();
                    notifyToast(client, "NoFire скрыт (PgUp)", false);
                } else {
                    airHelperEnabled = savedAirHelper;
                    triggerBotEnabled = savedTriggerBot;
                    notifyToast(client, "NoFire восстановлен", true);
                }
            }
            if (panicHidden) return;

            if (pressed(client, Bind.AIR_HELPER)) {
                airHelperEnabled = !airHelperEnabled;
                resetAirHelper();
                saveConfig();
                notifyToast(client, "Air Helper: " + (airHelperEnabled ? "ON" : "OFF") + " [" + airModeName() + "]", airHelperEnabled);
            }
            if (pressed(client, Bind.TRIGGER_BOT)) {
                triggerBotEnabled = !triggerBotEnabled;
                resetTriggerBot();
                saveConfig();
                notifyToast(client, "TriggerBot: " + (triggerBotEnabled ? "ON" : "OFF") + " [" + triggerMode.name() + "]", triggerBotEnabled);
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

            Player player = client.player;

            if (autoRespawnEnabled && player.isDeadOrDying()) {
                if (player instanceof LocalPlayer localPlayer) {
                    localPlayer.respawn();
                } else if (client.getConnection() != null) {
                    client.getConnection().send(new ServerboundClientCommandPacket(
                            ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
                }
            }

            if (autoSprintEnabled && sprintBlockTicks <= 0 && !player.isShiftKeyDown()
                    && player.zza > 0.0F && !player.isSprinting()) {
                player.setSprinting(true);
            }

            if (eagleEnabled && player.onGround() && !player.isCrouching()) {
                BlockPos below = BlockPos.containing(player.getX(), player.getY() - 0.5, player.getZ());
                BlockState state = client.level.getBlockState(below);
                if (state.isAir()) {
                    player.setShiftKeyDown(true);
                }
            }

            if (fakeRotationsEnabled && (airHelperEnabled || triggerBotEnabled || killAuraEnabled)) {
                float jitter = (float) Math.sin(player.tickCount * 0.45) * 1.4F;
                player.setYRot(player.getYRot() + jitter);
            }

            boolean lockFeedsTrigger = (airHelperEnabled && airMode == AirMode.LOCK_HIT) || killAuraEnabled;

            if (airHelperEnabled || killAuraEnabled) {
                tickAirHelper(client, player, lockFeedsTrigger);
            } else {
                resetAirHelper();
            }

            if (triggerBotEnabled || lockFeedsTrigger) {
                tickTriggerBot(client, player, lockFeedsTrigger);
            } else {
                resetTriggerBot();
            }
        });
    }

    private static void initModules() {
        MODULES.clear();

        // Combat
        MODULES.add(new ModuleEntry("Air Helper", Category.COMBAT,
                "Assists air criticals and rotation modes.",
                () -> airHelperEnabled, v -> { airHelperEnabled = v; resetAirHelper(); saveConfig(); },
                List.of(
                        ModuleSetting.cycle("Air Mode", ExampleMod::airModeName, () -> {
                            airMode = AirMode.values()[(airMode.ordinal() + 1) % AirMode.values().length];
                            smartCritsHitCounter = 0;
                            saveConfig();
                        }),
                        ModuleSetting.toggle("Through Walls", () -> throughWallsEnabled, () -> {
                            throughWallsEnabled = !throughWallsEnabled; saveConfig();
                        }),
                        ModuleSetting.slider("Range", () -> String.format(Locale.ROOT, "%.2f", combatRange),
                                () -> (combatRange - MIN_RANGE) / (MAX_RANGE - MIN_RANGE),
                                norm -> { combatRange = Math.round((MIN_RANGE + norm * (MAX_RANGE - MIN_RANGE)) * 20.0) / 20.0; saveConfig(); }),
                        ModuleSetting.bind(Bind.AIR_HELPER)
                )));

        MODULES.add(new ModuleEntry("TriggerBot", Category.COMBAT,
                "Attacks ready targets with crit timing.",
                () -> triggerBotEnabled, v -> { triggerBotEnabled = v; resetTriggerBot(); saveConfig(); },
                List.of(
                        ModuleSetting.cycle("Trigger Mode", () -> triggerMode.name(), () -> {
                            triggerMode = TriggerMode.values()[(triggerMode.ordinal() + 1) % TriggerMode.values().length];
                            resetTriggerBot(); saveConfig();
                        }),
                        ModuleSetting.toggle("Smart Crits", () -> smartCritsEnabled, () -> {
                            smartCritsEnabled = !smartCritsEnabled; smartCritsHitCounter = 0; saveConfig();
                        }),
                        ModuleSetting.bind(Bind.TRIGGER_BOT)
                )));

        MODULES.add(new ModuleEntry("AutoSwap", Category.COMBAT,
                "Swaps talisman and sphere in offhand.",
                () -> autoSwapEnabled, v -> { autoSwapEnabled = v; saveConfig(); },
                List.of(
                        ModuleSetting.toggle("Swap on Hotbar", () -> swapOnHotbar, () -> { swapOnHotbar = !swapOnHotbar; saveConfig(); }),
                        ModuleSetting.cycle("Mode", () -> swapMode.name(), () -> {
                            swapMode = SwapMode.values()[(swapMode.ordinal() + 1) % SwapMode.values().length]; saveConfig();
                        }),
                        ModuleSetting.bind(Bind.AUTO_SWAP)
                )));

        MODULES.add(new ModuleEntry("AutoTotem", Category.COMBAT,
                "Tracks totem availability for combat swaps.",
                () -> autoTotemEnabled, v -> { autoTotemEnabled = v; saveConfig(); }, List.of()));

        MODULES.add(new ModuleEntry("AutoWeapon", Category.COMBAT,
                "Selects best weapon in hotbar before attack.",
                () -> autoWeaponEnabled, v -> { autoWeaponEnabled = v; saveConfig(); }, List.of()));

        MODULES.add(new ModuleEntry("FakeRotations", Category.COMBAT,
                "Adds subtle yaw micro-motion during combat.",
                () -> fakeRotationsEnabled, v -> { fakeRotationsEnabled = v; saveConfig(); }, List.of()));

        MODULES.add(new ModuleEntry("HitBoxes", Category.COMBAT,
                "Expands entity hitboxes.",
                () -> hitBoxesEnabled, v -> { hitBoxesEnabled = v; saveConfig(); },
                List.of(ModuleSetting.slider("Range", () -> String.format(Locale.ROOT, "%.2f", combatRange),
                        () -> (combatRange - MIN_RANGE) / (MAX_RANGE - MIN_RANGE),
                        norm -> { combatRange = Math.round((MIN_RANGE + norm * (MAX_RANGE - MIN_RANGE)) * 20.0) / 20.0; saveConfig(); }))));

        MODULES.add(new ModuleEntry("KillAura", Category.COMBAT,
                "360 lock assist combined with TriggerBot.",
                () -> killAuraEnabled, v -> { killAuraEnabled = v; resetAirHelper(); resetTriggerBot(); saveConfig(); },
                List.of(
                        ModuleSetting.toggle("Through Walls", () -> throughWallsEnabled, () -> { throughWallsEnabled = !throughWallsEnabled; saveConfig(); }),
                        ModuleSetting.toggle("Smart Crits", () -> smartCritsEnabled, () -> { smartCritsEnabled = !smartCritsEnabled; saveConfig(); })
                )));

        MODULES.add(new ModuleEntry("PacketCriticals", Category.COMBAT,
                "Drops sprint state on hit for clean crits.",
                () -> packetCriticalsEnabled, v -> { packetCriticalsEnabled = v; saveConfig(); }, List.of()));

        // Movement
        MODULES.add(new ModuleEntry("AntiVoid", Category.MOVEMENT,
                "Prevents falling into void.",
                () -> antiVoidEnabled, v -> { antiVoidEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("AutoJump", Category.MOVEMENT,
                "Automatically jumps while moving.",
                () -> autoJumpEnabled, v -> { autoJumpEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("AutoSprint", Category.MOVEMENT,
                "Keeps sprinting when safe.",
                () -> autoSprintEnabled, v -> { autoSprintEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("EdgeJump", Category.MOVEMENT,
                "Jumps on block edges.",
                () -> edgeJumpEnabled, v -> { edgeJumpEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("Eagle", Category.MOVEMENT,
                "Auto-sneaks near block ledges.",
                () -> eagleEnabled, v -> { eagleEnabled = v; saveConfig(); },
                List.of(ModuleSetting.bind(Bind.TRAP))));
        MODULES.add(new ModuleEntry("ElytraBooster", Category.MOVEMENT,
                "Assists elytra launch momentum.",
                () -> elytraBoosterEnabled, v -> { elytraBoosterEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("ElytraTarget", Category.MOVEMENT,
                "Tracks target during elytra fights.",
                () -> elytraTargetEnabled, v -> { elytraTargetEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("Flight", Category.MOVEMENT,
                "Flight toggle profile.",
                () -> flightEnabled, v -> { flightEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("Follow", Category.MOVEMENT,
                "Follows target movement.",
                () -> followEnabled, v -> { followEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("FreeCamera", Category.MOVEMENT,
                "Free camera profile.",
                () -> freeCameraEnabled, v -> { freeCameraEnabled = v; saveConfig(); }, List.of()));

        // Player
        MODULES.add(new ModuleEntry("AutoRespawn", Category.PLAYER,
                "Respawns automatically after death.",
                () -> autoRespawnEnabled, v -> { autoRespawnEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("AutoTool", Category.PLAYER,
                "Switches to best tool for target.",
                () -> autoToolEnabled, v -> { autoToolEnabled = v; saveConfig(); },
                List.of(
                        ModuleSetting.toggle("Switch Back", () -> switchBackEnabled, () -> { switchBackEnabled = !switchBackEnabled; saveConfig(); }),
                        ModuleSetting.slider("Switch Delay", () -> String.format(Locale.ROOT, "%.1f", switchDelay),
                                () -> Mth.clamp(switchDelay / 5.0, 0.0, 1.0),
                                norm -> { switchDelay = Math.round(norm * 50.0) / 10.0; saveConfig(); })
                )));
        MODULES.add(new ModuleEntry("ClickPearl", Category.PLAYER,
                "Throws ender pearl from inventory.",
                () -> clickPearlEnabled, v -> { clickPearlEnabled = v; saveConfig(); },
                List.of(
                        ModuleSetting.toggle("Pearl Return", () -> pearlReturnSlot, () -> { pearlReturnSlot = !pearlReturnSlot; saveConfig(); }),
                        ModuleSetting.bind(Bind.PEARL)
                )));
        MODULES.add(new ModuleEntry("EffectsRemover", Category.PLAYER,
                "Client-side effect filter flag.",
                () -> effectsRemoverEnabled, v -> { effectsRemoverEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("FastBreak", Category.PLAYER,
                "Fast break profile.",
                () -> fastBreakEnabled, v -> { fastBreakEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("FastExperience", Category.PLAYER,
                "Fast XP profile.",
                () -> fastExperienceEnabled, v -> { fastExperienceEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("FastUse", Category.PLAYER,
                "Fast use profile.",
                () -> fastUseEnabled, v -> { fastUseEnabled = v; saveConfig(); }, List.of()));

        // Render
        MODULES.add(new ModuleEntry("AspectRatio", Category.RENDER,
                "Custom aspect ratio profile.",
                () -> aspectRatioEnabled, v -> { aspectRatioEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("BlockESP", Category.RENDER,
                "Highlights storage blocks.",
                () -> blockEspEnabled, v -> { blockEspEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("ChinaHat", Category.RENDER,
                "Renders hat overlay.",
                () -> chinaHatEnabled, v -> { chinaHatEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("Crosshair", Category.RENDER,
                "Custom crosshair settings.",
                () -> crosshairEnabled, v -> { crosshairEnabled = v; saveConfig(); },
                List.of(
                        ModuleSetting.toggle("Dynamic Crosshair", () -> dynamicCrosshair, () -> { dynamicCrosshair = !dynamicCrosshair; saveConfig(); }),
                        ModuleSetting.slider("Size", () -> String.format(Locale.ROOT, "%.1f", crosshairSize),
                                () -> Mth.clamp(crosshairSize / 3.0, 0.0, 1.0),
                                norm -> { crosshairSize = Math.round(norm * 30.0) / 10.0; saveConfig(); }),
                        ModuleSetting.slider("Gap", () -> String.format(Locale.ROOT, "%.1f", crosshairGap),
                                () -> Mth.clamp(crosshairGap / 3.0, 0.0, 1.0),
                                norm -> { crosshairGap = Math.round(norm * 30.0) / 10.0; saveConfig(); })
                )));
        MODULES.add(new ModuleEntry("CustomFOV", Category.RENDER,
                "Custom FOV behavior.",
                () -> customFovEnabled, v -> { customFovEnabled = v; saveConfig(); },
                List.of(
                        ModuleSetting.toggle("Apply on Speed", () -> applyOnSpeed, () -> { applyOnSpeed = !applyOnSpeed; saveConfig(); }),
                        ModuleSetting.cycle("FOV Mode", () -> fovMode.name(), () -> {
                            fovMode = FovMode.values()[(fovMode.ordinal() + 1) % FovMode.values().length]; saveConfig();
                        })
                )));

        // Misc
        MODULES.add(new ModuleEntry("AutoSetup", Category.MISC,
                "Quickly configures PvP presets.",
                () -> autoSetupEnabled, v -> { autoSetupEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("ChestStealer", Category.MISC,
                "Chest stealer profile.",
                () -> chestStealerEnabled, v -> { chestStealerEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("ChatMacros", Category.MISC,
                "Quick FunTime items & macros.",
                () -> chatMacrosEnabled, v -> { chatMacrosEnabled = v; saveConfig(); },
                List.of(
                        ModuleSetting.toggle("Show Prefix", () -> showPrefix, () -> { showPrefix = !showPrefix; saveConfig(); }),
                        ModuleSetting.toggle("Show Suffix", () -> showSuffix, () -> { showSuffix = !showSuffix; saveConfig(); }),
                        ModuleSetting.bind(Bind.DESOR),
                        ModuleSetting.bind(Bind.PLAST),
                        ModuleSetting.bind(Bind.EXTRA)
                )));
        MODULES.add(new ModuleEntry("CleanerEXP", Category.MISC,
                "Cleans leftover XP state.",
                () -> cleanerExpEnabled, v -> { cleanerExpEnabled = v; saveConfig(); }, List.of()));
        MODULES.add(new ModuleEntry("Disabler", Category.MISC,
                "Packet pacing threshold options.",
                () -> disablerEnabled, v -> { disablerEnabled = v; saveConfig(); },
                List.of(
                        ModuleSetting.toggle("Bypass", () -> disablerBypass, () -> { disablerBypass = !disablerBypass; saveConfig(); }),
                        ModuleSetting.slider("Threshold", () -> String.format(Locale.ROOT, "%.1f", disablerThreshold),
                                () -> Mth.clamp(disablerThreshold / 5.0, 0.0, 1.0),
                                norm -> { disablerThreshold = Math.round(norm * 50.0) / 10.0; saveConfig(); })
                )));
    }

    private static String airModeName() {
        return airMode == AirMode.LOCK_HIT ? "LOCK_HIT (360°)" : airMode.name();
    }

    private static boolean pressed(Minecraft client, Bind bind) {
        KeyMapping key = bind.mapping;
        boolean down = key != null && key.isDown();
        boolean result = down && !bind.wasDown;
        bind.wasDown = down;
        if (key != null) while (key.consumeClick()) { /* clear */ }
        return result;
    }

    private static void notifyToast(Minecraft client, String message, boolean positive) {
        toastMessage = message;
        toastPositive = positive;
        toastTicks = TOAST_MAX_TICKS;
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal(message), true);
            float pitch = positive ? 1.35F : 0.85F;
            client.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.35F, pitch);
        }
    }

    private static void renderCelestialToast(GuiGraphics graphics, Font font, int x, int y) {
        if (toastTicks <= 0 || toastMessage.isEmpty()) return;
        float progress = (TOAST_MAX_TICKS - toastTicks) / (float) TOAST_MAX_TICKS;
        float alpha = progress < 0.15F ? progress / 0.15F : (toastTicks < 10 ? toastTicks / 10.0F : 1.0F);
        alpha = Mth.clamp(alpha, 0.0F, 1.0F);
        int a = (int) (alpha * 255.0F);
        if (a <= 10) return;

        int boxW = font.width("🔔 " + toastMessage) + 24;
        int boxH = 22;
        int bx = x + (int) ((1.0F - alpha) * -14.0F);
        int bg = ((int) (alpha * 215.0F) << 24) | 0x2B2326;
        int border = ((int) (alpha * 180.0F) << 24) | (toastPositive ? 0xA88BFA : 0x8A6A7A);
        int iconColor = (a << 24) | (toastPositive ? 0xB794F4 : 0xD18B9C);
        int textColor = (a << 24) | 0xECE8EE;

        graphics.fill(bx, y, bx + boxW, y + boxH, bg);
        graphics.fill(bx, y, bx + 3, y + boxH, border);
        graphics.drawString(font, "🔔", bx + 8, y + 7, iconColor, false);
        graphics.drawString(font, toastMessage, bx + 24, y + 7, textColor, false);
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
        if (!packetCriticalsEnabled) return;
        sprintBlockTicks = Math.max(sprintBlockTicks, ticks);
        player.setSprinting(false);
        if (client.options != null && client.options.keySprint != null && client.options.keySprint.isDown()) {
            client.options.keySprint.setDown(false);
        }
    }

    private static void selectBestWeapon(Player player) {
        if (!autoWeaponEnabled) return;
        int bestSlot = -1;
        int bestScore = -1;
        for (int i = 0; i < 9; i++) {
            String path = BuiltInRegistries.ITEM.getKey(player.getInventory().getItem(i).getItem()).getPath();
            int score = path.contains("netherite_axe") ? 6 : path.contains("diamond_axe") ? 5
                    : path.contains("netherite_sword") ? 4 : path.contains("diamond_sword") ? 3
                    : path.endsWith("_axe") ? 2 : path.endsWith("_sword") ? 1 : 0;
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        if (bestSlot >= 0) player.getInventory().setSelectedSlot(bestSlot);
    }

    private static void tickTriggerBot(Minecraft client, Player player, boolean lockFeedsTrigger) {
        if (triggerCooldown > 0) triggerCooldown--;
        if (player.onGround()) {
            triggerHitThisFall = false;
            smartCritsHitCounter = 0;
        }
        if (client.gameMode == null || client.screen != null || actionPauseTicks > 0) return;

        boolean requireLos = !(lockFeedsTrigger || throughWallsEnabled);
        LivingEntity target = findNearestTarget(client, player, combatRange, requireLos);
        if (target == null || triggerCooldown > 0 || player.swingTime > 0) return;

        float strength = player.getAttackStrengthScale(0.5F);
        boolean readyToHit;
        if (lockFeedsTrigger) {
            boolean smartCritsActive = smartCritsEnabled && smartCritsHitCounter >= SMART_CRITS_BYPASS_COUNT;
            readyToHit = smartCritsActive ? (!player.onGround() && strength >= 0.88F && canCritStrike(player)) : strength >= 0.85F;
        } else {
            readyToHit = switch (triggerMode) {
                case CRITS_ONLY -> !player.onGround() && !triggerHitThisFall && strength >= 0.92F && canCritStrike(player);
                case SMART_CRITS -> !player.onGround() && !triggerHitThisFall && strength >= 0.88F && canCritStrike(player);
                case ANY_READY -> strength >= 0.94F;
            };
        }
        if (!readyToHit) return;

        selectBestWeapon(player);
        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        blockSprintAfterHit(client, player, lockFeedsTrigger ? 3 : 7);
        triggerHitThisFall = true;
        hitThisFall = true;
        if (lockFeedsTrigger && smartCritsEnabled) smartCritsHitCounter++;
        triggerCooldown = lockFeedsTrigger ? Math.max(4, weaponCooldown(player.getMainHandItem()) - 3) : weaponCooldown(player.getMainHandItem());
    }

    private static void tickAirHelper(Minecraft client, Player player, boolean aimOnlyForTrigger) {
        if (airCooldown > 0) airCooldown--;
        if (player.onGround()) hitThisFall = false;
        if (client.level == null || client.gameMode == null || client.screen != null || actionPauseTicks > 0) return;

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
        if (player.onGround() || hitThisFall || airCooldown > 0 || player.swingTime > 0 || strength < 0.92F || !canCritStrike(player)) return;

        if (airMode == AirMode.MATRIX_SNAP && gentleAssist(player, aimPoint, 0.22F, false)) {
            rotAttackDelayTicks = 1;
            return;
        }
        if (airMode == AirMode.SNAP && gentleAssist(player, aimPoint, 0.35F, false)) {
            rotAttackDelayTicks = 1;
            return;
        }
        if (rotAttackDelayTicks > 0) return;

        selectBestWeapon(player);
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
        return client.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                        e -> e.isAlive() && e != player && e.distanceToSqr(player) <= rangeSq
                                && (!requireLineOfSight || player.hasLineOfSight(e)))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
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
        player.setYRot(player.getYRot() + Mth.clamp(yawDiff * factor, -MAX_STEP_YAW, MAX_STEP_YAW) + rng.nextFloat(-0.6F, 0.6F));
        player.setXRot(Mth.clamp(player.getXRot() + Mth.clamp(pitchDiff * factor, -MAX_STEP_PITCH, MAX_STEP_PITCH) + rng.nextFloat(-0.4F, 0.4F), -85.0F, 85.0F));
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
        boolean wantSphere = switch (swapMode) {
            case TALISMAN_TO_SPHERE -> isTalisman(offhand);
            case TALISMAN_TO_TALISMAN -> false;
            case SPHERE_TO_SPHERE -> true;
        };
        int maxSlot = swapOnHotbar ? 36 : 9;
        int target = -1;
        for (int i = 0; i < maxSlot; i++) {
            ItemStack s = client.player.getInventory().getItem(i);
            if (s.isEmpty() || ItemStack.isSameItemSameComponents(s, offhand)) continue;
            if (wantSphere ? isSphere(s) : isTalisman(s)) { target = i; break; }
        }
        if (target < 0) {
            notifyToast(client, wantSphere ? "AutoSwap: сфера не найдена" : "AutoSwap: талисман не найден", false);
            return;
        }
        int syncSlot = target < 9 ? target + 36 : target;
        client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId, syncSlot, 40, ClickType.SWAP, client.player);
    }

    private static boolean isTalisman(ItemStack stack) {
        String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return n.contains("талисман") || n.contains("talisman") || n.contains("талик");
    }

    private static boolean isSphere(ItemStack stack) {
        String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return n.contains("сфер") || n.contains("sphere") || n.contains("орб");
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
        int invSlot = -1;
        for (int slot = 9; slot < 36; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) { invSlot = slot; break; }
        }
        if (invSlot < 0) { notifyToast(client, "Перл не найден", false); return; }
        int container = client.player.inventoryMenu.containerId;
        client.gameMode.handleInventoryMouseClick(container, invSlot, previous, ClickType.SWAP, client.player);
        client.player.getInventory().setSelectedSlot(previous);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
        if (pearlReturnSlot) {
            client.gameMode.handleInventoryMouseClick(container, invSlot, previous, ClickType.SWAP, client.player);
            client.player.getInventory().setSelectedSlot(previous);
        }
    }

    private static void useFunTimeItem(Minecraft client, String... keywords) {
        if (client.player == null || client.gameMode == null) return;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack s = client.player.getInventory().getItem(slot);
            if (s.isEmpty()) continue;
            String name = s.getHoverName().getString().toLowerCase(Locale.ROOT);
            for (String kw : keywords) {
                if (name.contains(kw.toLowerCase(Locale.ROOT))) {
                    client.player.getInventory().setSelectedSlot(slot);
                    client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                    return;
                }
            }
        }
        notifyToast(client, "Предмет FunTime не найден", false);
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("nofire.json");
    }

    private static void loadConfig() {
        try {
            Path path = configPath();
            if (!Files.exists(path)) return;
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            swapMode = parseEnum(raw, "swapMode", SwapMode.class, swapMode);
            airMode = parseEnum(raw, "airMode", AirMode.class, airMode);
            triggerMode = parseEnum(raw, "triggerMode", TriggerMode.class, triggerMode);
            fovMode = parseEnum(raw, "fovMode", FovMode.class, fovMode);
            airHelperEnabled = parseBool(raw, "airHelperEnabled", airHelperEnabled);
            triggerBotEnabled = parseBool(raw, "triggerBotEnabled", triggerBotEnabled);
            smartCritsEnabled = parseBool(raw, "smartCritsEnabled", smartCritsEnabled);
            throughWallsEnabled = parseBool(raw, "throughWallsEnabled", throughWallsEnabled);
            pearlReturnSlot = parseBool(raw, "pearlReturnSlot", pearlReturnSlot);
            combatRange = Mth.clamp(parseDouble(raw, "combatRange", combatRange), MIN_RANGE, MAX_RANGE);
        } catch (Exception ignored) { }
    }

    private static void saveConfig() {
        try {
            Path path = configPath();
            Files.createDirectories(path.getParent());
            String json = "{\n"
                    + "  \"swapMode\": \"" + swapMode.name() + "\",\n"
                    + "  \"airMode\": \"" + airMode.name() + "\",\n"
                    + "  \"triggerMode\": \"" + triggerMode.name() + "\",\n"
                    + "  \"fovMode\": \"" + fovMode.name() + "\",\n"
                    + "  \"airHelperEnabled\": " + airHelperEnabled + ",\n"
                    + "  \"triggerBotEnabled\": " + triggerBotEnabled + ",\n"
                    + "  \"smartCritsEnabled\": " + smartCritsEnabled + ",\n"
                    + "  \"throughWallsEnabled\": " + throughWallsEnabled + ",\n"
                    + "  \"pearlReturnSlot\": " + pearlReturnSlot + ",\n"
                    + "  \"combatRange\": " + String.format(Locale.ROOT, "%.2f", combatRange) + "\n"
                    + "}\n";
            Files.writeString(path, json, StandardCharsets.UTF_8);
        } catch (Exception ignored) { }
    }

    private static <E extends Enum<E>> E parseEnum(String json, String key, Class<E> type, E fallback) {
        String marker = "\"" + key + "\": \"";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int start = idx + marker.length();
        int end = json.indexOf('"', start);
        if (end < 0) return fallback;
        try { return Enum.valueOf(type, json.substring(start, end)); } catch (Exception e) { return fallback; }
    }

    private static boolean parseBool(String json, String key, boolean fallback) {
        String marker = "\"" + key + "\": ";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        String rest = json.substring(idx + marker.length()).trim();
        return rest.startsWith("true") || (!rest.startsWith("false") && fallback);
    }

    private static double parseDouble(String json, String key, double fallback) {
        String marker = "\"" + key + "\": ";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int start = idx + marker.length(), end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '.' || json.charAt(end) == '-')) end++;
        try { return Double.parseDouble(json.substring(start, end)); } catch (Exception e) { return fallback; }
    }

    private static final class ClickGuiScreen extends Screen {
        private String searchQuery = "";
        private boolean searchFocused;
        private String hoveredDesc = "";
        private Bind waitingForBind;
        private ModuleSetting activeSlider;
        private int activeSliderX, activeSliderW;

        private ClickGuiScreen() {
            super(Component.literal("NoFire ClickGUI"));
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(0, 0, this.width, this.height, 0x78000000);
            hoveredDesc = "";

            Category[] cats = Category.values();
            int margin = 12;
            int gap = 8;
            int colW = (this.width - margin * 2 - gap * (cats.length - 1)) / cats.length;
            int topY = 18;
            int bottomY = this.height - 46;

            for (int c = 0; c < cats.length; c++) {
                Category cat = cats[c];
                int x = margin + c * (colW + gap);
                int colH = Math.min(bottomY - topY, 310);

                g.fill(x, topY, x + colW, topY + colH, 0xD8151822);
                g.fill(x, topY, x + colW, topY + 22, 0xE622283A);
                g.drawCenteredString(this.font, cat.title, x + colW / 2, topY + 7, 0xFFFFFFFF);

                int y = topY + 28;
                for (ModuleEntry mod : MODULES) {
                    if (mod.category != cat) continue;
                    if (!searchQuery.isEmpty() && !mod.name.toLowerCase(Locale.ROOT).contains(searchQuery.toLowerCase(Locale.ROOT))) {
                        continue;
                    }
                    int rowH = 20;
                    if (y + rowH > topY + colH - 4) break;

                    boolean enabled = mod.enabledGetter.getAsBoolean();
                    boolean hovered = mouseX >= x + 5 && mouseX <= x + colW - 5 && mouseY >= y && mouseY <= y + rowH;
                    if (hovered) hoveredDesc = mod.description;

                    int rowBg = enabled ? 0xCC2C3E7A : (hovered ? 0xB8262D40 : 0x991C2130);
                    g.fill(x + 5, y, x + colW - 5, y + rowH, rowBg);
                    g.drawString(this.font, mod.name, x + 11, y + 6, enabled ? 0xFFFFFFFF : 0xFFD6DCEB, false);

                    if (!mod.settings.isEmpty()) {
                        g.drawString(this.font, mod.expanded ? "^" : "v", x + colW - 15, y + 6, 0xFF9AA8C7, false);
                    }
                    y += rowH + 3;

                    if (mod.expanded) {
                        for (ModuleSetting s : mod.settings) {
                            int sh = 16;
                            if (y + sh > topY + colH - 4) break;
                            g.fill(x + 9, y, x + colW - 9, y + sh, 0xA6131722);
                            g.drawString(this.font, s.label, x + 13, y + 4, 0xFFBFC8DC, false);

                            if (s.kind == SettingKind.SLIDER) {
                                double norm = Mth.clamp(s.sliderGetter.get(), 0.0, 1.0);
                                int barX = x + 13;
                                int barY = y + sh - 3;
                                int barW = colW - 26;
                                g.fill(barX, barY, barX + barW, barY + 2, 0xFF3A4461);
                                g.fill(barX, barY, barX + (int) (barW * norm), barY + 2, 0xFF6B8CFF);
                                g.drawString(this.font, s.valueGetter.get(), x + colW - 38, y + 4, 0xFFE6ECFF, false);
                            } else if (s.kind == SettingKind.TOGGLE) {
                                boolean on = "ON".equals(s.valueGetter.get());
                                int pillX = x + colW - 33;
                                g.fill(pillX, y + 3, pillX + 20, y + 13, on ? 0xFF5D7CFF : 0xFF33394D);
                                g.fill(on ? pillX + 11 : pillX + 2, y + 4, on ? pillX + 18 : pillX + 9, y + 12, 0xFFFFFFFF);
                            } else {
                                String val = waitingForBind == s.bind && s.bind != null ? "..." : s.valueGetter.get();
                                g.drawString(this.font, val, x + colW - 13 - this.font.width(val), y + 4, 0xFF93B4FF, false);
                            }
                            y += sh + 2;
                        }
                    }
                }
            }

            int sw = 200;
            int sx = (this.width - sw) / 2;
            int sy = this.height - 34;
            g.fill(sx, sy, sx + sw, sy + 20, 0xE6141824);
            g.fill(sx, sy, sx + sw, sy + 1, searchFocused ? 0xFF7B9BFF : 0xFF3B4359);
            String shown = searchQuery.isEmpty() ? "Search..." : searchQuery + (searchFocused ? "_" : "");
            g.drawString(this.font, shown, sx + 8, sy + 6, searchQuery.isEmpty() ? 0xFF8C96AD : 0xFFFFFFFF, false);

            if (!hoveredDesc.isEmpty()) {
                int dw = this.font.width(hoveredDesc) + 16;
                g.fill(12, this.height - 34, 12 + dw, this.height - 14, 0xE6141824);
                g.drawString(this.font, hoveredDesc, 20, this.height - 28, 0xFFE2E8F5, false);
            }

            renderCelestialToast(g, this.font, 12, 6);
            super.render(g, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            double mouseX = event.x();
            double mouseY = event.y();
            int button = event.button();

            int sw = 200;
            int sx = (this.width - sw) / 2;
            int sy = this.height - 34;
            searchFocused = mouseX >= sx && mouseX <= sx + sw && mouseY >= sy && mouseY <= sy + 20;
            if (searchFocused) return true;

            Category[] cats = Category.values();
            int margin = 12, gap = 8;
            int colW = (this.width - margin * 2 - gap * (cats.length - 1)) / cats.length;
            int topY = 18;
            int colH = Math.min(this.height - 46 - topY, 310);

            for (int c = 0; c < cats.length; c++) {
                Category cat = cats[c];
                int x = margin + c * (colW + gap);
                int y = topY + 28;
                for (ModuleEntry mod : MODULES) {
                    if (mod.category != cat) continue;
                    if (!searchQuery.isEmpty() && !mod.name.toLowerCase(Locale.ROOT).contains(searchQuery.toLowerCase(Locale.ROOT))) continue;
                    int rowH = 20;
                    if (y + rowH > topY + colH - 4) break;

                    if (mouseX >= x + 5 && mouseX <= x + colW - 5 && mouseY >= y && mouseY <= y + rowH) {
                        if (button == 0) {
                            mod.enabledSetter.accept(!mod.enabledGetter.getAsBoolean());
                        } else if (button == 1 && !mod.settings.isEmpty()) {
                            mod.expanded = !mod.expanded;
                        }
                        return true;
                    }
                    y += rowH + 3;

                    if (mod.expanded) {
                        for (ModuleSetting s : mod.settings) {
                            int sh = 16;
                            if (y + sh > topY + colH - 4) break;
                            if (mouseX >= x + 9 && mouseX <= x + colW - 9 && mouseY >= y && mouseY <= y + sh) {
                                if (s.kind == SettingKind.SLIDER) {
                                    activeSlider = s;
                                    activeSliderX = x + 13;
                                    activeSliderW = colW - 26;
                                    double norm = Mth.clamp((mouseX - activeSliderX) / activeSliderW, 0.0, 1.0);
                                    s.sliderSetter.accept(norm);
                                } else if (s.kind == SettingKind.BIND) {
                                    waitingForBind = s.bind;
                                } else if (s.onAction != null) {
                                    s.onAction.run();
                                }
                                return true;
                            }
                            y += sh + 2;
                        }
                    }
                }
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
            if (activeSlider != null && activeSlider.sliderSetter != null) {
                double norm = Mth.clamp((event.x() - activeSliderX) / activeSliderW, 0.0, 1.0);
                activeSlider.sliderSetter.accept(norm);
                return true;
            }
            return super.mouseDragged(event, dragX, dragY);
        }

        @Override
        public boolean mouseReleased(MouseButtonEvent event) {
            activeSlider = null;
            return super.mouseReleased(event);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (waitingForBind != null) {
                if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                    waitingForBind.mapping.setKey(InputConstants.getKey(event));
                    KeyMapping.resetMapping();
                    Minecraft.getInstance().options.save();
                }
                waitingForBind = null;
                return true;
            }
            if (searchFocused) {
                if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !searchQuery.isEmpty()) {
                    searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    searchFocused = false;
                    return true;
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_P || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                onClose();
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
            if (searchFocused && searchQuery.length() < 24) {
                searchQuery += Character.toString(event.codepoint());
                return true;
            }
            return super.charTyped(event);
        }
    }
}
