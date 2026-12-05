package com.eventbridge.paper;

import com.eventbridge.common.Proto;
import com.eventbridge.common.model.*;
import com.eventbridge.common.net.Codec;
import com.eventbridge.common.net.Envelope;
import com.eventbridge.common.net.payload.*;
import com.eventbridge.common.net.payload.AdminKickRequest;
import com.eventbridge.common.net.payload.AdminPolicySetRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;




public final class EventBridgePaper extends JavaPlugin implements PluginMessageListener {

    private final Map<UUID, StateSnapshot> lastSnapshot = new ConcurrentHashMap<>();
    private YamlConfiguration uiCfg;
    private volatile YamlConfiguration navigationCfg = new YamlConfiguration();

    public YamlConfiguration navigationConfig() { return navigationCfg; }
    public YamlConfiguration uiConfig() { return uiCfg; }
    public String hubServerName() { return hubServerName; }

    public StateSnapshot getLastSnapshot(UUID playerId) {
        return lastSnapshot.get(playerId);
    }

    private final Map<UUID, Integer> refreshTasks = new ConcurrentHashMap<>();

    private final Map<UUID, Long> schedChatUntil = new ConcurrentHashMap<>();
    private final Map<UUID, AdminWhitelistListSnapshot> lastWhitelist = new ConcurrentHashMap<>();
    private final Map<UUID, String> pendingWhitelistAddScope = new ConcurrentHashMap<>();

    private final Map<UUID, EventCalendarSnapshot> lastCalendar = new ConcurrentHashMap<>();
    private final Map<UUID, GameProviderListSnapshot> lastProviders = new ConcurrentHashMap<>();
    private final Map<UUID, EventWizardSession> wizardSessions = new ConcurrentHashMap<>();
    private final Map<UUID, PendingEventChatInput> pendingEventChat = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, EventSummary>> calendarEventIndex = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, EventSignupStatusSnapshot>> signupStatusByPlayer = new ConcurrentHashMap<>();
    private final Map<UUID, Long> recentReturnApplies = new ConcurrentHashMap<>();

    /** Send loaded-world inventory through the existing authenticated backend channel. */
    private void sendWorldInventory(){
        Player carrier=Bukkit.getOnlinePlayers().stream().findAny().orElse(null);
        if(carrier==null)return;
        WorldInventory payload=new WorldInventory();
        payload.worlds=Bukkit.getWorlds().stream().map(World::getName).sorted().toList();
        carrier.sendPluginMessage(this, Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.WORLD_INVENTORY, payload));
    }

    private boolean computeBackendOpen() {
        // simplest: mirror config or world mode logic
        // return !getConfig().getBoolean("maintenance", false);

        // for now:
        return true;
    }

    public void openEventWizardChoiceMenu(Player p, GameProviderDescriptor provider, WizardField field) {
        Inventory inv = Bukkit.createInventory(
                new EventWizardChoiceHolder(provider, field),
                54,
                "Select " + field.label
        );

        EventWizardSession session = getOrCreateWizardSession(p);
        WizardMenuRenderer.renderChoicePicker(inv, session, provider, field);
        p.openInventory(inv);
    }

    public void sendAdminWhitelistList(Player p, String server) { sendAdminWhitelistList(p, server, null); }
    public void sendAdminWhitelistList(Player p, String server, String destinationId) {
        if (p == null || server == null || server.isBlank()) return;
        AdminWhitelistListRequest r = new AdminWhitelistListRequest(server, destinationId);
        byte[] payload = Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_WHITELIST_LIST_REQUEST, r);
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    public void openWhitelistMenuLoading(Player p, String server) { openWhitelistMenuLoading(p, server, null); }
    public void openWhitelistMenuLoading(Player p, String server, String destinationId) {
        Inventory inv = Bukkit.createInventory(new EventBridgeWhitelistMenuHolder(server, destinationId), 54,
                "Whitelist: " + server + (destinationId == null || destinationId.isBlank() ? "" : "/" + destinationId));
        p.openInventory(inv);
    }

    public void sendWhitelistModify(Player actor, String server, String playerName, boolean add) {
        sendWhitelistModify(actor, server, null, playerName, add);
    }
    public void sendWhitelistModify(Player actor, String server, String destinationId, String playerName, boolean add) {
        if (actor == null) return;
        if (server == null || server.isBlank()) return;
        if (playerName == null || playerName.isBlank()) return;

        OfflinePlayer off = Bukkit.getOfflinePlayer(playerName); // may be slow; OK for now
        UUID uuid = off.getUniqueId();
        if (uuid == null) {
            actor.sendMessage("§cCould not resolve UUID for " + playerName);
            return;
        }

        AdminWhitelistModifyRequest req = new AdminWhitelistModifyRequest();
        req.serverName = server;
        req.destinationId = destinationId;
        req.targetUuid = uuid.toString();
        req.add = add;

        byte[] payload = Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_WHITELIST_MODIFY_REQUEST, req);
        actor.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    public void requestEventSignupStatus(Player p, String eventId) {
        if (p == null || eventId == null || eventId.isBlank()) return;

        EventSignupRequest req = new EventSignupRequest();
        req.eventId = eventId;

        p.sendPluginMessage(
                this,
                Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.EVENT_SIGNUP_STATUS_REQUEST, req)
        );
    }

    public void sendEventSignup(Player player, String eventId) {
        if (player == null || eventId == null || eventId.isBlank()) return;

        EventSignupRequest req = new EventSignupRequest();
        req.eventId = eventId;

        player.sendPluginMessage(
                this,
                Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.EVENT_SIGNUP_REQUEST, req)
        );
    }


    public void sendEventSignupRemove(Player p, String eventId) {
        if (p == null || eventId == null || eventId.isBlank()) return;

        EventSignupRequest req = new EventSignupRequest();
        req.eventId = eventId;

        p.sendPluginMessage(
                this,
                Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.EVENT_SIGNUP_REMOVE_REQUEST, req)
        );
    }

    public EventSignupStatusSnapshot getSignupStatus(Player p, String eventId) {
        Map<String, EventSignupStatusSnapshot> map = signupStatusByPlayer.get(p.getUniqueId());
        return map == null ? null : map.get(eventId);
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        if (!p.hasPermission("eventbridge.admin")) { p.sendMessage("§cNo permission."); return true; }

        if (cmd.getName().equalsIgnoreCase("ebwhitelist")) {
            if (args.length < 2) { p.sendMessage("§cUsage: /ebwhitelist <add|remove|list> <server> [player]"); return true; }
            String sub = args[0].toLowerCase();
            String server = args[1];

            switch (sub) {
                case "add":
                case "remove":
                    if (args.length < 3) {
                        p.sendMessage("§cUsage: /ebwhitelist <add|remove|list> <server> <player>");
                        return true;
                    }
                    String playerName = args[2];
                    sendWhitelistModify(p, server, playerName, sub.equalsIgnoreCase("add"));
                    p.sendMessage("§7Whitelist " + (sub.equalsIgnoreCase("add") ? "add" : "remove") + " request sent.");
                    return true;

                case "list":
                    AdminWhitelistListRequest r = new AdminWhitelistListRequest(server);
                    p.sendPluginMessage(this, Proto.CHANNEL,
                            Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_WHITELIST_LIST_REQUEST, r)
                    );
                    p.sendMessage("§7Requested whitelist for §f" + server);
                    return true;

                default:
                    p.sendMessage("§cUsage: /ebwhitelist <add|remove|list> <server> <player>");
                    return true;
            }
        }
        return false;
    }

    private String hubServerName;

    @Override
    public void onEnable() {

        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();
        loadUi();
        hubServerName = getConfig().getString("kick.hub-server", "survival");

        // Register plugin messaging channel
        Bukkit.getMessenger().registerOutgoingPluginChannel(this, Proto.CHANNEL);
        Bukkit.getScheduler().runTaskTimer(this, this::sendWorldInventory, 40L, 600L);
        Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener(){
            @org.bukkit.event.EventHandler
            public void onJoin(org.bukkit.event.player.PlayerJoinEvent event){
                Bukkit.getScheduler().runTaskLater(EventBridgePaper.this,
                        EventBridgePaper.this::sendWorldInventory, 20L);
            }
            @org.bukkit.event.EventHandler
            public void onLoad(org.bukkit.event.world.WorldLoadEvent event){sendWorldInventory();}
            @org.bukkit.event.EventHandler
            public void onUnload(org.bukkit.event.world.WorldUnloadEvent event){
                Bukkit.getScheduler().runTask(EventBridgePaper.this,
                        EventBridgePaper.this::sendWorldInventory);
            }
        },this);
        Bukkit.getMessenger().registerIncomingPluginChannel(this, Proto.CHANNEL, this);



        // UI menu click handling
        Bukkit.getPluginManager().registerEvents(new MenuClickListener(this), this);
        Bukkit.getPluginManager().registerEvents(new WhitelistChatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new EventWizardChatListener(this), this);

        // Event server world enforcement (ONLY if enabled)
        if (getConfig().getBoolean("event-server.enabled", false)) {
            Bukkit.getPluginManager().registerEvents(
                    new EventServerListener(this), this
            );
            getLogger().info("Event server mode enabled.");
        }

        // /servers command
        getCommand("servers").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.use")) return true;

            if (!uiCfg.getBoolean("triggers.command", true)) {
                p.sendMessage("§cThis menu is disabled by the server owner.");
                return true;
            }

            requestSnapshot(p);
            openMenuLoading(p);
            return true;
        });


        getCommand("mailbox").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.use")) return true;
            openMailboxLoading(p);
            requestNewsletterList(p);
            return true;
        });

        getCommand("newsletter").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.newsletter.admin")) {
                p.sendMessage("§cNo permission.");
                return true;
            }

            if (args.length == 0 || !args[0].equalsIgnoreCase("send")) {
                p.sendMessage("§e/newsletter send [title] §7- sends the book in your main hand to every player's mailbox.");
                return true;
            }

            sendHeldBookAsNewsletter(p, args);
            return true;
        });

        getLogger().info("EventBridgePaper enabled.");

        getCommand("ebadmin").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.admin")) return true;

            openAdminMenu(p);         // open immediately (no waiting)
            requestSnapshot(p);       // ensure we have fresh server states

            p.sendPluginMessage(
                    this,
                    Proto.CHANNEL,
                    Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_PANEL_REQUEST, null)
            );

            p.sendMessage("§7Requested admin panel data from Velocity.");
            return true;
        });


        getCommand("ebopen").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.admin")) return true;
            if (args.length < 1) {
                p.sendMessage("§cUsage: /ebopen <server>");
                return true;
            }


            String server = args[0];
            ServerInfo si = findServer(p.getUniqueId(), server);

            if (si == null) {
                // We don't have a snapshot yet; ask Velocity then try again
                p.sendMessage("§7No snapshot cached yet—requesting one. Run the command again in a second.");
                requestSnapshot(p);
                return true;
            }

            if (!si.online) {
                p.sendMessage("§cThat server is OFFLINE right now. You can’t open/close an offline server.");
                return true;
            }

            if (si.open) {
                p.sendMessage("§eThat server is already OPEN.");
                return true;
            }


