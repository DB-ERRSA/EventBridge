package com.eventbridge.paper;

import com.eventbridge.common.model.ServerInfo;
import com.eventbridge.common.model.StateSnapshot;
import com.eventbridge.common.net.payload.GameProviderDescriptor;
import com.eventbridge.common.net.payload.GameProviderListSnapshot;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import com.eventbridge.common.model.WizardFieldType;
public final class WizardMenuRenderer {
    private WizardMenuRenderer() {}

    private static final int[] SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
    };

    public static void renderServerPicker(Inventory inv, StateSnapshot snap) {
        inv.clear();
        fillBorder(inv);

        int i = 0;
        if (snap != null && snap.servers != null) {
            for (ServerInfo si : snap.servers) {
                if (si == null || si.name == null) continue;
                if (i >= SLOTS.length) break;

                ItemStack it = new ItemStack(si.online ? Material.ENDER_PEARL : Material.BARRIER);
                ItemMeta im = it.getItemMeta();
                if (im == null) continue;

                im.setDisplayName((si.online ? "§b" : "§8") + (si.displayName != null ? si.displayName : si.name));
                im.setLore(java.util.List.of(
                        "§7Server: §f" + si.name,
                        "§7Status: " + (si.online ? "§aOnline" : "§cOffline"),
                        "§8Click to select"
                ));
                im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "EVENT_PICK_SERVER");
                im.getPersistentDataContainer().set(EventBridgeKeys.SERVER_ID, PersistentDataType.STRING, si.name);
                it.setItemMeta(im);
                inv.setItem(49, backButton("Back to Admin", "WIZARD_BACK_ADMIN"));
                inv.setItem(SLOTS[i++], it);
            }
        }
    }

    public static void renderChoicePicker(
            Inventory inv,
            EventWizardSession session,
            GameProviderDescriptor provider,
            com.eventbridge.common.model.WizardField field
    ) {
        inv.clear();
        fillBorder(inv);

        inv.setItem(4, header("§dSelect " + field.label, Material.COMPASS));

        int i = 0;
        if (field.choices != null) {
            for (String choice : field.choices) {
                if (choice == null || choice.isBlank()) continue;
                if (i >= SLOTS.length) break;

                ItemStack it = new ItemStack(Material.MAP);
                ItemMeta im = it.getItemMeta();
                if (im == null) continue;

                String current = session.params.get(field.key);
                boolean selected = choice.equalsIgnoreCase(current);

                im.setDisplayName((selected ? "§a" : "§e") + choice);
                im.setLore(java.util.List.of(
                        "§7Field: §f" + field.label,
                        "§7Value: §f" + choice,
                        selected ? "§aCurrently selected" : "§8Click to select"
                ));

                im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "PARAM_CHOICE_PICK");
                im.getPersistentDataContainer().set(EventBridgeKeys.PARAM_KEY, PersistentDataType.STRING, field.key);
                im.getPersistentDataContainer().set(EventBridgeKeys.PARAM_VALUE, PersistentDataType.STRING, choice);

                it.setItemMeta(im);
                inv.setItem(SLOTS[i++], it);
            }
        }

        inv.setItem(45, backButton("Back to Settings", "PARAM_CHOICE_BACK"));
        inv.setItem(53, cancelButton());
    }

    public static void renderGamePicker(Inventory inv, GameProviderListSnapshot snap) {
        inv.clear();
        fillBorder(inv);

        int i = 0;
        if (snap != null && snap.providers != null) {
            for (GameProviderDescriptor gp : snap.providers) {
                if (gp == null || gp.key == null) continue;
                if (i >= SLOTS.length) break;

                ItemStack it = new ItemStack(Material.BEACON);
                ItemMeta im = it.getItemMeta();
                if (im == null) continue;

                im.setDisplayName("§d" + gp.displayName);
                im.setLore(java.util.List.of(
                        "§7Key: §f" + gp.key,
                        "§8Click to select"
                ));
                im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "EVENT_PICK_GAME");
                im.getPersistentDataContainer().set(EventBridgeKeys.GAME_TYPE, PersistentDataType.STRING, gp.key);
                it.setItemMeta(im);

                inv.setItem(SLOTS[i++], it);
                inv.setItem(45, backButton("Back to Servers", "WIZARD_BACK_SERVER_PICK"));
                inv.setItem(49, cancelButton());
            }
        }
    }

    public static void renderBasics(Inventory inv, EventWizardSession session) {
        inv.clear();
        fillBorder(inv);

        inv.setItem(4, header("§dEvent Basics", Material.BOOK));

        ItemStack name = button(Material.NAME_TAG, "§eSet Event Name", "BASICS_SET_NAME");
        ItemMeta nameMeta = name.getItemMeta();
        if (nameMeta != null) {
            nameMeta.setLore(java.util.List.of(
                    "§7Current: §f" + (session.eventName == null ? "(unset)" : session.eventName)
            ));
            name.setItemMeta(nameMeta);
        }
        inv.setItem(20, name);

        ItemStack start = button(Material.CLOCK, "§eStart Time", "BASICS_SET_START");
        ItemMeta startMeta = start.getItemMeta();
        if (startMeta != null) {
            startMeta.setLore(java.util.List.of(
                    "§7Current: §f" + startTimeDisplay(session)
            ));
            start.setItemMeta(startMeta);
        }
        inv.setItem(22, start);

        ItemStack publish = button(Material.ENDER_EYE, "§eToggle Publish", "BASICS_TOGGLE_PUBLISH");
        ItemMeta publishMeta = publish.getItemMeta();
        if (publishMeta != null) {
            publishMeta.setLore(java.util.List.of(
                    "§7Current: " + (session.publishToPlayers ? "§aVisible to players" : "§cHidden from players")
            ));
            publish.setItemMeta(publishMeta);
        }
        inv.setItem(24, publish);
        inv.setItem(45, backButton("Back to Games", "WIZARD_BACK_GAME_PICK"));
        inv.setItem(49, button(Material.LIME_DYE, "§aContinue", "BASICS_CONTINUE"));
        inv.setItem(53, cancelButton());

        ItemStack desc = button(Material.WRITABLE_BOOK, "§eSet Description", "BASICS_SET_DESCRIPTION");
        ItemMeta descMeta = desc.getItemMeta();
        if (descMeta != null) {
            descMeta.setLore(java.util.List.of(
                    "§7Current: §f" + (session.description == null || session.description.isBlank() ? "(unset)" : trimPreview(session.description))
            ));
            desc.setItemMeta(descMeta);
        }
        inv.setItem(31, desc);
    }

    private static String startTimeDisplay(EventWizardSession session) {
        if (session == null) {
            return "(unset)";
        }

        if (session.startDelayMinutes != null) {
            int mins = session.startDelayMinutes;

            if (mins <= 0) {
                return "On confirm";
            }

            if (mins == 1) {
                return "1 minute after confirm";
            }

            if (mins < 60) {
                return mins + " minutes after confirm";
            }

            int hours = mins / 60;
            int rem = mins % 60;

            if (rem == 0) {
                return hours == 1
                        ? "1 hour after confirm"
                        : hours + " hours after confirm";
            }

            return hours + "h " + rem + "m after confirm";
        }

        if (session.startEpochMillis > 0L) {
            long remaining = Math.max(
                    0L,
                    (session.startEpochMillis - System.currentTimeMillis()) / 60000L
            );

            return remaining + " minutes remaining";
        }

        return "(unset)";
    }

    private static String trimPreview(String s) {
        if (s == null) return "(unset)";
        return s.length() > 32 ? s.substring(0, 32) + "..." : s;
    }

    public static void renderConfirm(Inventory inv, EventWizardSession session) {
        inv.clear();
        fillBorder(inv);

        inv.setItem(4, header("§dConfirm Event", Material.BOOK));

        inv.setItem(20, infoItem(
                Material.ENDER_PEARL,
                "§bServer",
                java.util.List.of("§7" + safe(session.serverName))
        ));

        inv.setItem(21, infoItem(
                Material.BEACON,
                "§dGame",
                java.util.List.of("§7" + safe(session.gameType))
        ));

        inv.setItem(22, infoItem(
                Material.NAME_TAG,
                "§eName",
                java.util.List.of("§7" + safe(session.eventName))
        ));

        inv.setItem(23, infoItem(
                Material.CLOCK,
                "§6Start Time",
                java.util.List.of("§7" + formatStart(session.startEpochMillis))
        ));

        inv.setItem(24, infoItem(
                Material.ENDER_EYE,
                "§aPublish",
                java.util.List.of("§7" + (session.publishToPlayers ? "Visible to players" : "Hidden from players"))
        ));

        inv.setItem(31, infoItem(
                Material.COMPARATOR,
                "§dGame Settings",
                buildParamLore(session)
        ));

        inv.setItem(45, backButton("Back to Basics", "WIZARD_BACK_BASICS"));
        inv.setItem(49, button(Material.LIME_DYE, "§aConfirm Create", "CONFIRM_CREATE_EVENT"));
        inv.setItem(53, cancelButton());
    }

    public static void renderStartTimePicker(Inventory inv, EventWizardSession session) {
        inv.clear();
        fillBorder(inv);

        inv.setItem(4, header("§6Set Start Time", Material.CLOCK));

        inv.setItem(20, button(Material.LIME_DYE, "§aStart Now", "TIME_NOW"));
        inv.setItem(21, button(Material.GREEN_DYE, "§aIn 5 Minutes", "TIME_5M"));
        inv.setItem(22, button(Material.YELLOW_DYE, "§eIn 10 Minutes", "TIME_10M"));
        inv.setItem(23, button(Material.ORANGE_DYE, "§6In 30 Minutes", "TIME_30M"));
        inv.setItem(24, button(Material.RED_DYE, "§cIn 60 Minutes", "TIME_60M"));
        inv.setItem(25, button(Material.OAK_SIGN, "§bCustom Minutes", "TIME_CUSTOM_MINUTES"));


        String current = (session == null || session.startEpochMillis <= 0L)
                ? "(unset)"
                : formatStart(session.startEpochMillis);

        inv.setItem(31, infoItem(
                Material.CLOCK,
                "§fCurrent Start Time",
                java.util.List.of("§7" + current)
        ));

        inv.setItem(45, backButton("Back to Basics", "TIME_BACK_BASICS"));
        inv.setItem(53, cancelButton());
    }

    private static java.util.List<String> buildParamLore(EventWizardSession session) {
        java.util.List<String> lore = new java.util.ArrayList<>();

        if (session == null || session.params == null || session.params.isEmpty()) {
            lore.add("§7No custom settings");
            return lore;
        }

        addParamLine(lore, session, "lootTier", "Loot Layout");
        addParamLine(lore, session, "chestRefillDelaySeconds", "Refill Delay");
        addParamLine(lore, session, "deathmatchDelaySeconds", "Deathmatch Delay");
        addParamLine(lore, session, "arenaId", "Arena");
        addParamLine(lore, session, "rulesetId", "Ruleset");
        addParamLine(lore, session, "minPlayers", "Min Players");
        addParamLine(lore, session, "maxPlayers", "Max Players");
        addParamLine(lore, session, "graceSeconds", "Grace");
        addParamLine(lore, session, "countdownSeconds", "Countdown");
        addParamLine(lore, session, "chestRefillEnabled", "Chest Refill");
        addParamLine(lore, session, "deathmatchEnabled", "Deathmatch");

        if (lore.isEmpty()) {
            lore.add("§7No custom settings");
        }

        return lore;
    }

    private static void addParamLine(java.util.List<String> lore, EventWizardSession session, String key, String label) {
        if (session == null || session.params == null) return;

        String value = session.params.get(key);
        if (value == null || value.isBlank()) return;

        lore.add("§7" + label + ": §f" + value);
    }

    private static ItemStack button(Material mat, String name, String action) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();

        if (im != null) {
            im.setDisplayName(name);
            im.getPersistentDataContainer().set(
                    EventBridgeKeys.ACTION,
                    PersistentDataType.STRING,
                    action
            );
            it.setItemMeta(im);
        }

        return it;
    }

    private static ItemStack backButton(String name, String action) {
        ItemStack it = new ItemStack(Material.ARROW);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName("§e" + name);
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, action);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack cancelButton() {
        ItemStack it = new ItemStack(Material.BARRIER);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName("§cCancel Wizard");
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "WIZARD_CANCEL");
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack header(String name, Material mat) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName(name);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack infoItem(Material mat, String name, java.util.List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName(name);
            im.setLore(lore);
            it.setItemMeta(im);
        }
        return it;
    }

    public static void renderProviderParams(
            Inventory inv,
            EventWizardSession session,
            GameProviderDescriptor provider
    ) {
        inv.clear();
        fillBorder(inv);

        inv.setItem(4, header("§dGame Settings", Material.COMPARATOR));

        if (provider != null && provider.fields != null) {
            int i = 0;
            for (var field : provider.fields) {
                if (field == null || field.key == null) continue;
                if (i >= SLOTS.length) break;

                Material mat = switch (field.type) {
                    case BOOL -> Material.LEVER;
                    case INT -> Material.CLOCK;
                    case CHOICE -> Material.COMPASS;
                    default -> Material.PAPER;
                };

                String current = session.params.get(field.key);
                if (current == null || current.isBlank()) {
                    current = field.defaultValue == null || field.defaultValue.isBlank()
                            ? "(unset)"
                            : field.defaultValue;
                }

                ItemStack it = new ItemStack(mat);
                ItemMeta im = it.getItemMeta();
                if (im == null) continue;

                im.setDisplayName("§e" + field.label);
                im.setLore(java.util.List.of(
                        "§7Key: §f" + field.key,
                        "§7Type: §f" + field.type.name(),
                        "§7Required: " + (field.required ? "§cYes" : "§aNo"),
                        "§7Current: §f" + current,
                        field.type == WizardFieldType.CHOICE
                                ? "§8Click to choose from list"
                                : field.help == null || field.help.isBlank() ? "§8Click to edit" : "§8" + field.help

                ));
                im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "PARAM_EDIT");
                im.getPersistentDataContainer().set(EventBridgeKeys.PARAM_KEY, PersistentDataType.STRING, field.key);
                it.setItemMeta(im);

                inv.setItem(SLOTS[i++], it);
            }
        }

        inv.setItem(45, backButton("Back to Basics", "PARAMS_BACK_BASICS"));
        inv.setItem(49, button(Material.LIME_DYE, "§aContinue", "PARAMS_CONTINUE"));
        inv.setItem(53, cancelButton());
    }

    private static String safe(String s) {
        return (s == null || s.isBlank()) ? "(unset)" : s;
    }

    private static String formatStart(long epochMillis) {
        if (epochMillis <= 0L) return "(unset)";
        long mins = Math.max(0L, (epochMillis - System.currentTimeMillis()) / 60000L);
        return "in " + mins + " min";
    }

    private static void fillBorder(Inventory inv) {
        ItemStack it = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName(" ");
            it.setItemMeta(im);
        }

        for (int s = 0; s <= 8; s++) inv.setItem(s, it);
        for (int s = 45; s <= 53; s++) inv.setItem(s, it);
        for (int r = 1; r <= 4; r++) {
            inv.setItem(r * 9, it);
            inv.setItem(r * 9 + 8, it);
        }
    }
}