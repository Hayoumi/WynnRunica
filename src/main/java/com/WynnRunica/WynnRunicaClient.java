package com.WynnRunica;

import com.WynnRunica.gui.GuiScreen;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.net.URI;
import java.util.List;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public class WynnRunicaClient implements ClientModInitializer {

    private static KeyMapping toggleKey;
    private static KeyMapping reloadKey;
    private static KeyMapping openGuiKey;
    private static boolean toggleKeyWasDown = false;
    private static boolean reloadKeyWasDown = false;
    private static boolean openGuiKeyWasDown = false;
    private static int pendingGuiRefreshTicks = 0;
    private static final java.util.concurrent.atomic.AtomicBoolean RELOADING_TRANSLATIONS =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    private static final KeyMapping.Category WR_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("wynnrunica", "main"));

    public static volatile long lastUpdateCheck;

    public static List<KeyMapping> keyBindings() {
        return List.of(toggleKey, reloadKey, openGuiKey);
    }

    public static Component translationToggleKey() {
        return toggleKey == null ? Component.literal("F8") : toggleKey.getTranslatedKeyMessage();
    }

    @Override
    public void onInitializeClient() {

        com.WynnRunica.gui.UiShaders.init();
        com.WynnRunica.gui.GuiShots.init();
        HadesRelay.removeOldFiles();
        TranslationManager.reload();
        Thread updater = new Thread(() -> {
            TranslationUpdater.Status status = TranslationUpdater.updateWithResult().status();
            if (status == TranslationUpdater.Status.UPDATED || status == TranslationUpdater.Status.UP_TO_DATE) {
                lastUpdateCheck = System.currentTimeMillis();
            }
            if (status == TranslationUpdater.Status.UPDATED) {
                Minecraft.getInstance().execute(() -> {
                    TranslationManager.reload();
                    GuiTranslator.refreshOpenScreen();
                });
            }
        }, "WynnRunica translations");
        updater.setDaemon(true);
        updater.start();
        Config.loadConfig();
        ClientReceiveMessageEvents.MODIFY_GAME.register(ServerNotificationTranslator::receive);

        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Включить / выключить перевод",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_F8,
                WR_CATEGORY
        ));

        reloadKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Обновить перевод",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_F9,
                WR_CATEGORY
        ));

        openGuiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Открыть меню",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_RSHIFT,
                WR_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {

            ChoiceTicker.clientTick(client);

            if (pendingGuiRefreshTicks > 0) {
                pendingGuiRefreshTicks--;
                GuiTranslator.refreshOpenScreen();
            }

            if (client.player != null && Config.isEnabled("Отправка строк")) {
                QuestTracker.QuestInfo trackedQuest = QuestTracker.detect();
                if (!trackedQuest.objective().isBlank()) {
                    TelemetrySender.recordObjective(trackedQuest.objective(), trackedQuest.name(),
                            trackedQuest.stage(), trackedQuest.objectiveVisual());
                }
            }

            GuiScreen runicaScreen = client.gui.screen() instanceof GuiScreen screen ? screen : null;
            boolean shortcutsSuppressed = runicaScreen != null && runicaScreen.suppressesShortcuts();

            int toggle = InputConstants.getKey(toggleKey.saveString()).getValue();
            boolean isDown = !toggleKey.isUnbound() && InputConstants.isKeyDown(toggle);

            if (!shortcutsSuppressed && isDown && !toggleKeyWasDown) {
                boolean enabled = !Config.isTranslationOn();

                Config.setTranslationEnabled(enabled);
                Config.saveConfig();
                TranslationManager.refreshNpcs();
                com.WynnRunica.GuiTranslator.refreshOpenScreen();

                String status = enabled ? "§aвключён" : "§cвыключен";
                if (client.player != null) {
                    client.gui.hud.getChat().addClientSystemMessage(
                            Component.literal("[§3Wynn§fRunica] Перевод " + status)
                    );
                }
            }

            toggleKeyWasDown = isDown;
            int reload = InputConstants.getKey(reloadKey.saveString()).getValue();
            boolean reloadDown = !reloadKey.isUnbound() && InputConstants.isKeyDown(reload);

            if (!shortcutsSuppressed && reloadDown && !reloadKeyWasDown) {
                if (runicaScreen != null) {
                    runicaScreen.reload();
                } else if (client.player != null) {
                    triggerLiveReload(client);
                }
            }
            reloadKeyWasDown = reloadDown;

            int openGui = InputConstants.getKey(openGuiKey.saveString()).getValue();
            boolean openGuiDown = !openGuiKey.isUnbound() && InputConstants.isKeyDown(openGui);

            if (!shortcutsSuppressed && openGuiDown && !openGuiKeyWasDown) {
                if (client.gui.screen() instanceof GuiScreen) {
                    client.gui.screen().onClose();
                } else if (client.gui.screen() == null
                        || client.gui.screen() instanceof TitleScreen
                        || client.gui.screen() instanceof AccessibilityOnboardingScreen) {
                    client.gui.setScreen(new GuiScreen(client.gui.screen()));
                }
            }
            openGuiKeyWasDown = openGuiDown;

            DialogueInstantReveal.tick(client);
        });

        Thread versionThread = new Thread(VersionChecker::versionCheck, "WynnRunica-VersionCheck");
        versionThread.setDaemon(true);
        versionThread.start();
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            DialogueInstantReveal.reset();
            pendingGuiRefreshTicks = 20;
            ChatManager.join(client);
            if (VersionChecker.hasUpdate && client.player != null) {
                Component msg = Component.literal("[§3Wynn§fRunica] §eДоступна новая версия §a" + VersionChecker.latestVersion + "§e! §bСкачать (кликабельно): ")
                        .append(Component.literal("§8(GitHub) §e| ")
                                .withStyle(style -> style.withClickEvent(
                                        new ClickEvent.OpenUrl(URI.create(VersionChecker.latestGitUrl))
                                )))
                        .append(Component.literal("§a(Modrinth)")
                                .withStyle(style -> style.withClickEvent(
                                        new ClickEvent.OpenUrl(URI.create(VersionChecker.latestModrinthUrl))
                                )));

                client.gui.hud.getChat().addClientSystemMessage(msg);
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            DialogueInstantReveal.reset();
            pendingGuiRefreshTicks = 0;
            TelemetrySender.flush();
            ChatManager.reset();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> TelemetrySender.shutdown());

        ChatManager.init();

        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (message.startsWith("!") && ChatManager.available()) {
                if (Config.isEnabled("Общий чат")) {
                    String text = message.startsWith("! ") ? message.substring(2) : message.substring(1);
                    ChatManager.sendMessage(text);
                } else {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        client.gui.hud.getChat().addClientSystemMessage(
                                Component.literal("[§3Wynn§fRunica] §cОбщий чат отключён в настройках.")
                        );
                    }
                }
                return false;
            }
            return true;
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            Command<FabricClientCommandSource> chatCommand = ctx -> {
                String message = StringArgumentType.getString(ctx, "message");
                if (!ChatManager.available()) {
                    ctx.getSource().sendFeedback(
                            Component.literal("[§3Wynn§fRunica] §cОбщий чат работает только на Wynncraft.")
                    );
                } else if (Config.isEnabled("Общий чат")) {
                    ChatManager.sendMessage(message);
                } else {
                    ctx.getSource().sendFeedback(
                            Component.literal("[§3Wynn§fRunica] §cОбщий чат отключён в настройках.")
                    );
                }
                return 1;
            };

            Command<FabricClientCommandSource> onlineCommand = ctx -> {
                ChatManager.requestOnlineCount(Minecraft.getInstance());
                return 1;
            };

            dispatcher.register(literal("wr")
                    .then(literal("online").executes(onlineCommand))
                    .then(argument("message", StringArgumentType.greedyString())
                            .executes(chatCommand)));

            dispatcher.register(literal("цк")
                    .then(literal("online").executes(onlineCommand))
                    .then(argument("message", StringArgumentType.greedyString())
                            .executes(chatCommand)));
        });
    }

    public static boolean isReloadingTranslations() {
        return RELOADING_TRANSLATIONS.get();
    }

    public static void triggerLiveReloadFromGui(Minecraft client, java.util.function.Consumer<String> onStatus) {
        if (client == null || !RELOADING_TRANSLATIONS.compareAndSet(false, true)) return;
        if (onStatus != null) onStatus.accept("");
        Thread thread = new Thread(() -> {
            try {
                TranslationUpdater.UpdateResult result = TranslationUpdater.updateWithResult();
                client.execute(() -> {
                    int brokenFiles = TranslationManager.reload();
                    TranslationManager.refreshNpcs();
                    GuiTranslator.refreshOpenScreen();
                    String shortStatus;
                    if (result.status() == TranslationUpdater.Status.UPDATED) {
                        shortStatus = "Перевод обновлён";
                        lastUpdateCheck = System.currentTimeMillis();
                    } else if (result.status() == TranslationUpdater.Status.UP_TO_DATE) {
                        shortStatus = "Обновлений нет";
                        lastUpdateCheck = System.currentTimeMillis();
                    } else if (result.status() == TranslationUpdater.Status.DISABLED) {
                        shortStatus = "Проверка выключена в этой сборке";
                    } else {
                        shortStatus = "Не удалось связаться с сервером";
                    }
                    if (brokenFiles > 0) {
                        shortStatus = "Часть файлов перевода не удалось прочитать";
                    }
                    if (onStatus != null) onStatus.accept(shortStatus);
                });
            } finally {
                RELOADING_TRANSLATIONS.set(false);
            }
        }, "WynnRunica-GuiReload");
        thread.setDaemon(true);
        thread.start();
    }

    private static void triggerLiveReload(Minecraft client) {
        if (!RELOADING_TRANSLATIONS.compareAndSet(false, true)) return;
        client.gui.hud.getChat().addClientSystemMessage(
                Component.literal("[§3Wynn§fRunica] §7Проверяем обновления переводов...")
        );
        Thread thread = new Thread(() -> {
            try {
                TranslationUpdater.UpdateResult result = TranslationUpdater.updateWithResult();
                client.execute(() -> {
                    int brokenFiles = TranslationManager.reload();
                    TranslationManager.refreshNpcs();
                    GuiTranslator.refreshOpenScreen();
                    if (client.player == null) return;
                    String message;
                    if (result.status() == TranslationUpdater.Status.UPDATED) {
                        message = "[§3Wynn§fRunica] §aПеревод обновлён с GitHub §7(загружено файлов: "
                                + result.changedFiles() + ")";
                    } else if (result.status() == TranslationUpdater.Status.UP_TO_DATE) {
                        message = "[§3Wynn§fRunica] §aПеревод перезагружен §7(база уже актуальна)";
                    } else {
                        message = "[§3Wynn§fRunica] §eПеревод перезагружен локально §7(GitHub недоступен)";
                    }
                    if (brokenFiles > 0) {
                        message += "§r§c, файлов с ошибками: " + brokenFiles;
                    }
                    client.gui.hud.getChat().addClientSystemMessage(Component.literal(message));
                });
            } finally {
                RELOADING_TRANSLATIONS.set(false);
            }
        }, "WynnRunica-LiveReload");
        thread.setDaemon(true);
        thread.start();
    }
}
