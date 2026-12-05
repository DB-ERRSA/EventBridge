package com.eventbridge.paper;

import com.eventbridge.common.model.*;
import com.eventbridge.common.net.payload.EventCreateRequest;
import com.eventbridge.common.net.payload.GameProviderDescriptor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;


public final class MenuClickListener implements Listener {

    private final EventBridgePaper plugin;

    public MenuClickListener(EventBridgePaper plugin) {
        this.plugin = plugin;
    }

    private boolean isOurMenu(InventoryView view) {
        if (view == null || view.getTopInventory() == null) return false;

        InventoryHolder holder = view.getTopInventory().getHolder();
        return holder instanceof EventBridgeMenuHolder
                || holder instanceof EventBridgeAdminMenuHolder
                || holder instanceof EventBridgeConfirmKickHolder
                || holder instanceof EventBridgeWhitelistMenuHolder
                || holder instanceof EventBridgeCalendarMenuHolder
                || holder instanceof EventWizardServerHolder
                || holder instanceof EventWizardGameHolder
                || holder instanceof EventWizardParamsHolder
                || holder instanceof EventWizardBasicsHolder
                || holder instanceof EventWizardConfirmHolder
                || holder instanceof EventWizardStartTimeHolder
                || holder instanceof EventWizardChoiceHolder
                || holder instanceof EventDetailsMenuHolder
                || holder instanceof EventBridgeDestinationMenuHolder
                || holder instanceof EventBridgeMailboxHolder;
    }



    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;