// only now send open request
            AdminPolicySetRequest openreq = new AdminPolicySetRequest(server, true);
            p.sendPluginMessage(
                    this,
                    Proto.CHANNEL,
                    Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_POLICY_SET, openreq)
            );

            return true;
        });

        getCommand("ebclose").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.admin")) return true;
            if (args.length < 1) {
                p.sendMessage("§cUsage: /ebclose <server>");
                return true;
            }

            AdminPolicySetRequest req = new AdminPolicySetRequest(args[0], false);

            String server = args[0];
            ServerInfo si = findServer(p.getUniqueId(), server);

            if (si == null) {
                // We don't have a snapshot yet; ask Velocity then try again
                p.sendMessage("§7No snapshot cached yet—requesting one. Run the command again in a second.");
                requestSnapshot(p);
                return true;
            }

            if (!si.online) {
                p.sendMessage("§cThat server is OFFLINE right now. You can’t open/close an offline server.");
                return true;
            }

            if (!si.open) {
                p.sendMessage("§eThat server is already CLOSED.");
                return true;
            }

            AdminPolicySetRequest closereq = new AdminPolicySetRequest(server, false);
            p.sendPluginMessage(
                    this,
                    Proto.CHANNEL,
                    Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_POLICY_SET, closereq)
            );

            return true;
        });

        getCommand("ebschedclose").setExecutor((sender, cmd, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.admin")) return true;

            if (args.length < 2) {
                p.sendMessage("§cUsage: /ebschedclose <server> <seconds>");
                return true;
            }

            String server = args[0];
            ServerInfo si = requireSnapshotOrRequest(p, server);
            if (si == null) return true;

            if (!si.online) {
                p.sendMessage("§cThat server is OFFLINE. Scheduling OPEN/CLOSE is not allowed while it's unreachable.");
                return true;
            }
            if (!si.open) {
                p.sendMessage("§eThat server is already CLOSED. No schedule created.");
                return true;
            }
            long seconds;
            try {
                seconds = Long.parseLong(args[1]);
            } catch (NumberFormatException ex) {
                p.sendMessage("§cSeconds must be a number.");
                return true;
            }

            long when = System.currentTimeMillis() + (seconds * 1000L);

            ScheduleCreateRequest req = new ScheduleCreateRequest(
                    server,
                    "CLOSE",
                    when,
                    "test",
                    null
            );

            p.sendPluginMessage(
                    this,
                    Proto.CHANNEL,
                    Codec.encode(Proto.PROTOCOL_VERSION, Proto.SCHEDULE_CREATE_REQUEST, req)
            );

            p.sendMessage("§7Scheduled CLOSE for §f" + server + "§7 in §f" + seconds + "§7 seconds.");
            return true;
        });

        getCommand("ebschedopen").setExecutor((sender, cmd, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.admin")) return true;

            if (args.length < 2) {
                p.sendMessage("§cUsage: /ebschedopen <server> <seconds>");
                return true;
            }

            String server = args[0];
            ServerInfo si = requireSnapshotOrRequest(p, server);
            if (si == null) return true;

            if (!si.online) {
                p.sendMessage("§cThat server is OFFLINE. Scheduling OPEN/CLOSE is not allowed while it's unreachable.");
                return true;
            }
            if (si.open) {
                p.sendMessage("§eThat server is already OPEN. No schedule created.");
                return true;
            }
            long seconds;
            try {
                seconds = Long.parseLong(args[1]);
            } catch (NumberFormatException ex) {
                p.sendMessage("§cSeconds must be a number.");
                return true;
            }

            long when = System.currentTimeMillis() + (seconds * 1000L);

            ScheduleCreateRequest req = new ScheduleCreateRequest(
                    server,
                    "OPEN",
                    when,
                    "test",
                    null
            );

            p.sendPluginMessage(
                    this,
                    Proto.CHANNEL,
                    Codec.encode(Proto.PROTOCOL_VERSION, Proto.SCHEDULE_CREATE_REQUEST, req)
            );

            p.sendMessage("§7Scheduled OPEN for §f" + server + "§7 in §f" + seconds + "§7 seconds.");
            return true;
        });

        getCommand("ebschedlist").setExecutor((sender, cmd, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("eventbridge.admin")) return true;

            schedChatUntil.put(p.getUniqueId(), System.currentTimeMillis() + 10_000L); // 10s window

            p.sendPluginMessage(this, Proto.CHANNEL,
                    Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_PANEL_REQUEST, null));

            p.sendMessage("§7Requested schedule snapshot.");
            return true;
        });

        // ---- TAB COMPLETION HELPERS ----
        TabCompleter serverNameCompleter = (sender, cmd, alias, args) -> {
            if (!(sender instanceof Player p)) return List.of();
            if (args.length != 1) return List.of();

            StateSnapshot snap = getLastSnapshot(p.getUniqueId());
            if (snap == null || snap.servers == null) return List.of();

            String prefix = args[0].toLowerCase();
            return snap.servers.stream()
                    .map(si -> si.name)
                    .filter(n -> n != null && n.toLowerCase().startsWith(prefix))
                    .sorted()
                    .toList();
        };

        getCommand("eventsignup").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;

            if (args.length < 1 || args[0].isBlank()) {
                p.sendMessage("§cUsage: /eventsignup <eventId|next>");
                return true;
            }

            sendEventSignup(p, args[0]);
            return true;
        });



        TabCompleter openOnlyClosedCompleter = (sender, cmd, alias, args) -> {
            if (!(sender instanceof Player p)) return List.of();
            if (args.length != 1) return List.of();
            return suggestServers(
                    p,
                    si -> si != null && si.online && !si.open,

                    args[0]
            );
        };

        TabCompleter closeOnlyOpenCompleter = (sender, cmd, alias, args) -> {
            if (!(sender instanceof Player p)) return List.of();
            if (args.length != 1) return List.of();
            return suggestServers(
                    p,
                    si -> si.online && si.open,    // OPEN and ONLINE
                    args[0]
            );
        };

        TabCompleter ebschedcloseCompleter = (sender, cmd, alias, args) -> {
            if (!(sender instanceof Player p)) return List.of();

            // arg1: server -> ONLY OPEN servers
            if (args.length <= 1) {
                String prefix = (args.length == 0) ? "" : args[0];
                return suggestOpenServers(p, prefix);
            }

            // arg2: seconds
            if (args.length == 2) {
                String prefix = args[1];
                List<String> common = List.of("5","10","15","30","60","120","300","600");
                return common.stream().filter(s -> s.startsWith(prefix)).toList();
            }

            return List.of();
        };

        TabCompleter ebschedopenCompleter = (sender, cmd, alias, args) -> {
            if (!(sender instanceof Player p)) return List.of();

            // arg1: server -> ONLY CLOSED servers
            if (args.length <= 1) {
                String prefix = (args.length == 0) ? "" : args[0];
                return suggestClosedServers(p, prefix);
            }

            // arg2: seconds
            if (args.length == 2) {
                String prefix = args[1];
                List<String> common = List.of("5","10","15","30","60","120","300","600");
                return common.stream().filter(s -> s.startsWith(prefix)).toList();
            }

            return List.of();
        };



        getCommand("ebopen").setTabCompleter(openOnlyClosedCompleter);
        getCommand("ebclose").setTabCompleter(closeOnlyOpenCompleter);

        getCommand("ebschedclose").setTabCompleter(ebschedcloseCompleter);
        getCommand("ebschedopen").setTabCompleter(ebschedopenCompleter);

        getCommand("ebwhitelist").setTabCompleter(new EbWhitelistTab(this));

    }



    private ServerInfo findServer(UUID playerId, String name) {
        StateSnapshot snap = lastSnapshot.get(playerId);
        if (snap == null || snap.servers == null) return null;

        for (var si : snap.servers) {
            if (si != null && si.name != null && si.name.equalsIgnoreCase(name)) return si;
        }
        return null;
    }

    private List<String> suggestServers(Player p, java.util.function.Predicate<ServerInfo> filter, String prefix) {
        StateSnapshot snap = getLastSnapshot(p.getUniqueId());
        if (snap == null || snap.servers == null) return List.of();

        String pre = (prefix == null) ? "" : prefix.toLowerCase();

        return snap.servers.stream()
                .filter(si -> si != null && si.name != null)
                .filter(filter)
                .map(si -> si.name)
                .filter(name -> name.toLowerCase().startsWith(pre))
                .sorted()
                .toList();
    }

    private List<String> suggestOpenServers(Player p, String prefix) {
        return suggestServers(p, si -> si != null && si.online && si.open, prefix);
    }

    private List<String> suggestClosedServers(Player p, String prefix) {
        return suggestServers(p, si -> si != null && si.online && !si.open, prefix);
    }

    interface PermissionAdapter {
        boolean has(Player p, String node);
    }

    public void requestSnapshot(Player p) {
        p.sendPluginMessage(
                this,
                Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.STATE_REQUEST, null)
        );
    }



    // TODO Milestone A2: compass item + npc click triggers (we’ll add next)

    private void loadUi() {
        File f = new File(getDataFolder(), "ui.yml");
        if (!f.exists()) saveResource("ui.yml", false);
        uiCfg = YamlConfiguration.loadConfiguration(f);
    }

    public void sendConnect(Player p, String serverName) {
        p.sendPluginMessage(
                this,
                Proto.CHANNEL,
                Codec.encode(
                        Proto.PROTOCOL_VERSION,
                        Proto.CONNECT_REQUEST,
                        new ConnectRequest(serverName)
                )
        );

    }

    public boolean hasDestinations(String serverName) {
        ConfigurationSection sec = navigationCfg.getConfigurationSection("navigation.servers." + serverName + ".destinations");
        return sec != null && !sec.getKeys(false).isEmpty();
    }

    public List<String> visibleDestinationIds(String serverName) {
        if (serverName == null || serverName.isBlank()) return List.of();
        ConfigurationSection sec = navigationCfg.getConfigurationSection("navigation.servers." + serverName + ".destinations");
        if (sec == null) return List.of();
        return sec.getKeys(false).stream()
                .filter(id -> !"HIDDEN".equalsIgnoreCase(sec.getString(id + ".visibility", sec.getBoolean(id + ".visible", true) ? "PUBLIC" : "HIDDEN")))
                .toList();
    }

    public List<String> visibleDestinationIds(Player viewer, ServerInfo server) {
        if (server == null || server.name == null) return List.of();
        ConfigurationSection sec = navigationCfg.getConfigurationSection("navigation.servers." + server.name + ".destinations");
        if (sec == null) return List.of();
        return sec.getKeys(false).stream().filter(id -> {
            String visibility = sec.getString(id + ".visibility", sec.getBoolean(id + ".visible", true) ? "PUBLIC" : "HIDDEN");
            if ("HIDDEN".equalsIgnoreCase(visibility)) return false;
            if ("ACCESS_ONLY".equalsIgnoreCase(visibility)) {
                return server.worldAccess == null || server.worldAccess.getOrDefault(id, true);
            }
            return true;
        }).toList();
    }

    public String destinationWorld(String serverName, String destinationId) {
        if (serverName == null || destinationId == null) return null;
        String base = "navigation.servers." + serverName + ".destinations." + destinationId;
        return navigationCfg.getString(base + ".world", destinationId);
    }

    public void openDestinationMenu(Player p, ServerInfo server) {
        if (p == null || server == null || server.name == null) return;
        String display = server.displayName != null ? server.displayName : server.name;
        Inventory inv = Bukkit.createInventory(
                new EventBridgeDestinationMenuHolder(server.name, display, false),
                54,
                display + " Worlds"
        );
        DestinationMenuRenderer.render(inv, navigationCfg, server.name, server, false);
        p.openInventory(inv);
    }

    public void openAdminDestinationMenu(Player p, ServerInfo server) {
        if (p == null || server == null || server.name == null) return;
        String display = server.displayName != null ? server.displayName : server.name;
        Inventory inv = Bukkit.createInventory(
                new EventBridgeDestinationMenuHolder(server.name, display, true),
                54,
                "Manage Worlds: " + display
        );
        DestinationMenuRenderer.render(inv, navigationCfg, server.name, server, true, (EventBridgeDestinationMenuHolder) inv.getHolder());
        p.openInventory(inv);
    }

    public void sendDestination(Player p, String serverName, String destinationId, String worldName) {
        if (p == null || serverName == null || serverName.isBlank()) return;
        DestinationRequest req = new DestinationRequest(serverName, destinationId, worldName);
        Location here = p.getLocation();
        req.returnLocation = new ReturnLocationSnapshot(
                null,
                here.getWorld() == null ? null : here.getWorld().getName(),
                here.getX(), here.getY(), here.getZ(), here.getYaw(), here.getPitch()
        );
        p.sendPluginMessage(
                this,
                Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.DESTINATION_REQUEST, req)
        );
    }

    private void handleDestinationTeleport(Player player, DestinationRequest req) {
        if (player == null || req == null || req.server == null || req.destinationId == null) return;

        String base = "navigation.servers." + req.server + ".destinations." + req.destinationId;
        ConfigurationSection sec = navigationCfg.getConfigurationSection(base);
        if (sec == null) {
            player.sendMessage("§cThat destination is not configured on this server.");
            return;
        }

        boolean configuredOpen = sec.getBoolean("open", true);
        boolean open = req.openOverride != null ? req.openOverride : configuredOpen;
        if (!open && !player.hasPermission("eventbridge.admin")) {
            player.sendMessage("§cThat world is currently closed.");
            return;
        }

        String worldName = sec.getString("world", req.world);
        if (worldName == null || worldName.isBlank()) {
            player.sendMessage("§cThat destination has no world configured.");
            return;
        }

        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            getLogger().warning("Destination world not loaded: " + worldName + " (" + req.server + "/" + req.destinationId + ")");
            player.sendMessage("§cThat world is not currently available.");
            return;
        }

        Location target;
        if (sec.isConfigurationSection("spawn")) {
            double x = sec.getDouble("spawn.x", world.getSpawnLocation().getX());
            double y = sec.getDouble("spawn.y", world.getSpawnLocation().getY());
            double z = sec.getDouble("spawn.z", world.getSpawnLocation().getZ());
            float yaw = (float) sec.getDouble("spawn.yaw", world.getSpawnLocation().getYaw());
            float pitch = (float) sec.getDouble("spawn.pitch", world.getSpawnLocation().getPitch());
            target = new Location(world, x, y, z, yaw, pitch);
        } else {
            target = world.getSpawnLocation();
        }

        Bukkit.getScheduler().runTask(this, () -> {
            if (player.isOnline()) {
                player.teleport(target);
                String display = sec.getString("display-name", req.destinationId);
                player.sendMessage("§7Joined §b" + display + "§7.");
            }
        });
    }

    private void handleReturnLocationApply(Player player, ReturnLocationSnapshot snapshot) {
        if (player == null || snapshot == null || snapshot.world == null || snapshot.world.isBlank()) return;

        World world = Bukkit.getWorld(snapshot.world);
        if (world == null) {
            getLogger().warning("Return world not loaded for " + player.getName() + ": " + snapshot.world);
            return;
        }

        // Ignore duplicate apply packets arriving nearly simultaneously. An event runtime can
        // report completion more than once, but the player should only be restored once.
        long now = System.currentTimeMillis();
        Long previous = recentReturnApplies.put(player.getUniqueId(), now);
        if (previous != null && now - previous < 2000L) {
            return;
        }

        Location target = new Location(
                world, snapshot.x, snapshot.y, snapshot.z, snapshot.yaw, snapshot.pitch
        );

        // Wait a couple ticks after the backend switch so join/spawn handling has finished.
        // Only claim success if Bukkit actually accepted the teleport.
        Bukkit.getScheduler().runTaskLater(this, () -> attemptReturnTeleport(player, target, 0), 2L);
    }

    private void attemptReturnTeleport(Player player, Location target, int attempt) {
        if (player == null || !player.isOnline() || target == null) return;

        boolean teleported = player.teleport(target);
        if (teleported) {
            player.sendMessage("§7Returned to your last position in §b" + target.getWorld().getName() + "§7.");
            getLogger().info("Restored " + player.getName() + " to "
                    + target.getWorld().getName() + " at "
                    + target.getX() + ", " + target.getY() + ", " + target.getZ());
            return;
        }

        if (attempt < 2) {
            getLogger().warning("Return teleport was rejected for " + player.getName()
                    + "; retrying (attempt " + (attempt + 2) + ").");
            Bukkit.getScheduler().runTaskLater(this, () -> attemptReturnTeleport(player, target, attempt + 1), 5L);
        } else {
            getLogger().warning("Could not restore return location for " + player.getName()
                    + " after 3 attempts.");
            player.sendMessage("§cCould not restore your previous location; you were left at this server's spawn.");
        }
    }

    public void openAdminMenu(Player p) {
        startMenuRefresh(p); // <--- add this
        String title = uiCfg.getString("titles.admin", "EventBridge Admin");
        Inventory inv = Bukkit.createInventory(new EventBridgeAdminMenuHolder(), 54, title);
        p.openInventory(inv);

        StateSnapshot snap = lastSnapshot.get(p.getUniqueId());
        if (snap != null) {
            MenuRenderer.renderServers(inv, snap, uiCfg, navigationCfg, MenuRenderer.MenuMode.ADMIN, true, hubServerName);
        }
    }


    public void openMenuLoading(Player p) {
        String title = uiCfg.getString("titles.player", "Server Navigator");
        Inventory inv = Bukkit.createInventory(new EventBridgeMenuHolder(), 54, title);



        p.openInventory(inv);

        // Start periodic refresh
        startMenuRefresh(p);

        StateSnapshot snap = lastSnapshot.get(p.getUniqueId());
        if (snap != null) {
            MenuRenderer.renderServers(inv, snap, uiCfg, navigationCfg, MenuRenderer.MenuMode.PLAYER, p.hasPermission("eventbridge.admin"), hubServerName);
        }
    }




    private TabCompleter serverFilterCompleter(java.util.function.Predicate<ServerInfo> predicate) {
        return (sender, cmd, alias, args) -> {
            if (!(sender instanceof Player p)) return List.of();
            if (args.length != 1) return List.of();

            StateSnapshot snap = getLastSnapshot(p.getUniqueId());
            if (snap == null || snap.servers == null) return List.of();

            String prefix = args[0].toLowerCase();

            return snap.servers.stream()
                    .filter(si -> si != null && si.name != null)
                    .filter(predicate)
                    .map(si -> si.name)
                    .filter(name -> name.toLowerCase().startsWith(prefix))
                    .sorted()
                    .toList();
        };
    }


    private ServerInfo requireSnapshotOrRequest(Player p, String server) {
        ServerInfo si = findServer(p.getUniqueId(), server);
        if (si == null) {
            p.sendMessage("§7No snapshot cached yet—requesting one. Run again in a second.");
            requestSnapshot(p);
        }
        return si;
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!channel.equals(Proto.CHANNEL)) return;

        Envelope env = Codec.decode(message);
        if (env == null || env.type == null) return;

        switch (env.type) {
            case Proto.RETURN_LOCATION_CAPTURE_REQUEST -> {
                Location here = player.getLocation();
                ReturnLocationSnapshot snapshot = new ReturnLocationSnapshot(
                        null,
                        here.getWorld() == null ? null : here.getWorld().getName(),
                        here.getX(), here.getY(), here.getZ(), here.getYaw(), here.getPitch()
                );
                player.sendPluginMessage(
                        this,
                        Proto.CHANNEL,
                        Codec.encode(Proto.PROTOCOL_VERSION, Proto.RETURN_LOCATION_SNAPSHOT, snapshot)
                );
            }
            case Proto.RETURN_LOCATION_APPLY -> {
                ReturnLocationSnapshot snapshot = Codec.decodePayload(env, ReturnLocationSnapshot.class);
                handleReturnLocationApply(player, snapshot);
            }
            case Proto.DESTINATION_TELEPORT -> {
                DestinationRequest req = Codec.decodePayload(env, DestinationRequest.class);
                handleDestinationTeleport(player, req);
            }
            case Proto.EVENT_CALENDAR_SNAPSHOT -> {
                EventCalendarSnapshot snap = Codec.decodePayload(env, EventCalendarSnapshot.class);
                if (snap == null) return;

                lastCalendar.put(player.getUniqueId(), snap);

                Inventory top = player.getOpenInventory().getTopInventory();
                InventoryHolder holder = top.getHolder();

                Map<String, EventSummary> byId = new ConcurrentHashMap<>();
                if (snap.running != null) {
                    for (EventSummary ev : snap.running) {
                        if (ev != null && ev.id != null) byId.put(ev.id, ev);
                    }
                }
                if (snap.upcoming != null) {
                    for (EventSummary ev : snap.upcoming) {
                        if (ev != null && ev.id != null) byId.put(ev.id, ev);
                    }
                }
                calendarEventIndex.put(player.getUniqueId(), byId);

                if (holder instanceof EventBridgeCalendarMenuHolder) {
                    CalendarMenuRenderer.render(
                            top,
                            snap,
                            player.hasPermission("eventbridge.admin")
                    );
                }

            }
            case Proto.STATE_SNAPSHOT -> {
                StateSnapshot snap = Codec.decodePayload(env, StateSnapshot.class);
                if (snap != null) {
                    lastSnapshot.put(player.getUniqueId(), snap);
                    if (snap.navigationYaml != null) {
                        try {
                            YamlConfiguration parsed = new YamlConfiguration();
                            parsed.loadFromString(snap.navigationYaml);
                            navigationCfg = parsed;
                        } catch (org.bukkit.configuration.InvalidConfigurationException ex) {
                            getLogger().warning("Rejected invalid navigation config from Velocity: " + ex.getMessage());
                        }
                    }

                    Inventory top = player.getOpenInventory().getTopInventory();
                    InventoryHolder holder = top.getHolder();

                    if (holder instanceof EventBridgeMenuHolder) {
                        MenuRenderer.renderServers(top, snap, uiCfg, navigationCfg,
                                MenuRenderer.MenuMode.PLAYER,
                                player.hasPermission("eventbridge.admin"),
                                hubServerName
                        );
                    }

                    if (holder instanceof EventBridgeAdminMenuHolder) {
                        MenuRenderer.renderServers(top, snap, uiCfg, navigationCfg,
                                MenuRenderer.MenuMode.ADMIN,
                                true,
                                hubServerName
                        );
                    }
                }
            }

            case Proto.ADMIN_WHITELIST_LIST_SNAPSHOT -> {
                AdminWhitelistListSnapshot wl = Codec.decodePayload(env, AdminWhitelistListSnapshot.class);
                if (wl == null) return;

                Inventory top = player.getOpenInventory().getTopInventory();
                InventoryHolder holder = top.getHolder();

                // If whitelist GUI is open, render it (THIS is where the title item gets its server name)
                if (holder instanceof EventBridgeWhitelistMenuHolder) {
                    EventBridgeWhitelistMenuHolder wh = (EventBridgeWhitelistMenuHolder) holder;

                    // Prefer the actual server name coming from Velocity snapshot
                    String server = (wl.serverName != null && !wl.serverName.isBlank())
                            ? wl.serverName
                            : wh.server;

                    WhitelistMenuRenderer.render(top, wl, server);
                    return;
                }

                // Otherwise, keep your chat output (optional)
                int n = (wl.uuids == null) ? 0 : wl.uuids.size();
                player.sendMessage("§7Whitelist for §b" + wl.serverName + "§7: §f" + n);
                if (wl.uuids != null) {
                    wl.uuids.stream().limit(20).forEach(u -> player.sendMessage("§8- §7" + u));
                    if (n > 20) player.sendMessage("§8... +" + (n - 20) + " more");
                }
            }

            case Proto.SCHEDULE_SNAPSHOT -> {
                ScheduleSnapshot sched = Codec.decodePayload(env, ScheduleSnapshot.class);
                if (sched == null || sched.upcoming == null) return;

                boolean explicit = (schedChatUntil.getOrDefault(player.getUniqueId(), 0L) >= System.currentTimeMillis());
                boolean hasItems = !sched.upcoming.isEmpty();

                // If this is just background refresh and nothing is scheduled, DO NOT spam chat
                if (!explicit && !hasItems) {
                    // Still allow admin GUI refresh if you’re doing it here
                    return;
                }

                player.sendMessage("§7Upcoming actions: §f" + sched.upcoming.size());

                int shown = 0;
                long now = System.currentTimeMillis();
                for (ScheduledAction a : sched.upcoming) {
                    if (a == null) continue;
                    long inSec = Math.max(0, (a.executeAtEpochMillis - now) / 1000L);

                    String actionColor =
                            (a.action == ScheduledActionType.OPEN) ? "§a" :
                                    (a.action == ScheduledActionType.CLOSE) ? "§c" :
                                            (a.action == ScheduledActionType.KICK) ? "§6" : "§7";

                    String timeColor = (inSec <= 10) ? "§c" : (inSec <= 30) ? "§e" : "§a";
                    String serverColor = "§b";

                    player.sendMessage("§8- §7[§f" + a.id.substring(0, 8) + "§7] "
                            + actionColor + a.action
                            + " §7server " + serverColor + a.serverName
                            + " §7in " + timeColor + inSec + "s"
                            + (a.note != null && !a.note.isBlank() ? " §8(" + a.note + ")" : "")
                    );

                    if (++shown >= 10) break;
                }
            }


            case Proto.NEWSLETTER_LIST_SNAPSHOT -> {
                NewsletterListSnapshot snap = Codec.decodePayload(env, NewsletterListSnapshot.class);
                if (snap == null) return;
                Inventory top = player.getOpenInventory().getTopInventory();
                if (top.getHolder() instanceof EventBridgeMailboxHolder) {
                    MailboxMenuRenderer.render(top, snap);
                }
            }
            case Proto.NEWSLETTER_CONTENT -> {
                NewsletterContent content = Codec.decodePayload(env, NewsletterContent.class);
                if (content == null || content.pages == null) return;
                openNewsletterBook(player, content);
            }
            case Proto.ACTION_RESULT -> {
                ActionResult res = Codec.decodePayload(env, ActionResult.class);
                if (res != null) {
                    player.sendMessage((res.success ? "§a" : "§c") + res.message);
                }
            }

            case Proto.GAME_PROVIDER_LIST_SNAPSHOT -> {
                GameProviderListSnapshot snap = Codec.decodePayload(env, GameProviderListSnapshot.class);
                if (snap == null) return;

                lastProviders.put(player.getUniqueId(), snap);
                this.providerSnapshot = snap;
                Inventory top = player.getOpenInventory().getTopInventory();
                InventoryHolder holder = top.getHolder();

                if (holder instanceof EventWizardGameHolder) {
                    WizardMenuRenderer.renderGamePicker(top, snap);
                }
            }


            case Proto.EVENT_SIGNUP_STATUS_SNAPSHOT -> {
                EventSignupStatusSnapshot snap = Codec.decodePayload(env, EventSignupStatusSnapshot.class);
                if (snap == null || snap.eventId == null) return;

                signupStatusByPlayer
                        .computeIfAbsent(player.getUniqueId(), __ -> new ConcurrentHashMap<>())
                        .put(snap.eventId, snap);

                Inventory top = player.getOpenInventory().getTopInventory();
                InventoryHolder holder = top.getHolder();

                if (holder instanceof EventDetailsMenuHolder h) {
                    if (h.eventId != null && h.eventId.equals(snap.eventId)) {
                        EventSummary ev = getCalendarEvent(player, snap.eventId);
                        if (ev != null) {
                            EventDetailsMenuRenderer.render(
                                    top,
                                    ev,
                                    player.hasPermission("eventbridge.admin"),
                                    snap
                            );
                        }
                    }
                }
            }


        }
    }

    public EventSummary getCalendarEvent(Player p, String eventId) {
        Map<String, EventSummary> map = calendarEventIndex.get(p.getUniqueId());
        return map == null ? null : map.get(eventId);
    }

    public void openEventDetailsMenu(Player p, String eventId) {
        EventSummary ev = getCalendarEvent(p, eventId);
        if (ev == null) {
            p.sendMessage("§cCould not find event details.");
            return;
        }

        Inventory inv = Bukkit.createInventory(
                new EventDetailsMenuHolder(eventId),
                54,
                "Event Details"
        );

        p.openInventory(inv);
        EventSignupStatusSnapshot signup = getSignupStatus(p, eventId);
        EventDetailsMenuRenderer.render(inv, ev, p.hasPermission("eventbridge.admin"), signup);
        requestEventSignupStatus(p, eventId);
    }



    public String getPendingWhitelistAddScope(Player p) {
        return pendingWhitelistAddScope.get(p.getUniqueId());
    }

    public void beginWhitelistAdd(Player p, String server) { beginWhitelistAdd(p, server, null); }
    public void beginWhitelistAdd(Player p, String server, String destinationId) {
        pendingWhitelistAddScope.put(p.getUniqueId(), server + "\u0000" + (destinationId == null ? "" : destinationId));
    }

    public void cancelWhitelistAdd(Player p) {
        pendingWhitelistAddScope.remove(p.getUniqueId());
    }

    public void sendWhitelistModifyUuid(Player actor, String server, String uuidStr, boolean add) {
        sendWhitelistModifyUuid(actor, server, null, uuidStr, add);
    }
    public void sendWhitelistModifyUuid(Player actor, String server, String destinationId, String uuidStr, boolean add) {
        AdminWhitelistModifyRequest req = new AdminWhitelistModifyRequest();
        req.serverName = server;
        req.destinationId = destinationId;
        req.targetUuid = uuidStr;
        req.add = add;

        byte[] payload = Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_WHITELIST_MODIFY_REQUEST, req);
        actor.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    private boolean isEventBridgeGuiHolder(Object holder) {
        return holder instanceof EventBridgeMenuHolder
                || holder instanceof EventBridgeAdminMenuHolder
                || holder instanceof EventBridgeConfirmKickHolder
                || holder instanceof EventBridgeWhitelistMenuHolder; // if/when you add
    }

    public void requestEventCalendar(Player p, boolean includeUnpublished) {
        if (p == null) return;

        EventCalendarRequest req = new EventCalendarRequest(includeUnpublished);
        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.EVENT_CALENDAR_REQUEST,
                req
        );
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    public void requestGameProviders(Player p) {
        if (p == null) return;

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.GAME_PROVIDER_LIST_REQUEST,
                null
        );
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    public EventWizardSession getOrCreateWizardSession(Player p) {
        return wizardSessions.computeIfAbsent(p.getUniqueId(), id -> {
            EventWizardSession s = new EventWizardSession();
            s.expiresAtEpochMillis = System.currentTimeMillis() + 10 * 60_000L;
            return s;
        });
    }

    public void openEventWizardServerMenu(Player p) {
        Inventory inv = Bukkit.createInventory(new EventWizardServerHolder(), 54, "Create Event - Pick Server");
        p.openInventory(inv);

        StateSnapshot snap = lastSnapshot.get(p.getUniqueId());
        if (snap != null) {
            WizardMenuRenderer.renderServerPicker(inv, snap);
        }
    }

    public void openEventWizardGameMenu(Player p) {
        Inventory inv = Bukkit.createInventory(new EventWizardGameHolder(), 54, "Create Event - Pick Game");
        p.openInventory(inv);

        GameProviderListSnapshot snap = lastProviders.get(p.getUniqueId());
        if (snap != null) {
            WizardMenuRenderer.renderGamePicker(inv, snap);
        }
    }

    public EventWizardSession getWizardSession(Player p) {
        return wizardSessions.get(p.getUniqueId());
    }

    public void clearWizardSession(Player p) {
        wizardSessions.remove(p.getUniqueId());
    }

    public void sendEventCreate(Player p, EventCreateRequest req) {
        if (p == null || req == null) return;

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.EVENT_CREATE_REQUEST,
                req
        );
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    public void sendEventStart(Player p, String eventId) {
        if (p == null || eventId == null || eventId.isBlank()) return;

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.EVENT_START_REQUEST,
                new EventActionRequest(eventId)
        );
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    public void sendEventStop(Player p, String eventId) {
        if (p == null || eventId == null || eventId.isBlank()) return;

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.EVENT_STOP_REQUEST,
                new EventActionRequest(eventId)
        );
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }



    public void sendEventCancel(Player p, String eventId) {
        if (p == null || eventId == null || eventId.isBlank()) return;

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.EVENT_CANCEL_REQUEST,
                new EventActionRequest(eventId)
        );
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    public void openCalendarMenuLoading(Player p) {
        if (p == null) return;

        startMenuRefresh(p);

        Inventory inv = Bukkit.createInventory(
                new EventBridgeCalendarMenuHolder(),
                54,
                "EventBridge Calendar"
        );
        p.openInventory(inv);

        EventCalendarSnapshot snap = lastCalendar.get(p.getUniqueId());
        if (snap != null) {
            CalendarMenuRenderer.render(
                    inv,
                    snap,
                    p.hasPermission("eventbridge.admin")
            );
        }
    }

    public void openEventWizardBasicsMenu(Player p) {

        Inventory inv = Bukkit.createInventory(
                new EventWizardBasicsHolder(),
                54,
                "Create Event - Basics"
        );

        p.openInventory(inv);

        EventWizardSession session = getWizardSession(p);
        if (session != null) {
            WizardMenuRenderer.renderBasics(inv, session);
        }
    }

    public void startChatInput(Player p, String kind) {
        if (p == null || kind == null || kind.isBlank()) return;

        PendingEventChatInput pending = new PendingEventChatInput();
        pending.kind = kind;
        pending.expiresAtEpochMillis = System.currentTimeMillis() + 60_000L;

        pendingEventChat.put(p.getUniqueId(), pending);
    }

    public PendingEventChatInput getPendingEventChat(Player p) {
        if (p == null) return null;
        return pendingEventChat.get(p.getUniqueId());
    }

    public void clearPendingEventChat(Player p) {
        if (p == null) return;
        pendingEventChat.remove(p.getUniqueId());
    }

    public void openStartTimeMenu(Player p) {
        Inventory inv = Bukkit.createInventory(
                new EventWizardStartTimeHolder(),
                54,
                "Create Event - Start Time"
        );

        p.openInventory(inv);

        EventWizardSession s = getWizardSession(p);
        WizardMenuRenderer.renderStartTimePicker(inv, s);
    }

    public void openEventWizardConfirmMenu(Player p) {
        EventWizardSession s = getWizardSession(p);
        if (s == null) {
            p.sendMessage("§cNo wizard session found.");
            return;
        }

        Inventory inv = Bukkit.createInventory(
                new EventWizardConfirmHolder(),
                54,
                "Create Event - Confirm"
        );

        p.openInventory(inv);
        WizardMenuRenderer.renderConfirm(inv, s);
    }

    public void openEventWizardParamsMenu(Player p, GameProviderDescriptor provider) {
        EventWizardSession s = getWizardSession(p);
        if (s == null) {
            p.sendMessage("§cNo wizard session found.");
            return;
        }

        applyProviderDefaults(s, provider);

        Inventory inv = Bukkit.createInventory(
                new EventWizardParamsHolder(s, provider),
                54,
                "Create Event - Settings"
        );

        p.openInventory(inv);
        WizardMenuRenderer.renderProviderParams(inv, s, provider);
    }

    public void applyProviderDefaults(EventWizardSession session, GameProviderDescriptor provider) {
        if (session == null || provider == null || provider.fields == null) return;

        for (var field : provider.fields) {
            if (field == null || field.key == null || field.key.isBlank()) continue;
            if (field.defaultValue == null || field.defaultValue.isBlank()) continue;

            String existing = session.params.get(field.key);
            if (existing == null || existing.isBlank()) {
                session.params.put(field.key, field.defaultValue);
            }
        }
    }

    private GameProviderListSnapshot providerSnapshot;

    public GameProviderDescriptor findProviderDescriptor(String gameType) {
        if (providerSnapshot == null || providerSnapshot.providers == null) return null;

        for (GameProviderDescriptor gp : providerSnapshot.providers) {
            if (gp != null && gp.key != null && gp.key.equalsIgnoreCase(gameType)) {
                return gp;
            }
        }
        return null;
    }

    public void startMenuRefresh(Player p) {
        int seconds = getConfig().getInt("ui.refresh-seconds", 3);
        long ticks = seconds * 20L;

        stopMenuRefresh(p);

        int taskId = Bukkit.getScheduler().runTaskTimer(
                this,
                () -> {
                    if (!p.isOnline()) {
                        stopMenuRefresh(p);
                        return;
                    }

                    var holder = p.getOpenInventory().getTopInventory().getHolder();

                    if (holder instanceof EventBridgeMenuHolder) {
                        requestSnapshot(p);
                        return;
                    }

                    if (holder instanceof EventBridgeAdminMenuHolder) {
                        requestAdminPanel(p);
                        return;
                    }

                    if (holder instanceof EventBridgeCalendarMenuHolder) {
                        requestEventCalendar(p, p.hasPermission("eventbridge.admin"));
                        return;
                    }

                    stopMenuRefresh(p);
                },
                ticks,
                ticks
        ).getTaskId();

        refreshTasks.put(p.getUniqueId(), taskId);
    }

    public void stopMenuRefresh(Player p) {
        Integer id = refreshTasks.remove(p.getUniqueId());
        if (id != null) {
            Bukkit.getScheduler().cancelTask(id);
        }
    }

    public void setPendingEventChat(Player p, PendingEventChatInput pending) {
        if (p == null || pending == null) return;
        pendingEventChat.put(p.getUniqueId(), pending);
    }

    public void sendAdminPolicySet(Player p, String serverName, boolean open) {
        p.sendPluginMessage(
                this,
                Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_POLICY_SET,
                        new AdminPolicySetRequest(serverName, open))
        );
    }

    public void sendAdminWorldPolicySet(Player p, String serverName, String destinationId, boolean open) {
        if (p == null || serverName == null || destinationId == null) return;
        p.sendPluginMessage(
                this,
                Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_WORLD_POLICY_SET,
                        new AdminWorldPolicySetRequest(serverName, destinationId, open))
        );
    }

    // ===== Admin panel request =====
    public void requestAdminPanel(Player p) {
        if (p == null) return;
        byte[] payload = Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_PANEL_REQUEST, null);
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    public void openAdminMenuLoading(Player p) {
        if (p == null) return;
        startMenuRefresh(p);
        Inventory inv = Bukkit.createInventory(
                new EventBridgeAdminMenuHolder(),
                54,
                "EventBridge Admin"
        );
        p.openInventory(inv);
    }

    // ===== Admin: whitelist enable/disable =====
    public void sendAdminWhitelistSet(Player p, String serverName, boolean enabled) {
        sendAdminWhitelistSet(p, serverName, null, enabled);
    }
    public void sendAdminWhitelistSet(Player p, String serverName, String destinationId, boolean enabled) {
        if (p == null || serverName == null || serverName.isBlank()) return;
        AdminWhitelistToggleRequest req = new AdminWhitelistToggleRequest(serverName, destinationId, enabled);
        byte[] payload = Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_WHITELIST_SET, req);
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }

    // ===== Admin: kick request =====
    public void sendAdminKick(Player p, String serverName, String mode) {
        if (p == null) return;
        if (serverName == null || serverName.isBlank()) return;

        AdminKickRequest req = new AdminKickRequest();
        req.serverName = serverName;
        req.mode = mode; // "TO_HUB" / "DISCONNECT"

        byte[] payload = Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_KICK_REQUEST, req);
        p.sendPluginMessage(this, Proto.CHANNEL, payload);
    }






    public void openMailboxLoading(Player p) {
        Inventory inv = Bukkit.createInventory(new EventBridgeMailboxHolder(), 54, "Event Newsletter Mailbox");
        ItemStack loading = new ItemStack(org.bukkit.Material.CLOCK);
        org.bukkit.inventory.meta.ItemMeta meta = loading.getItemMeta();
        meta.setDisplayName("§eLoading mailbox...");
        loading.setItemMeta(meta);
        inv.setItem(22, loading);
        p.openInventory(inv);
    }

    public void requestNewsletterList(Player p) {
        if (p == null) return;
        p.sendPluginMessage(this, Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.NEWSLETTER_LIST_REQUEST, new Object()));
    }

    public void requestNewsletterRead(Player p, String newsletterId) {
        if (p == null || newsletterId == null || newsletterId.isBlank()) return;
        p.sendPluginMessage(this, Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.NEWSLETTER_READ_REQUEST,
                        new NewsletterReadRequest(newsletterId)));
    }

    private void sendHeldBookAsNewsletter(Player p, String[] args) {
        ItemStack held = p.getInventory().getItemInMainHand();
        if (held == null || !(held.getItemMeta() instanceof BookMeta meta)
                || (held.getType() != org.bukkit.Material.WRITTEN_BOOK && held.getType() != org.bukkit.Material.WRITABLE_BOOK)) {
            p.sendMessage("§cHold a written book or book-and-quill in your main hand first.");
            return;
        }

        // Preserve the full Adventure components from the held book.  This keeps
        // colors, decorations, hover events and click events instead of flattening
        // the pages through Bukkit's legacy String API.
        List<Component> componentPages = meta.pages();
        if (componentPages == null || componentPages.isEmpty()) {
            p.sendMessage("§cThat book has no newsletter content.");
            return;
        }

        GsonComponentSerializer serializer = GsonComponentSerializer.gson();
        List<String> pages = componentPages.stream()
                .map(serializer::serialize)
                .toList();

        String overrideTitle = null;
        if (args.length > 1) {
            overrideTitle = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
        }

        String title = overrideTitle;
        if (title == null || title.isBlank()) title = meta.getTitle();
        if (title == null || title.isBlank()) title = "Event Newsletter";

        NewsletterCreateRequest req = new NewsletterCreateRequest();
        req.title = title;
        req.author = meta.getAuthor() == null || meta.getAuthor().isBlank() ? p.getName() : meta.getAuthor();
        req.pages = new java.util.ArrayList<>(pages);
        req.richTextComponents = true;

        p.sendPluginMessage(this, Proto.CHANNEL,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.NEWSLETTER_CREATE_REQUEST, req));
        p.sendMessage("§7Sending §f" + title + "§7 to the Event Newsletter mailbox...");
    }

    private void openNewsletterBook(Player p, NewsletterContent content) {
        ItemStack book = new ItemStack(org.bukkit.Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        String title = content.title == null || content.title.isBlank() ? "Event Newsletter" : content.title;
        if (title.length() > 32) title = title.substring(0, 32);
        meta.setTitle(title);
        meta.setAuthor(content.author == null || content.author.isBlank() ? "ERRSA Events Staff" : content.author);

        if (content.richTextComponents) {
            GsonComponentSerializer serializer = GsonComponentSerializer.gson();
            try {
                List<Component> pages = content.pages.stream()
                        .map(page -> serializer.deserialize(page == null ? "{\"text\":\"\"}" : page))
                        .toList();
                meta.pages(pages);
            } catch (RuntimeException ex) {
                // Do not make a malformed stored newsletter unreadable. Fall back
                // to the legacy page strings if component JSON cannot be decoded.
                getLogger().warning("Could not decode rich newsletter '" + title + "': " + ex.getMessage());
                meta.setPages(content.pages);
            }
        } else {
            // Backward compatibility for newsletters saved before rich text support.
            meta.setPages(content.pages);
        }
        book.setItemMeta(meta);
        p.openBook(book);
    }

}