        boolean playerMenu = isPlayerMenu(e.getView());
        boolean adminMenu  = isAdminMenu(e.getView());
        boolean calendarMenu = e.getView().getTopInventory().getHolder() instanceof EventBridgeCalendarMenuHolder;
        // ALSO allow confirm kick menu
        InventoryHolder topHolder = e.getView().getTopInventory().getHolder();
        boolean confirmMenu = topHolder instanceof EventBridgeConfirmKickHolder;
        boolean wizardServerMenu = topHolder instanceof EventWizardServerHolder;
        boolean wizardGameMenu = topHolder instanceof EventWizardGameHolder;;
        boolean wizardBasicsMenu = topHolder instanceof EventWizardBasicsHolder;
        boolean wizardConfirmMenu = topHolder instanceof EventWizardConfirmHolder;
        boolean wizardStartTimeMenu = topHolder instanceof EventWizardStartTimeHolder;
        boolean eventDetailsMenu = topHolder instanceof EventDetailsMenuHolder;
        boolean wizardChoiceMenu = topHolder instanceof EventWizardChoiceHolder;
        boolean wizardParamsMenu = topHolder instanceof EventWizardParamsHolder;
        boolean destinationMenu = topHolder instanceof EventBridgeDestinationMenuHolder;
        boolean mailboxMenu = topHolder instanceof EventBridgeMailboxHolder;


        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) return;

        ItemMeta meta = clicked.getItemMeta();
        if (meta == null) return;

        boolean whitelistMenu = e.getView().getTopInventory().getHolder() instanceof EventBridgeWhitelistMenuHolder;


        if (whitelistMenu) {
            e.setCancelled(true);

            EventBridgeWhitelistMenuHolder wh = (EventBridgeWhitelistMenuHolder) e.getView().getTopInventory().getHolder();

            String action = meta.getPersistentDataContainer().get(EventBridgeKeys.ACTION, PersistentDataType.STRING);
            if (action == null) return;

            if (action.equalsIgnoreCase("WL_BACK")) {
                plugin.openAdminMenu(p);
                plugin.requestAdminPanel(p);
                return;
            }

            if (action.equalsIgnoreCase("WL_ADD")) {
                p.closeInventory();
                plugin.beginWhitelistAdd(p, wh.server, wh.destinationId);
                p.sendMessage("§7Type a player name in chat to add to the whitelist. Type §ccancel§7 to abort.");
                return;
            }

            if (action.equalsIgnoreCase("WL_REMOVE")) {
                String uuid = meta.getPersistentDataContainer().get(EventBridgeKeys.TARGET, PersistentDataType.STRING);
                if (uuid == null || uuid.isBlank()) return;

                // remove by UUID directly
                plugin.sendWhitelistModifyUuid(p, wh.server, wh.destinationId, uuid, false);

                // refresh
                plugin.sendAdminWhitelistList(p, wh.server, wh.destinationId);
                return;
            }

            return;
        }

        if (!playerMenu && !adminMenu && !confirmMenu && !whitelistMenu && !calendarMenu
                && !wizardServerMenu && !wizardGameMenu && !wizardParamsMenu && !wizardBasicsMenu
                && !wizardConfirmMenu && !wizardStartTimeMenu && !eventDetailsMenu && !wizardChoiceMenu
                && !destinationMenu && !mailboxMenu) {
            return;
        }

        e.setCancelled(true);

        if (e.getClickedInventory() == null) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;

        String action = meta.getPersistentDataContainer().get(
                EventBridgeKeys.ACTION,
                PersistentDataType.STRING
        );



        if (mailboxMenu) {
            if ("NEWSLETTER_OPEN".equalsIgnoreCase(action)) {
                String id = meta.getPersistentDataContainer().get(EventBridgeKeys.NEWSLETTER_ID, PersistentDataType.STRING);
                if (id != null && !id.isBlank()) {
                    p.closeInventory();
                    plugin.requestNewsletterRead(p, id);
                }
            }
            return;
        }

        // --------------------------
        // CONFIRM KICK MENU HANDLING
        // --------------------------
        if (confirmMenu) {
            EventBridgeConfirmKickHolder ck = (EventBridgeConfirmKickHolder) topHolder;
            if (action == null) return;

            if ("CONFIRM_KICK".equalsIgnoreCase(action)) {
                plugin.sendAdminKick(p, ck.server, ck.mode);
                p.closeInventory();
            } else if ("CANCEL".equalsIgnoreCase(action)) {
                plugin.openAdminMenu(p); // go back
            }
            return;
        }

        // --------------------------
        // NAV BUTTONS (switch GUIs)
        // --------------------------
        if (action != null) {
            if ("OPEN_ADMIN".equalsIgnoreCase(action)) {
                if (!p.hasPermission("eventbridge.admin")) { p.sendMessage("§cNo permission."); return; }
                plugin.openAdminMenuLoading(p);
                plugin.requestAdminPanel(p);
                return;
            }
            if ("OPEN_SERVERS".equalsIgnoreCase(action)) {
                plugin.openMenuLoading(p);
                plugin.requestSnapshot(p);
                return;
            }
            if ("OPEN_CALENDAR".equalsIgnoreCase(action)) {
                plugin.openCalendarMenuLoading(p);
                plugin.requestEventCalendar(p, p.hasPermission("eventbridge.admin"));
                return;
            }
            if ("EVENT_WIZARD_OPEN".equalsIgnoreCase(action)) {
                if (!p.hasPermission("eventbridge.admin")) {
                    p.sendMessage("§cNo permission.");
                    return;
                }

                plugin.clearWizardSession(p);
                plugin.getOrCreateWizardSession(p);
                plugin.openEventWizardServerMenu(p);
                return;
            }
        }

        if (destinationMenu) {
            EventBridgeDestinationMenuHolder holder = (EventBridgeDestinationMenuHolder) topHolder;

            if ("BACK_TO_SERVERS".equalsIgnoreCase(action)) {
                plugin.openMenuLoading(p);
                plugin.requestSnapshot(p);
                return;
            }

            if ("BACK_TO_ADMIN".equalsIgnoreCase(action)) {
                plugin.openAdminMenuLoading(p);
                plugin.requestAdminPanel(p);
                return;
            }

            if ("JOIN_DESTINATION".equalsIgnoreCase(action) && !holder.adminMode) {
                String destinationServer = meta.getPersistentDataContainer().get(EventBridgeKeys.SERVER_ID, PersistentDataType.STRING);
                String destinationId = meta.getPersistentDataContainer().get(EventBridgeKeys.DESTINATION_ID, PersistentDataType.STRING);
                String world = meta.getPersistentDataContainer().get(EventBridgeKeys.WORLD_ID, PersistentDataType.STRING);
                if (destinationServer == null || destinationId == null || world == null) return;

                plugin.sendDestination(p, destinationServer, destinationId, world);
                p.closeInventory();
                return;
            }

            if ("ADMIN_TOGGLE_DESTINATION".equalsIgnoreCase(action) && holder.adminMode) {
                if (!p.hasPermission("eventbridge.admin")) {
                    p.sendMessage("§cNo permission.");
                    return;
                }

                String destinationServer = meta.getPersistentDataContainer().get(EventBridgeKeys.SERVER_ID, PersistentDataType.STRING);
                String destinationId = meta.getPersistentDataContainer().get(EventBridgeKeys.DESTINATION_ID, PersistentDataType.STRING);
                Byte currentByte = meta.getPersistentDataContainer().get(EventBridgeKeys.WORLD_OPEN, PersistentDataType.BYTE);
                if (destinationServer == null || destinationId == null || currentByte == null) return;

                if (!(e.getClick() == ClickType.LEFT || e.getClick() == ClickType.RIGHT)) return;
                if (e.getClick() == ClickType.RIGHT) {
                    holder.advance(destinationId, plugin.navigationConfig().getBoolean(
                            "protections.worlds." + destinationServer + "." + destinationId + ".always-public", false));
                    StateSnapshot snapshot = plugin.getLastSnapshot(p.getUniqueId());
                    if (snapshot != null && snapshot.servers != null) {
                        snapshot.servers.stream().filter(si -> si != null && destinationServer.equalsIgnoreCase(si.name))
                                .findFirst().ifPresent(si -> DestinationMenuRenderer.render(e.getView().getTopInventory(),
                                        plugin.navigationConfig(), destinationServer, si, true, holder));
                    }
                    return;
                }
                boolean protectedPublic = plugin.navigationConfig().getBoolean("protections.worlds." + destinationServer + "." + destinationId + ".always-public", false);
                int selectedAction = holder.selectedAction(destinationId, protectedPublic);
                if (selectedAction == 2) {
                    plugin.openWhitelistMenuLoading(p, destinationServer, destinationId);
                    plugin.sendAdminWhitelistList(p, destinationServer, destinationId);
                    return;
                }
                boolean protectedOpen = plugin.navigationConfig().getBoolean("protections.worlds." + destinationServer + "." + destinationId + ".always-open", false);
                if (selectedAction == 0 && currentByte != 0 && protectedOpen) return;
                StateSnapshot current = plugin.getLastSnapshot(p.getUniqueId());
                ServerInfo currentServerForAccess = null;
                if (current != null && current.servers != null) {
                    currentServerForAccess = current.servers.stream()
                            .filter(info -> info != null && info.name != null && info.name.equalsIgnoreCase(destinationServer))
                            .findFirst().orElse(null);
                }

                if (selectedAction == 1) {
                    boolean currentWhitelist = currentServerForAccess != null
                            && currentServerForAccess.worldWhitelistEnabled != null
                            && currentServerForAccess.worldWhitelistEnabled.getOrDefault(destinationId, false);
                    boolean nextWhitelist = !currentWhitelist;
                    if (nextWhitelist && protectedPublic) return;
                    plugin.sendAdminWhitelistSet(p, destinationServer, destinationId, nextWhitelist);
                    if (currentServerForAccess != null) {
                        if (currentServerForAccess.worldWhitelistEnabled == null) currentServerForAccess.worldWhitelistEnabled = new java.util.HashMap<>();
                        currentServerForAccess.worldWhitelistEnabled.put(destinationId, nextWhitelist);
                        DestinationMenuRenderer.render(e.getView().getTopInventory(), plugin.navigationConfig(),
                                destinationServer, currentServerForAccess, true, holder);
                    }
                    p.sendMessage("§7World whitelist §b" + destinationId + " §7-> " + (nextWhitelist ? "§aENABLED" : "§7DISABLED"));
                    plugin.requestAdminPanel(p);
                    return;
                }

                boolean next = currentByte == 0;
                plugin.sendAdminWorldPolicySet(p, destinationServer, destinationId, next);

                current = plugin.getLastSnapshot(p.getUniqueId());
                if (current != null && current.servers != null) {
                    ServerInfo currentServer = current.servers.stream()
                            .filter(info -> info != null && info.name != null && info.name.equalsIgnoreCase(destinationServer))
                            .findFirst()
                            .orElse(null);
                    if (currentServer != null) {
                        if (currentServer.worldOpenOverrides == null) {
                            currentServer.worldOpenOverrides = new java.util.HashMap<>();
                        }
                        currentServer.worldOpenOverrides.put(destinationId, next);
                        DestinationMenuRenderer.render(e.getView().getTopInventory(), plugin.navigationConfig(),
                                destinationServer, currentServer, true, holder);
                    }
                }

                p.sendMessage("§7World §b" + destinationId + " §7-> " + (next ? "§aOPEN" : "§cCLOSED")
                        + " §7on §b" + destinationServer);
                plugin.requestAdminPanel(p);
                return;
            }
            return;
        }

        if (wizardServerMenu && "EVENT_PICK_SERVER".equalsIgnoreCase(action)) {
            String selectedServer = meta.getPersistentDataContainer().get(EventBridgeKeys.SERVER_ID, PersistentDataType.STRING);
            if (selectedServer == null || selectedServer.isBlank()) return;

            EventWizardSession session = plugin.getOrCreateWizardSession(p);
            session.serverName = selectedServer;
            session.gameType = null;
            session.eventName = null;
            session.startEpochMillis = 0L;
            session.endEpochMillis = null;
            session.publishToPlayers = true;
            session.params.clear();

            plugin.openEventWizardGameMenu(p);
            plugin.requestGameProviders(p);
            return;
        }

        if (wizardGameMenu && "EVENT_PICK_GAME".equalsIgnoreCase(action)) {
            String gameType = meta.getPersistentDataContainer().get(EventBridgeKeys.GAME_TYPE, PersistentDataType.STRING);
            if (gameType == null || gameType.isBlank()) return;

            EventWizardSession session = plugin.getOrCreateWizardSession(p);
            session.gameType = gameType;
            session.eventName = null;
            session.startEpochMillis = 0L;
            session.endEpochMillis = null;
            session.publishToPlayers = true;
            session.params.clear();

            p.sendMessage("§aSelected server: §f" + session.serverName + " §7| game: §f" + session.gameType);
            plugin.openEventWizardBasicsMenu(p);
            return;
        }

        if ("WIZARD_BACK_ADMIN".equalsIgnoreCase(action)) {
            plugin.openAdminMenu(p);
            plugin.requestAdminPanel(p);
            return;
        }

        if ("WIZARD_BACK_SERVER_PICK".equalsIgnoreCase(action)) {
            plugin.openEventWizardServerMenu(p);
            return;
        }

        if ("WIZARD_BACK_GAME_PICK".equalsIgnoreCase(action)) {
            plugin.openEventWizardGameMenu(p);
            plugin.requestGameProviders(p);
            return;
        }

        if ("WIZARD_CANCEL".equalsIgnoreCase(action)) {
            plugin.clearWizardSession(p);
            plugin.openAdminMenu(p);
            plugin.requestAdminPanel(p);
            return;
        }

        if ("EVENT_SIGNUP".equalsIgnoreCase(action)) {
            String eventId = meta.getPersistentDataContainer()
                    .get(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING);

            if (eventId == null) return;

            plugin.sendEventSignup(p, eventId);
            return;
        }

        if (wizardBasicsMenu && "BASICS_SET_NAME".equalsIgnoreCase(action)) {
            p.sendMessage("§eType the event name in chat.");
            plugin.startChatInput(p, "EVENT_NAME");
            p.closeInventory();
            return;
        }

        if (wizardBasicsMenu && "BASICS_SET_DESCRIPTION".equalsIgnoreCase(action)) {
            p.sendMessage("§eType the event description in chat.");
            plugin.startChatInput(p, "EVENT_DESCRIPTION");
            p.closeInventory();
            return;
        }

        if (wizardBasicsMenu && "BASICS_SET_START".equalsIgnoreCase(action)) {
            plugin.openStartTimeMenu(p);
            return;
        }

        if (wizardBasicsMenu && "BASICS_TOGGLE_PUBLISH".equalsIgnoreCase(action)) {
            EventWizardSession s = plugin.getWizardSession(p);
            if (s != null) s.publishToPlayers = !s.publishToPlayers;

            plugin.openEventWizardBasicsMenu(p);
            return;
        }

        if (wizardBasicsMenu && "BASICS_CONTINUE".equalsIgnoreCase(action)) {
            EventWizardSession s = plugin.getWizardSession(p);
            if (s == null) {
                p.sendMessage("§cNo wizard session found.");
                return;
            }

            GameProviderDescriptor provider = plugin.findProviderDescriptor(s.gameType);
            if (provider == null) {
                p.sendMessage("§cCould not find provider for game type: " + s.gameType);
                return;
            }

            plugin.openEventWizardParamsMenu(p, provider);
            return;
        }

        if ("WIZARD_BACK_BASICS".equalsIgnoreCase(action)) {
            plugin.openEventWizardBasicsMenu(p);
            return;
        }

        if (eventDetailsMenu && "EVENT_SIGNUP".equalsIgnoreCase(action)) {
            String eventId = meta.getPersistentDataContainer().get(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING);
            if (eventId == null || eventId.isBlank()) return;

            plugin.sendEventSignup(p, eventId);
            plugin.requestEventSignupStatus(p, eventId);
            return;
        }

        if (eventDetailsMenu && "EVENT_SIGNUP_REMOVE".equalsIgnoreCase(action)) {
            String eventId = meta.getPersistentDataContainer().get(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING);
            if (eventId == null || eventId.isBlank()) return;

            plugin.sendEventSignupRemove(p, eventId);
            plugin.requestEventSignupStatus(p, eventId);
            return;
        }

        if (eventDetailsMenu && "JOIN_EVENT".equalsIgnoreCase(action)) {
            String eventId = meta.getPersistentDataContainer().get(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING);
            if (eventId == null || eventId.isBlank()) return;

            EventSummary ev = plugin.getCalendarEvent(p, eventId);
            if (ev == null) {
                p.sendMessage("§cCould not find event.");
                return;
            }

            plugin.sendConnect(p, ev.serverName);
            return;
        }

        if (eventDetailsMenu && "BACK_TO_CALENDAR".equalsIgnoreCase(action)) {
            plugin.openCalendarMenuLoading(p);
            plugin.requestEventCalendar(p, p.hasPermission("eventbridge.admin"));
            return;


        }

        if (wizardParamsMenu && "PARAMS_BACK_BASICS".equalsIgnoreCase(action)) {
            plugin.openEventWizardBasicsMenu(p);
            return;
        }

        if (wizardParamsMenu && "PARAMS_CONTINUE".equalsIgnoreCase(action)) {
            plugin.openEventWizardConfirmMenu(p);
            return;
        }

        if (wizardParamsMenu && "PARAM_EDIT".equalsIgnoreCase(action)) {



            if (!(topHolder instanceof EventWizardParamsHolder paramsHolder)) {

                p.sendMessage("§cInvalid params menu state.");
                return;
            }

            String paramKey = meta.getPersistentDataContainer().get(
                    EventBridgeKeys.PARAM_KEY,
                    PersistentDataType.STRING
            );

            if (paramKey == null || paramKey.isBlank()) {
                p.sendMessage("§cNo parameter key found.");
                return;
            }

            EventWizardSession session = plugin.getWizardSession(p);
            if (session == null) {
                p.sendMessage("§cNo wizard session found.");
                return;
            }

            GameProviderDescriptor provider = paramsHolder.provider;
            if (provider == null || provider.fields == null) {
                p.sendMessage("§cNo provider settings found.");
                return;
            }

            WizardField targetField = null;
            for (WizardField field : provider.fields) {
                if (field != null && field.key != null && field.key.equalsIgnoreCase(paramKey)) {
                    targetField = field;
                    break;
                }
            }

            if (targetField == null) {
                p.sendMessage("§cCould not find field: " + paramKey);
                return;
            }

            if (targetField.type == WizardFieldType.BOOL) {
                String current = session.params.get(paramKey);
                if ((current == null || current.isBlank()) && targetField.defaultValue != null) {
                    current = targetField.defaultValue;
                }

                boolean currentValue = Boolean.parseBoolean(current);
                session.params.put(paramKey, Boolean.toString(!currentValue));

                plugin.openEventWizardParamsMenu(p, provider);
                return;
            }

            if (targetField.type == WizardFieldType.CHOICE) {
                plugin.openEventWizardChoiceMenu(p, provider, targetField);
                return;
            }

            PendingEventChatInput pending = new PendingEventChatInput();
            pending.kind = "EVENT_PARAM";
            pending.paramKey = paramKey;
            pending.expiresAtEpochMillis = System.currentTimeMillis() + 60_000L;

            plugin.setPendingEventChat(p, pending);

            p.closeInventory();
            p.sendMessage("§eType the value for §f" + targetField.label + " §ein chat.");
            p.sendMessage("§7Type §ccancel §7to abort.");
            return;
        }

        if (eventDetailsMenu && "EVENT_DETAILS_CONTROL".equalsIgnoreCase(action)) {
            String eventId = meta.getPersistentDataContainer().get(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING);
            if (eventId == null || eventId.isBlank()) return;
            if (!p.hasPermission("eventbridge.admin")) return;

            ClickType ct = e.getClick();
            if (ct == ClickType.RIGHT) {
                plugin.sendEventStart(p, eventId);
            } else if (ct == ClickType.SHIFT_RIGHT) {
                plugin.sendEventStop(p, eventId);
            } else if (ct == ClickType.SHIFT_LEFT) {
                plugin.sendEventCancel(p, eventId);
            }

            plugin.openCalendarMenuLoading(p);
            plugin.requestEventCalendar(p, true);
            return;
        }

        if (wizardChoiceMenu && "PARAM_CHOICE_PICK".equalsIgnoreCase(action)) {
            EventWizardChoiceHolder choiceHolder = (EventWizardChoiceHolder) topHolder;

            String paramKey = meta.getPersistentDataContainer().get(
                    EventBridgeKeys.PARAM_KEY,
                    PersistentDataType.STRING
            );

            String value = meta.getPersistentDataContainer().get(
                    EventBridgeKeys.PARAM_VALUE,
                    PersistentDataType.STRING
            );

            if (paramKey == null || value == null) return;

            EventWizardSession session = plugin.getWizardSession(p);
            if (session == null) {
                p.sendMessage("§cNo wizard session found.");
                return;
            }

            session.params.put(paramKey, value);

            // Optional: ruleset preset auto-fill
            if ("rulesetId".equalsIgnoreCase(paramKey)) {
                applyHgRulesetPreset(session, value);
            }

            p.sendMessage("§aSet §f" + paramKey + " §ato §f" + value);
            plugin.openEventWizardParamsMenu(p, choiceHolder.provider);
            return;
        }

        if (wizardChoiceMenu && "PARAM_CHOICE_BACK".equalsIgnoreCase(action)) {
            EventWizardChoiceHolder choiceHolder = (EventWizardChoiceHolder) topHolder;
            plugin.openEventWizardParamsMenu(p, choiceHolder.provider);
            return;
        }

        if (wizardConfirmMenu && "CONFIRM_CREATE_EVENT".equalsIgnoreCase(action)) {
            EventWizardSession s = plugin.getWizardSession(p);
            if (s == null) {
                p.sendMessage("§cNo wizard session found.");
                return;
            }

            if (s.startDelayMinutes != null) {
                s.startEpochMillis = System.currentTimeMillis() + s.startDelayMinutes * 60_000L;
            }

            GameProviderDescriptor provider = plugin.findProviderDescriptor(s.gameType);
            if (provider != null) {
                plugin.applyProviderDefaults(s, provider);
            }

            if (s.serverName == null || s.serverName.isBlank()) {
                p.sendMessage("§cMissing server.");
                return;
            }
            if (s.gameType == null || s.gameType.isBlank()) {
                p.sendMessage("§cMissing game type.");
                return;
            }
            if (s.eventName == null || s.eventName.isBlank()) {
                p.sendMessage("§cMissing event name.");
                return;
            }
            if (s.startEpochMillis <= 0L) {
                p.sendMessage("§cMissing start time.");
                return;
            }

            EventCreateRequest req = new EventCreateRequest(
                    s.eventName,
                    s.serverName,
                    s.gameType,
                    s.startEpochMillis,
                    s.endEpochMillis,
                    s.params,
                    s.publishToPlayers,
                    s.description
            );

            req.signupEnabled = s.signupEnabled;
            req.signupCap = s.signupCap;
            req.signupCloseEpochMillis = s.signupCloseEpochMillis;

            plugin.sendEventCreate(p, req);
            plugin.clearWizardSession(p);
            plugin.openCalendarMenuLoading(p);
            plugin.requestEventCalendar(p, p.hasPermission("eventbridge.admin"));
            return;
        }

        if (wizardStartTimeMenu && "TIME_BACK_BASICS".equalsIgnoreCase(action)) {
            plugin.openEventWizardBasicsMenu(p);
            return;
        }

        if (wizardStartTimeMenu && "TIME_NOW".equalsIgnoreCase(action)) {
            EventWizardSession s = plugin.getWizardSession(p);
            if (s != null) {
                s.startDelayMinutes = 0;
                s.startEpochMillis = 0L;
                plugin.openEventWizardBasicsMenu(p);
                return;
            }
        }

        if (wizardStartTimeMenu && "TIME_5M".equalsIgnoreCase(action)) {
            EventWizardSession s = plugin.getWizardSession(p);
            if (s != null) {
                s.startDelayMinutes =5;
                s.startEpochMillis = 0L;
                plugin.openEventWizardBasicsMenu(p);
                return;
            }
        }

        if (wizardStartTimeMenu && "TIME_10M".equalsIgnoreCase(action)) {
            EventWizardSession s = plugin.getWizardSession(p);
            if (s != null) {
                s.startDelayMinutes = 10;
                s.startEpochMillis = 0L;
                plugin.openEventWizardBasicsMenu(p);
                return;
            }
        }

        if (wizardStartTimeMenu && "TIME_30M".equalsIgnoreCase(action)) {
            EventWizardSession s = plugin.getWizardSession(p);
            if (s != null) {
                s.startDelayMinutes =30;
                s.startEpochMillis = 0L;
                plugin.openEventWizardBasicsMenu(p);
                return;
            }
        }

        if (wizardStartTimeMenu && "TIME_60M".equalsIgnoreCase(action)) {
            EventWizardSession s = plugin.getWizardSession(p);
            if (s != null) {
                s.startDelayMinutes =60;
                s.startEpochMillis = 0L;
                plugin.openEventWizardBasicsMenu(p);
                return;
            }
        }

        if (wizardStartTimeMenu && "TIME_CUSTOM_MINUTES".equalsIgnoreCase(action)) {
            plugin.startChatInput(p, "START_TIME_MINUTES");
            p.sendMessage("§eType the number of minutes in chat. Example: 17");
            p.sendMessage("§7Type §ccancel §7to abort.");
            p.closeInventory();
            return;
        }

        if (calendarMenu) {
            String eventId = meta.getPersistentDataContainer().get(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING);
            if (eventId == null || eventId.isBlank()) return;

            ClickType ct = e.getClick();
            boolean isAdmin = p.hasPermission("eventbridge.admin");

            if (!isAdmin) {
                plugin.openEventDetailsMenu(p, eventId);
                return;
            }

            if (ct == ClickType.RIGHT) {
                plugin.sendEventStart(p, eventId);
                plugin.requestEventCalendar(p, true);
                return;
            }

            if (ct == ClickType.SHIFT_RIGHT) {
                plugin.sendEventStop(p, eventId);
                plugin.requestEventCalendar(p, true);
                return;
            }

            if (ct == ClickType.SHIFT_LEFT) {
                plugin.sendEventCancel(p, eventId);
                plugin.requestEventCalendar(p, true);
                return;
            }

            // default admin click = view details
            plugin.openEventDetailsMenu(p, eventId);
            return;
        }

        // --------------------------
        // SERVER ITEM CLICK HANDLING
        // --------------------------
        String server = meta.getPersistentDataContainer().get(
                EventBridgeKeys.SERVER_ID, PersistentDataType.STRING
        );
        if (server == null || server.isBlank()) return;

        StateSnapshot snap = plugin.getLastSnapshot(p.getUniqueId());
        if (snap == null || snap.servers == null) {
            p.sendMessage("§7No snapshot cached yet—try again in a second.");
            return;
        }

        ServerInfo si = snap.servers.stream()
                .filter(s -> s != null && s.name != null && s.name.equalsIgnoreCase(server))
                .findFirst()
                .orElse(null);

        if (si == null) {
            p.sendMessage("§7No snapshot entry for that server yet.");
            return;
        }



        // --------------------------
        // PLAYER MENU BEHAVIOR
        // --------------------------
        if (playerMenu) {
            if (!si.online) {
                p.sendMessage("§8Server §b" + si.displayName + " §8is §7OFFLINE§8.");
                return;
            }

            // Only non-admins get blocked client-side.
            if (!si.open && !p.hasPermission("eventbridge.admin")) {
                p.sendMessage("§cServer §b" + si.displayName + " §cis CLOSED.");
                return;
            }

            java.util.List<String> destinationIds = plugin.visibleDestinationIds(p, si);
            if (destinationIds.size() == 1) {
                String destinationId = destinationIds.getFirst();
                String world = plugin.destinationWorld(si.name, destinationId);
                if (world == null || world.isBlank()) {
                    p.sendMessage("§cThat server's destination is missing a world configuration.");
                    return;
                }
                plugin.sendDestination(p, si.name, destinationId, world);
                p.closeInventory();
                return;
            }

            if (destinationIds.size() > 1) {
                plugin.openDestinationMenu(p, si);
                return;
            }

            p.sendMessage("§7Connecting to §f" + si.name + "§7...");
            plugin.sendConnect(p, si.name);
            return;
        }

        // --------------------------
        // ADMIN MENU BEHAVIOR
        // --------------------------
        if (!p.hasPermission("eventbridge.admin")) {
            p.sendMessage("§cNo permission.");
            return;
        }

        if (!si.online) {
            p.sendMessage("§cThat server is OFFLINE. Admin actions are blocked while unreachable.");
            return;
        }

        ClickType ct = e.getClick();

        if (!(topHolder instanceof EventBridgeAdminMenuHolder adminHolder)) return;
        if (ct == ClickType.RIGHT) {
            adminHolder.advance(si.name, plugin.hubServerName(),
                    plugin.navigationConfig().getBoolean("protections.servers." + si.name + ".always-public", false));
            StateSnapshot snapshot = plugin.getLastSnapshot(p.getUniqueId());
            if (snapshot != null) {
                MenuRenderer.renderServers(e.getView().getTopInventory(), snapshot,
                        plugin.uiConfig(), plugin.navigationConfig(), MenuRenderer.MenuMode.ADMIN, true, plugin.hubServerName());
            }
            return;
        }
        if (ct != ClickType.LEFT) return;
        switch (adminHolder.selectedAction(si.name, plugin.hubServerName(),
                plugin.navigationConfig().getBoolean("protections.servers." + si.name + ".always-public", false))) {
            case 0 -> {
                if (!(si.adminOpen && plugin.navigationConfig().getBoolean("protections.servers." + si.name + ".always-open", false))) {
                    plugin.sendAdminPolicySet(p, si.name, !si.adminOpen);
                }
            }
            case 1 -> {
                if (!(!si.whitelistEnabled && plugin.navigationConfig().getBoolean("protections.servers." + si.name + ".always-public", false))) {
                    plugin.sendAdminWhitelistSet(p, si.name, !si.whitelistEnabled);
                }
            }
            case 2 -> {
                if (!plugin.hasDestinations(si.name)) {
                    p.sendMessage("§7No configured destinations for §b" + si.name);
                } else plugin.openAdminDestinationMenu(p, si);
            }
            case 3 -> {
                plugin.openWhitelistMenuLoading(p, si.name);
                plugin.sendAdminWhitelistList(p, si.name);
            }
            case 4 -> {
                if (si.playerCount > 0) openKickConfirm(p, si.name, "TO_HUB");
                else p.sendMessage("§7No players to move on §b" + si.name);
            }
            default -> { }
        }
    }



    private boolean isPlayerMenu(InventoryView view) {
        return view != null
                && view.getTopInventory() != null
                && view.getTopInventory().getHolder() instanceof EventBridgeMenuHolder;
    }

    private boolean isAdminMenu(InventoryView view) {
        return view != null
                && view.getTopInventory() != null
                && view.getTopInventory().getHolder() instanceof EventBridgeAdminMenuHolder;

    }

    public void openKickConfirm(Player p, String server, String mode) {
        Inventory inv = Bukkit.createInventory(
                new EventBridgeConfirmKickHolder(server, mode),
                27,
                "Confirm Kick: " + server
        );

        inv.setItem(11, confirmItem()); // green wool ACTION=CONFIRM_KICK
        inv.setItem(15, cancelItem());  // red wool ACTION=CANCEL
        p.openInventory(inv);
    }

    private ItemStack confirmItem() {
        ItemStack it = new ItemStack(org.bukkit.Material.LIME_WOOL);
        ItemMeta im = it.getItemMeta();
        im.setDisplayName("§aConfirm kick");
        im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "CONFIRM_KICK");
        it.setItemMeta(im);
        return it;
    }

    private ItemStack cancelItem() {
        ItemStack it = new ItemStack(org.bukkit.Material.RED_WOOL);
        ItemMeta im = it.getItemMeta();
        im.setDisplayName("§cCancel");
        im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "CANCEL");
        it.setItemMeta(im);
        return it;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onDrag(InventoryDragEvent e) {
        if (!isOurMenu(e.getView())) return;

        int topSize = e.getView().getTopInventory().getSize();
        for (int rawSlot : e.getRawSlots()) {
            if (rawSlot < topSize) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;

        var h = e.getInventory().getHolder();
        if (h instanceof EventBridgeMenuHolder
                || h instanceof EventBridgeAdminMenuHolder
                || h instanceof EventBridgeCalendarMenuHolder
                || h instanceof EventBridgeDestinationMenuHolder) {
            plugin.stopMenuRefresh(p);
        }
    }

    private void applyHgRulesetPreset(EventWizardSession session, String rulesetId) {
        if (session == null || rulesetId == null) return;

        session.params.put("rulesetId", rulesetId);

        switch (rulesetId.toLowerCase()) {

            case "test_duel" -> applyForced(session,
                    "minPlayers", "2",
                    "maxPlayers", "4",
                    "countdownSeconds", "10",
                    "graceSeconds", "10",
                    "chestRefillEnabled", "true",
                    "chestRefillDelaySeconds", "30",
                    "deathmatchEnabled", "true",
                    "deathmatchDelaySeconds", "60",
                    "lootTier", "standard"
            );

            case "fast" -> applyForced(session,
                    "minPlayers", "2",
                    "maxPlayers", "12",
                    "countdownSeconds", "5",
                    "graceSeconds", "5",
                    "chestRefillEnabled", "true",
                    "chestRefillDelaySeconds", "20",
                    "deathmatchEnabled", "true",
                    "deathmatchDelaySeconds", "180",
                    "lootTier", "standard"
            );

            case "high_loot" -> applyForced(session,
                    "minPlayers", "4",
                    "maxPlayers", "24",
                    "countdownSeconds", "10",
                    "graceSeconds", "20",
                    "chestRefillEnabled", "true",
                    "chestRefillDelaySeconds", "120",
                    "deathmatchEnabled", "true",
                    "deathmatchDelaySeconds", "600",
                    "lootTier", "high_loot"
            );

            case "op" -> applyForced(session,
                    "minPlayers", "2",
                    "maxPlayers", "24",
                    "countdownSeconds", "5",
                    "graceSeconds", "5",
                    "chestRefillEnabled", "true",
                    "chestRefillDelaySeconds", "60",
                    "deathmatchEnabled", "true",
                    "deathmatchDelaySeconds", "180",
                    "lootTier", "op"
            );

            case "bow_duel" -> applyForced(session,
                    "minPlayers", "2",
                    "maxPlayers", "12",
                    "countdownSeconds", "10",
                    "graceSeconds", "10",
                    "chestRefillEnabled", "true",
                    "chestRefillDelaySeconds", "30",
                    "deathmatchEnabled", "true",
                    "deathmatchDelaySeconds", "300",
                    "lootTier", "bow_duel"
            );

            case "survivalist" -> applyForced(session,
                    "minPlayers", "2",
                    "maxPlayers", "24",
                    "countdownSeconds", "15",
                    "graceSeconds", "30",
                    "chestRefillEnabled", "false",
                    "chestRefillDelaySeconds", "0",
                    "deathmatchEnabled", "true",
                    "deathmatchDelaySeconds", "900",
                    "lootTier", "survivalist"
            );

            default -> applyForced(session,
                    "minPlayers", "2",
                    "maxPlayers", "12",
                    "countdownSeconds", "10",
                    "graceSeconds", "15",
                    "chestRefillEnabled", "true",
                    "chestRefillDelaySeconds", "60",
                    "deathmatchEnabled", "true",
                    "deathmatchDelaySeconds", "300",
                    "lootTier", "standard"
            );
        }
    }

    private void applyForced(EventWizardSession session, String... values) {
        for (int i = 0; i < values.length; i += 2) {
            session.params.put(values[i], values[i + 1]);
        }
    }

}


