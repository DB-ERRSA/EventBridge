package com.eventbridge.velocity;

import com.eventbridge.api.*;
import com.eventbridge.velocity.event.AddonProviderAdapter;
import com.eventbridge.common.Proto;
import com.eventbridge.common.model.*;
import com.eventbridge.common.net.Codec;
import com.eventbridge.common.net.Envelope;
import com.eventbridge.common.net.payload.*;
import com.eventbridge.common.net.payload.AdminKickRequest;
import com.eventbridge.common.net.payload.AdminPolicySetRequest;
import com.eventbridge.common.runtime.GameResult;
import com.eventbridge.common.runtime.GameSessionSnapshot;
import com.eventbridge.velocity.admin.PolicyRegistry;
import com.eventbridge.velocity.admin.ServerPolicy;
import com.eventbridge.velocity.event.*;
import com.eventbridge.velocity.event.hg.HGStatsManager;
import com.eventbridge.velocity.event.providers.HungerGamesProvider;
import com.eventbridge.velocity.event.providers.SpleefProvider;
import com.eventbridge.velocity.event.spleef.SpleefArenaConfig;
import com.eventbridge.velocity.persist.*;
import com.eventbridge.velocity.schedule.ScheduleStore;
import com.google.inject.Inject;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.connection.PostLoginEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.api.proxy.server.ServerPing;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;




@Plugin(id = "eventbridge", name = "EventBridge", version = "0.2.0-SNAPSHOT")
public final class EventBridgeVelocity implements EventBridgeApi {


    private final java.util.Map<String,String> addonOwners = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String,AddonProviderAdapter> addonAdapters = new java.util.concurrent.ConcurrentHashMap<>();

    @Override public int apiVersion(){return EventBridgeApi.API_VERSION;}

    @Override public synchronized void registerAddon(String ownerPluginId, GameAddon addon){
        if(ownerPluginId==null||ownerPluginId.isBlank()||addon==null)
            throw new IllegalArgumentException("Owner plugin ID and game add-on are required");
        if(proxy.getPluginManager().getPlugin(ownerPluginId).isEmpty())
            throw new IllegalArgumentException("Unknown Velocity plugin: "+ownerPluginId);
        String key=String.valueOf(addon.key()).toUpperCase(java.util.Locale.ROOT);
        if(!key.matches("[A-Z][A-Z0-9_]{1,39}")||addon.displayName()==null||addon.displayName().isBlank())
            throw new IllegalArgumentException("Invalid game key or display name");
        var fields=java.util.Objects.requireNonNull(addon.fields(),"Wizard fields must be supplied");
        if(fields.size()>20)throw new IllegalArgumentException("Too many wizard fields");
        var seen=new java.util.HashSet<String>();
        for(var field:fields){
            if(field==null||field.key()==null||!field.key().matches("[a-zA-Z][a-zA-Z0-9_]{0,39}")
                    ||field.label()==null||field.type()==null||!seen.add(field.key()))
                throw new IllegalArgumentException("Invalid or duplicate add-on field");
            if(field.type()==AddonField.Type.CHOICE&&(field.choices()==null||field.choices().isEmpty()))
                throw new IllegalArgumentException("CHOICE fields need options");
        }
        AddonProviderAdapter adapter=new AddonProviderAdapter(addon);
        gameProviderRegistry.register(adapter); // never replaces a built-in or another add-on
        addonOwners.put(key,ownerPluginId);
        addonAdapters.put(key,adapter);
        logger.info("Registered EventBridge game add-on {} from {}",key,ownerPluginId);
    }

    @Override public synchronized boolean unregisterAddon(String ownerPluginId,String gameKey){
        if(gameKey==null)return false;
        String key=gameKey.toUpperCase(java.util.Locale.ROOT);
        if(!java.util.Objects.equals(addonOwners.get(key),ownerPluginId))return false;
        boolean removed=gameProviderRegistry.unregister(key,addonAdapters.get(key));
        if(removed){addonOwners.remove(key);addonAdapters.remove(key);}
        return removed;
    }

    private final com.eventbridge.velocity.admin.BackendStatusRegistry backendStatusRegistry =
            new com.eventbridge.velocity.admin.BackendStatusRegistry();

    private final ProxyServer proxy;
    private final Logger logger;
    private StateStorage storage;
    private final PolicyRegistry policyRegistry = new PolicyRegistry();
    private final ScheduleStore scheduleStore = new ScheduleStore();
    private final MinecraftChannelIdentifier channel =
            MinecraftChannelIdentifier.from(Proto.CHANNEL);
    private final Map<String,Set<String>> backendWorlds = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String,Long> backendWorldTimes = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, GameSessionSnapshot> gameSessionSnapshots = new HashMap<>();
    private HGStatsManager hgStatsManager;
    private com.eventbridge.velocity.web.WebsiteSync websiteSync;
    private final EventStore eventStore = new EventStore();
    private final GameProviderRegistry gameProviderRegistry;
    private final Map<String, EventRuntimeStateSnapshot> runtimeStates = new HashMap<>();
    private final List<NewsletterContent> newsletters = new ArrayList<>();
    private final Map<UUID, Set<String>> newsletterReadByPlayer = new HashMap<>();
    private final Map<UUID, ReturnLocationSnapshot> returnLocations = new java.util.concurrent.ConcurrentHashMap<>();
    // Navigation remembers the last exact position separately for every backend/world pair.
    // This is intentionally separate from returnLocations, which is still used by the event
    // runtime's one-shot "return to where you joined the event" flow.
    private final Map<UUID, Map<String, ReturnLocationSnapshot>> worldLocations = new java.util.concurrent.ConcurrentHashMap<>();
    private String hubServerName = "survival";
    private com.eventbridge.velocity.persist.VelocityConfig config;

    private final boolean upcomingLoginMessagesEnabled = true;
    private final boolean upcomingBossbarsEnabled = true;

    private final Set<String> bossbar10MinSent = new HashSet<>();
    private final Set<String> bossbar5MinSent = new HashSet<>();

    private Optional<RegisteredServer> resolveServer(String input) {
        return PolicyRegistry.resolveServer(proxy, input);
    }

    private String policyKey(String input) {
        return policyRegistry.resolveKey(proxy, input);
    }

    private ServerPolicy policyOf(String input) {
        return policyRegistry.getByKey(policyKey(input));
    }



    @Inject
    public EventBridgeVelocity(ProxyServer proxy, Logger logger) {
        this.proxy = proxy;
        this.logger = logger;
        this.gameProviderRegistry = new GameProviderRegistry(proxy, channel);
    }

    /** Build a public-only snapshot: never publish player whitelists, IPs or unlisted private destinations. */
    @SuppressWarnings("unchecked")
    private Map<String,Object> buildWebsiteSnapshot() {
        Map<String,Object> snapshot=new LinkedHashMap<>();
        snapshot.put("schema",1);
        snapshot.put("generatedAt",java.time.Instant.now().toString());
        List<Map<String,Object>> servers=new ArrayList<>();
        Map<String,Object> configured=config==null?Map.of():config.navigationServers();
        for(RegisteredServer registered:proxy.getAllServers()){
            String id=registered.getServerInfo().getName();
            ServerPolicy pol=policyOf(id);
            Map<String,Object> item=new LinkedHashMap<>();
            item.put("id",id);item.put("name",id);
            item.put("open",pol.open && backendStatusRegistry.isOpen(id));
            item.put("whitelistEnabled",pol.whitelistEnabled);
            item.put("playerCount",registered.getPlayersConnected().size());
            List<Map<String,Object>> destinations=new ArrayList<>();
            Object raw=configured.entrySet().stream()
                    .filter(entry->entry.getKey().equalsIgnoreCase(id))
                    .map(Map.Entry::getValue).findFirst().orElse(null);
            // Velocity's navigation config is authoritative for which worlds are publicly listed.
            if(raw instanceof Map<?,?> serverCfg && serverCfg.get("destinations") instanceof Map<?,?> dests){
                for(var entry:dests.entrySet()){
                    if(!(entry.getValue() instanceof Map<?,?> world))continue;
                    String key=String.valueOf(entry.getKey());
                    String visibility=String.valueOf(world.containsKey("visibility")?world.get("visibility"):"PUBLIC").toUpperCase(java.util.Locale.ROOT);
                    if("PRIVATE".equals(visibility))continue;
                    String name=String.valueOf(world.containsKey("display-name")?world.get("display-name"):key);
                    String actualWorld=String.valueOf(world.containsKey("world")?world.get("world"):key);
                    boolean defaultOpen=!Boolean.FALSE.equals(world.get("open"));
                    boolean alwaysOpen=config!=null&&config.protectedWorld(id,key,"always-open");
                    boolean alwaysPublic=config!=null&&config.protectedWorld(id,key,"always-public");
                    String normalizedKey=key.toLowerCase(java.util.Locale.ROOT);
                    boolean open=alwaysOpen || pol.destinationOpenOverrides.getOrDefault(normalizedKey,defaultOpen);
                    boolean gated=!alwaysPublic && (pol.destinationWhitelistEnabled.getOrDefault(normalizedKey,false)
                            || "ACCESS_ONLY".equals(visibility));
                    Map<String,Object> worldItem=new LinkedHashMap<>();
                    worldItem.put("id",key);worldItem.put("name",name);worldItem.put("world",actualWorld);
                    worldItem.put("open",open);worldItem.put("visibility",visibility);
                    worldItem.put("whitelistEnabled",gated);
                    worldItem.put("status",!Boolean.TRUE.equals(item.get("open"))?"Server closed":
                            !open?"Closed":gated?"Restricted":"Open");
                    destinations.add(worldItem);
                }
            }
            Set<String> loaded=backendWorlds.get(id.toLowerCase(java.util.Locale.ROOT));
            boolean recent=loaded!=null && System.currentTimeMillis()-backendWorldTimes.getOrDefault(
                    id.toLowerCase(java.util.Locale.ROOT),0L)<120000L;
            if(recent){
                for(Map<String,Object> world:destinations){
                    boolean present=loaded.contains(String.valueOf(world.get("world")).toLowerCase(java.util.Locale.ROOT));
                    world.put("loaded",present);
                    if(!present)world.put("status","Unavailable");
                }
                // Explicit opt-in only: avoid accidentally publishing staff-only Bukkit worlds.
                if(config!=null && config.getBoolean("website-sync.include-unconfigured-worlds",false)){
                    Set<String> configuredNames=new HashSet<>();
                    // Include PRIVATE config worlds too; enabling discovery must never leak them.
                    if(raw instanceof Map<?,?> serverCfg && serverCfg.get("destinations") instanceof Map<?,?> allDests){
                        for(var configuredDest:allDests.entrySet()){
                            if(configuredDest.getValue() instanceof Map<?,?> val){
                                Object world=val.containsKey("world")?val.get("world"):configuredDest.getKey();
                                configuredNames.add(String.valueOf(world).toLowerCase(java.util.Locale.ROOT));
                            }
                        }
                    }
                    for(Map<String,Object> dest:destinations)configuredNames.add(
                            String.valueOf(dest.get("world")).toLowerCase(java.util.Locale.ROOT));
                    for(String worldName:loaded){
                        if(configuredNames.contains(worldName))continue;
                        Map<String,Object> unlisted=new LinkedHashMap<>();
                        unlisted.put("id",worldName);unlisted.put("name",worldName);
                        unlisted.put("world",worldName);unlisted.put("loaded",true);
                        unlisted.put("open",false);unlisted.put("visibility","UNLISTED");
                        unlisted.put("status","Not in navigator");
                        destinations.add(unlisted);
                    }
                }
            }
            item.put("worlds",destinations);
            servers.add(item);
        }
        servers.sort(Comparator.comparing(m->String.valueOf(m.get("id"))));
        snapshot.put("servers",servers);
        List<Map<String,Object>> events=new ArrayList<>();
        List<NewsletterContent> mail;
        synchronized(stateLock){
            for(EventDefinition def:eventStore.sortedAll()){
                if(!def.publishToPlayers||def.status==EventStatus.CANCELLED)continue;
                Map<String,Object> e=new LinkedHashMap<>();
                e.put("id",def.id);e.put("name",def.name);e.put("serverName",def.serverName);
                e.put("gameType",def.gameType);e.put("description",def.description);
                e.put("startEpochMillis",def.startEpochMillis);e.put("endEpochMillis",def.endEpochMillis);
                e.put("status",def.status==null?"UNKNOWN":def.status.name());
                e.put("publishToPlayers",true);e.put("signupEnabled",def.signupEnabled);
                e.put("signupCap",def.signupCap);
                e.put("signedUpCount",def.signedUpPlayers==null?0:def.signedUpPlayers.size());
                events.add(e);
            }
            mail=new ArrayList<>(newsletters);
        }
        snapshot.put("events",events);
        // Newsletters are already public mailbox posts. Include the pages for website reading.
        snapshot.put("newsletters",mail);
        return snapshot;
    }

    private boolean requireAdmin(Player p) {
        if (p.hasPermission("eventbridge.admin")) return true;
        sendResult(p, false, "No permission.");
        return false;
    }


    @Subscribe
    public void onInit(ProxyInitializeEvent e) {
        proxy.getChannelRegistrar().register(channel);

        Path dataDir = Path.of("plugins", "eventbridge");
        HungerGamesProvider.loadHgConfig(dataDir);
        SpleefArenaConfig.load(dataDir);
        hgStatsManager = new HGStatsManager(dataDir, logger);
        hgStatsManager.load();
        storage = new StateStorage(dataDir, logger);
        loadState();

        // CONFIG
        try {
            config = new VelocityConfig(dataDir);
            config.ensureDefaultExists();
            config.load();
            if (config.forceProtectedWorldDefaults()) {
                config.save();
                logger.info("Updated protected world defaults in config.yml.");
            }
            reconcileProtectedPolicies();
            hubServerName = config.getString("kick.hub-server", "survival");
            logger.info("Hub server set to: " + hubServerName);
        } catch (Exception ex) {
            logger.error("Failed to load config.yml; using default hub=survival", ex);
            hubServerName = "survival";
        }

        proxy.getScheduler().buildTask(this, this::tickScheduler)
                .repeat(1, java.util.concurrent.TimeUnit.SECONDS)
                .schedule();

        String syncUrl=config==null?"":config.getString("website-sync.url", "");
        String syncSecret=config==null?"":config.getString("website-sync.secret", "");
        if(!syncUrl.isBlank()&&!syncSecret.isBlank()) {
            try {
                websiteSync=new com.eventbridge.velocity.web.WebsiteSync(proxy, logger, syncUrl, syncSecret);
                proxy.getScheduler().buildTask(this, () -> websiteSync.publish(buildWebsiteSnapshot()))
                        .delay(2, TimeUnit.SECONDS).repeat(20, TimeUnit.SECONDS).schedule();
                logger.info("EventBridge website sync enabled (20-second updates).");
            } catch(IllegalArgumentException ex){logger.error("EventBridge website sync disabled: {}",ex.getMessage());}
        } else logger.info("EventBridge website sync disabled. Configure website-sync.url and website-sync.secret to enable.");



        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("hgstats").build(),
                new SimpleCommand() {
                    @Override
                    public void execute(Invocation invocation) {
                        if (!(invocation.source() instanceof Player p)) {
                            invocation.source().sendMessage(Component.text("Players only."));
                            return;
                        }

                        if (hgStatsManager == null) {
                            p.sendMessage(Component.text("§cHG stats are not loaded."));
                            return;
                        }

                        p.sendMessage(Component.text(hgStatsManager.formatStats(p.getUniqueId())));
                    }
                }
        );

        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("hgleaderboard")
                        .aliases("hglb")
                        .build(),
                new SimpleCommand() {
                    private final java.util.List<String> STATS = java.util.List.of(
                            "wins",
                            "kills",
                            "kd",
                            "games",
                            "best",
                            "deaths"
                    );

                    @Override
                    public void execute(Invocation invocation) {
                        if (hgStatsManager == null) {
                            invocation.source().sendMessage(Component.text("§cHG stats are not loaded."));
                            return;
                        }

                        String stat = "wins";
                        int limit = 10;

                        String[] args = invocation.arguments();

                        if (args.length >= 1) {
                            stat = args[0];
                        }

                        if (args.length >= 2) {
                            try {
                                limit = Math.max(1, Math.min(20, Integer.parseInt(args[1])));
                            } catch (NumberFormatException ignored) {
                                limit = 10;
                            }
                        }

                        invocation.source().sendMessage(
                                Component.text(hgStatsManager.formatLeaderboard(stat, limit))
                        );
                    }

                    @Override
                    public java.util.List<String> suggest(Invocation invocation) {
                        String[] args = invocation.arguments();

                        if (args.length == 0) {
                            return STATS;
                        }

                        if (args.length == 1) {
                            String partial = args[0].toLowerCase();

                            return STATS.stream()
                                    .filter(s -> s.startsWith(partial))
                                    .toList();
                        }

                        if (args.length == 2) {
                            return java.util.List.of("5", "10", "15", "20");
                        }

                        return java.util.List.of();
                    }
                }
        );


        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("eventsignup")
                        .aliases("esignup")
                        .build(),
                new SimpleCommand() {
                    @Override
                    public void execute(Invocation invocation) {
                        if (!(invocation.source() instanceof Player p)) {
                            invocation.source().sendMessage(Component.text("Players only."));
                            return;
                        }

                        String[] args = invocation.arguments();

                        if (args.length < 1 || args[0].isBlank()) {
                            p.sendMessage(Component.text("§cUsage: /eventsignup <eventId>"));
                            return;
                        }

                        handleEventSignupCommand(p, args[0]);
                    }

                    @Override
                    public List<String> suggest(Invocation invocation) {
                        String[] args = invocation.arguments();

                        if (args.length > 1) return List.of();

                        String prefix = args.length == 0 ? "" : args[0].toLowerCase();

                        synchronized (stateLock) {
                            return eventStore.upcomingPublished().stream()
                                    .filter(ev -> ev != null && ev.id != null)
                                    .filter(ev -> ev.signupEnabled)
                                    .filter(ev -> ev.id.toLowerCase().startsWith(prefix)
                                            || (ev.name != null && ev.name.toLowerCase().startsWith(prefix)))
                                    .map(ev -> ev.id)
                                    .toList();
                        }
                    }
                }
        );

    }

    private final Object stateLock = new Object();

    @Subscribe
    public void onPostLogin(PostLoginEvent e) {
        Player p = e.getPlayer();

        proxy.getScheduler().buildTask(this, () -> {
            sendUpcomingEventsOnLogin(p);
            sendNewsletterLoginNotice(p);
        }).delay(2, TimeUnit.SECONDS).schedule();
    }
    private void handleEventSignupCommand(Player player, String eventId) {
        if (eventId.equalsIgnoreCase("next")) {
            EventDefinition next = nextPublicSignupEvent();

            if (next == null) {
                player.sendMessage(Component.text("§cNo upcoming public signup event found."));
                return;
            }

            eventId = next.id;
        }

        if (player == null || eventId == null || eventId.isBlank()) return;

        synchronized (stateLock) {
            EventDefinition def = eventStore.get(eventId);

            if (def == null) {
                player.sendMessage(Component.text("§cUnknown event."));
                return;
            }

            if (!def.signupEnabled) {
                player.sendMessage(Component.text("§cSignups are not enabled for this event."));
                return;
            }

            if (def.signupCloseEpochMillis > 0L
                    && System.currentTimeMillis() >= def.signupCloseEpochMillis) {
                player.sendMessage(Component.text("§cSignups are closed for this event."));
                return;
            }

            if (def.status != EventStatus.SCHEDULED && def.status != EventStatus.PAUSED) {
                player.sendMessage(Component.text("§cThis event is no longer accepting signups."));
                return;
            }

            if (def.signedUpPlayers == null) {
                def.signedUpPlayers = new HashSet<>();
            }

            if (def.signedUpPlayers.contains(player.getUniqueId())) {
                def.signedUpPlayers.remove(player.getUniqueId());
                player.sendMessage(Component.text("§eYou left signup for §f" + safe(def.name) + "§e."));
            } else {
                if (def.signupCap != null
                        && def.signupCap > 0
                        && def.signedUpPlayers.size() >= def.signupCap) {
                    player.sendMessage(Component.text("§cThis event is full."));
                    return;
                }

                def.signedUpPlayers.add(player.getUniqueId());
                player.sendMessage(Component.text("§aSigned up for §f" + safe(def.name) + "§a."));
            }

            saveState();
        }

        broadcastCalendarAndStateRefresh();
    }

    private EventDefinition nextPublicSignupEvent() {
        long now = System.currentTimeMillis();

        return eventStore.sortedAll().stream()
                .filter(def -> def != null)
                .filter(def -> def.id != null)
                .filter(def -> def.publishToPlayers)
                .filter(def -> def.signupEnabled)
                .filter(def -> def.startEpochMillis > now)
                .filter(def -> def.status == EventStatus.SCHEDULED || def.status == EventStatus.PAUSED)
                .min(Comparator.comparingLong(def -> def.startEpochMillis))
                .orElse(null);
    }

    private void sendUpcomingEventsOnLogin(Player p) {
        if (!upcomingLoginMessagesEnabled) return;
        if (p == null || !p.isActive()) return;

        long now = System.currentTimeMillis();

        List<EventSummary> upcoming;

        synchronized (stateLock) {
            upcoming = eventStore.upcomingPublished().stream()
                    .filter(def -> def != null)
                    .filter(def -> def.signupEnabled)
                    .filter(def -> def.status == EventStatus.SCHEDULED || def.status == EventStatus.PAUSED)
                    .filter(def -> def.startEpochMillis > now)
                    .sorted(Comparator.comparingLong(def -> def.startEpochMillis))
                    .limit(5)
                    .toList();
        }

        if (upcoming.isEmpty()) return;

        p.sendMessage(Component.text("§d[EventBridge] §fUpcoming events available for signup:"));

        for (EventSummary def : upcoming) {
            long minutes = Math.max(1, (def.startEpochMillis - now) / 60_000L);

            Component signupButton = Component.text(" §a§l[SIGN UP]")
                    .clickEvent(ClickEvent.runCommand("/eventsignup " + def.id))
                    .hoverEvent(HoverEvent.showText(Component.text("Click to sign up for " + safe(def.name))));

            p.sendMessage(Component.text("§7• §f" + safe(def.name)
                            + " §7in §e" + minutes + "m"
                            + " §7on §b" + def.serverName)
                    .append(signupButton));
        }

        p.sendMessage(Component.text("§7Use §f/eventsignup next §7or the Event Calendar to join."));
    }

    private void tickScheduler() {
        synchronized (stateLock) {
            long now = System.currentTimeMillis();
            List<ScheduledAction> upcoming = scheduleStore.upcomingSorted();

            for (ScheduledAction a : upcoming) {
                if (a == null) continue;
                if (a.executeAtEpochMillis > now) break;

                executeScheduledAction(a);
                scheduleStore.deleteById(a.id);
            }

            tickEvents();

            var announcements = HungerGamesProvider.matchManager().tickMatches();
            for (String msg : announcements) {
                proxy.getAllPlayers().forEach(p ->
                        p.sendMessage(net.kyori.adventure.text.Component.text(msg))
                );
            }

            saveState();
        }
    }

    private void broadcastCalendarAndStateRefresh() {
        for (Player p : proxy.getAllPlayers()) {
            try {
                sendSnapshot(p);

                EventCalendarSnapshot snap = new EventCalendarSnapshot(
                        p.hasPermission("eventbridge.admin") ? eventStore.runningAll() : eventStore.runningPublished(),
                        p.hasPermission("eventbridge.admin") ? eventStore.upcomingAll() : eventStore.upcomingPublished(),
                        System.currentTimeMillis()
                );

                applyRuntimeState(snap.running);
                applyRuntimeState(snap.upcoming);

                p.getCurrentServer().ifPresent(conn ->
                        conn.sendPluginMessage(
                                channel,
                                Codec.encode(Proto.PROTOCOL_VERSION, Proto.EVENT_CALENDAR_SNAPSHOT, snap)
                        )
                );
            } catch (Exception ex) {
                logger.warn("Failed to refresh UI for player {}", p.getUsername(), ex);
            }
        }
    }

    private int parseIntParam(Map<String, String> params, String key, int fallback) {
        if (params == null || key == null) return fallback;

        String raw = params.get(key);
        if (raw == null || raw.isBlank()) return fallback;

        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private void sendHgStart(EventDefinition def) {
        if (def == null || def.params == null) return;
        if (def.gameType == null || !def.gameType.equalsIgnoreCase("HUNGER_GAMES")) return;

        String arenaId = def.params.getOrDefault("arenaId", "test_arena");
        String rulesetId = def.params.getOrDefault("rulesetId", "standard");

        boolean chestRefillEnabled = Boolean.parseBoolean(
                def.params.getOrDefault("chestRefillEnabled", "true")
        );

        int chestRefillDelaySeconds;
        try {
            chestRefillDelaySeconds = Integer.parseInt(
                    def.params.getOrDefault("chestRefillDelaySeconds", "300")
            );
        } catch (NumberFormatException ex) {
            chestRefillDelaySeconds = 300;
        }

        boolean deathmatchEnabled = Boolean.parseBoolean(
                def.params.getOrDefault("deathmatchEnabled", "true")
        );

        int deathmatchDelaySeconds;
        try {
            deathmatchDelaySeconds = Integer.parseInt(
                    def.params.getOrDefault("deathmatchDelaySeconds", "900")
            );
        } catch (NumberFormatException ex) {
            deathmatchDelaySeconds = 900;
        }

        Set<UUID> participants = def.signedUpPlayers == null
                ? java.util.Set.of()
                : new java.util.HashSet<>(def.signedUpPlayers);

        HGStartRequest req = new HGStartRequest(
                def.id,
                arenaId,
                rulesetId,
                participants,
                parseIntParam(def.params, "countdownSeconds", 10),
                parseIntParam(def.params, "graceSeconds", 30),
                chestRefillEnabled,
                chestRefillDelaySeconds,
                deathmatchEnabled,
                deathmatchDelaySeconds,
                def.params.getOrDefault("lootTier", "standard")
        );

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.HG_START,
                req
        );

        proxy.getServer(def.serverName).ifPresent(server -> {


            server.getPlayersConnected().stream().findFirst().ifPresent(p ->
                    p.getCurrentServer().ifPresent(conn -> {
                        conn.sendPluginMessage(channel, payload);
                    })
            );
        });
    }

    private void sendSpleefStart(EventDefinition def) {
        if (def == null || def.params == null) return;
        if (def.gameType == null || !def.gameType.equalsIgnoreCase("SPLEEF")) return;

        String arenaId = def.params.getOrDefault("arenaId", "spleef");

        Set<UUID> participants = def.signedUpPlayers == null
                ? Set.of()
                : new HashSet<>(def.signedUpPlayers);

        SpleefStartRequest req = new SpleefStartRequest(
                def.id,
                arenaId,
                participants,
                parseIntParam(def.params, "countdownSeconds", 10),
                parseIntParam(def.params, "deathY", -59)
        );

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.SPLEEF_START,
                req
        );

        proxy.getServer(def.serverName).ifPresent(server -> {
            server.getPlayersConnected().stream().findFirst().ifPresent(p ->
                    p.getCurrentServer().ifPresent(conn -> conn.sendPluginMessage(channel, payload))
            );
        });
    }



    private void sendGameStartWhenPlayersArrive(EventDefinition def) {
        if (def == null || def.gameType == null) return;

        if (def.gameType.equalsIgnoreCase("HUNGER_GAMES")) {
            sendHgStartWhenPlayersArrive(def);
            return;
        }

        if (def.gameType.equalsIgnoreCase("SPLEEF")) {
            sendSpleefStartWhenPlayersArrive(def);
        }
    }

    private void sendSpleefStartWhenPlayersArrive(EventDefinition def) {
        if (def == null || def.params == null) return;
        if (def.gameType == null || !def.gameType.equalsIgnoreCase("SPLEEF")) return;

        final int[] attempts = {0};
        final int maxAttempts = 60;

        proxy.getScheduler().buildTask(this, new Runnable() {
            @Override
            public void run() {
                attempts[0]++;

                Optional<RegisteredServer> opt = proxy.getServer(def.serverName);
                if (opt.isEmpty()) {
                    logger.warn("[Spleef DEBUG] Target server {} not found for SPLEEF_START", def.serverName);
                    return;
                }

                RegisteredServer server = opt.get();

                Set<UUID> expected = def.signedUpPlayers == null
                        ? Set.of()
                        : new HashSet<>(def.signedUpPlayers);

                if (expected.size() < 2) {
                    logger.warn("[Spleef DEBUG] Not sending SPLEEF_START for event {}: fewer than 2 signed-up players.", def.id);
                    return;
                }

                long connectedSignedUp = server.getPlayersConnected().stream()
                        .filter(p -> expected.contains(p.getUniqueId()))
                        .count();

                if (connectedSignedUp < expected.size()) {
                    if (attempts[0] >= maxAttempts) {
                        logger.warn("[Spleef DEBUG] Giving up on SPLEEF_START for event {} after {} attempts. connectedSignedUp={}/{}",
                                def.id, attempts[0], connectedSignedUp, expected.size());
                        return;
                    }

                    proxy.getScheduler().buildTask(EventBridgeVelocity.this, this)
                            .delay(1, TimeUnit.SECONDS)
                            .schedule();
                    return;
                }

                logger.info("[Spleef DEBUG] All signed-up players arrived for event {}. Sending SPLEEF_START.", def.id);
                sendSpleefStart(def);
            }
        }).delay(1, TimeUnit.SECONDS).schedule();
    }


    private void sendHgStartWhenPlayersArrive(EventDefinition def) {
        if (def == null || def.params == null) return;
        if (def.gameType == null || !def.gameType.equalsIgnoreCase("HUNGER_GAMES")) return;

        final int[] attempts = {0};
        final int maxAttempts = 60;

        proxy.getScheduler().buildTask(this, new Runnable() {
            @Override
            public void run() {
                attempts[0]++;

                Optional<RegisteredServer> opt = proxy.getServer(def.serverName);
                if (opt.isEmpty()) {
                    logger.warn("[HG DEBUG] Target server {} not found for HG_START", def.serverName);
                    return;
                }

                RegisteredServer server = opt.get();

                Set<UUID> expected = def.signedUpPlayers == null
                        ? Set.of()
                        : new HashSet<>(def.signedUpPlayers);

                if (expected.size() < 2) {
                    logger.warn("[HG DEBUG] Not sending HG_START for event {}: fewer than 2 signed-up players.",
                            def.id);
                    return;
                }

                long connectedSignedUp = server.getPlayersConnected().stream()
                        .filter(p -> expected.contains(p.getUniqueId()))
                        .count();

                if (connectedSignedUp < expected.size()) {
                    if (attempts[0] >= maxAttempts) {
                        logger.warn("[HG DEBUG] Giving up on HG_START for event {} after {} attempts. connectedSignedUp={}/{}",
                                def.id,
                                attempts[0],
                                connectedSignedUp,
                                expected.size()
                        );
                        return;
                    }

                    logger.info("[HG DEBUG] Waiting for signed-up players for event {}. connectedSignedUp={}/{} attempt={}/{}",
                            def.id,
                            connectedSignedUp,
                            expected.size(),
                            attempts[0],
                            maxAttempts
                    );

                    proxy.getScheduler().buildTask(EventBridgeVelocity.this, this)
                            .delay(1, TimeUnit.SECONDS)
                            .schedule();
                    return;
                }

                logger.info("[HG DEBUG] All signed-up players arrived for event {}. Sending HG_START.", def.id);
                sendHgStart(def);
            }
        }).delay(1, TimeUnit.SECONDS).schedule();
    }

    private void executeScheduledAction(ScheduledAction a) {
        if (a.action == null || a.serverName == null) return;

        String server = a.serverName;
        String key = policyKey(server);
        switch (a.action) {
            case OPEN -> policyRegistry.getByKey(key).open = true;
            case CLOSE -> {
                if (config == null || !config.protectedServer(key, "always-open")) {
                    policyRegistry.getByKey(key).open = false;
                } else {
                    logger.info("Skipped scheduled CLOSE for protected server {}", key);
                }
            }
            case KICK -> kickNonAdminPlayersFromServer(server, a.kickMode, null);
        }
        logger.info("Policy now: {} open={}", a.serverName, policyRegistry.get(a.serverName).open);

        // Optional: broadcast fresh snapshots to any admin currently online
        broadcastAdminRefresh();
    }


    private void broadcastAdminRefresh() {
        // Later: track "admins with GUI open"
        // For now, just refresh anyone online who has the permission check passing (placeholder)
        for (Player p : proxy.getAllPlayers()) {
            // TODO isAdmin(p)
            // if (isAdmin(p)) sendAdminPanel(p);
        }
    }


    private void loadState() {


        PersistedState st = storage.load();
        if (st == null) {
            logger.info("No persisted state found (fresh start).");
            return;
        }

        if (st.events != null) {
            for (PersistedEventDefinition pe : st.events) {
                try {
                    EventDefinition def = new EventDefinition();
                    def.id = pe.id;
                    def.name = pe.name;
                    def.serverName = pe.serverName;
                    def.gameType = pe.gameType;
                    def.startEpochMillis = pe.startEpochMillis;
                    def.endEpochMillis = pe.endEpochMillis;
                    def.params = pe.params;
                    def.publishToPlayers = pe.publishToPlayers;
                    def.status = EventStatus.valueOf(pe.status);
                    def.description = pe.description;
                    def.createdEpochMillis = pe.createdEpochMillis;
                    def.createdBy = pe.createdBy;
                    eventStore.put(def);
                } catch (Exception ex) {
                    logger.warn("Skipping bad persisted event: {}", pe != null ? pe.id : "null", ex);
                }
            }
        }

        if (st.eventPolicyOverrides != null) {
            for (PersistedEventPolicyOverride po : st.eventPolicyOverrides) {
                if (po == null || po.serverName == null) continue;

                EventPolicyOverride ov = new EventPolicyOverride(
                        po.eventId,
                        po.serverName,
                        po.previousOpen,
                        po.previousWhitelistEnabled
                );
                eventStore.putPolicyOverride(ov);
            }
        }

        if (st.policies != null) {
            st.policies.forEach((server, pol) -> {
                var policy = policyRegistry.get(server);

                policy.open = pol.open;

                // NEW
                policy.whitelistEnabled = pol.whitelistEnabled;

                // whitelist optional
                policy.whitelist.clear();
                if (pol.whitelist != null) {
                    for (String s : pol.whitelist) {
                        try { policy.whitelist.add(UUID.fromString(s)); } catch (Exception ignored) {}
                    }
                }

                // NEW: bypass optional
                policy.bypass.clear();
                if (pol.bypass != null) {
                    for (String s : pol.bypass) {
                        try { policy.bypass.add(UUID.fromString(s)); } catch (Exception ignored) {}
                    }
                }

                policy.destinationOpenOverrides.clear();
                if (pol.destinationOpenOverrides != null) policy.destinationOpenOverrides.putAll(pol.destinationOpenOverrides);

                policy.destinationWhitelistEnabled.clear();
                if (pol.destinationWhitelistEnabled != null) policy.destinationWhitelistEnabled.putAll(pol.destinationWhitelistEnabled);

                policy.destinationWhitelists.clear();
                if (pol.destinationWhitelists != null) {
                    pol.destinationWhitelists.forEach((destinationId, entries) -> {
                        Set<UUID> set = policy.destinationWhitelist(destinationId);
                        if (entries != null) for (String entry : entries) {
                            try { set.add(UUID.fromString(entry)); } catch (Exception ignored) {}
                        }
                    });
                }
            });
        }

        // scheduled actions (if you already have ScheduleStore storing ScheduledAction)
        if (st.scheduled != null) {
            for (PersistedScheduledAction psa : st.scheduled) {
                try {
                    com.eventbridge.common.model.ScheduledAction a =
                            new com.eventbridge.common.model.ScheduledAction();

                    a.id = psa.id;
                    a.serverName = psa.serverName;
                    a.action = com.eventbridge.common.model.ScheduledActionType.valueOf(psa.action);
                    a.executeAtEpochMillis = psa.executeAtEpochMillis;
                    a.note = psa.note;

                    if (psa.createdBy != null) {
                        try { a.createdBy = UUID.fromString(psa.createdBy); } catch (Exception ignored) {}
                    }
                    if (psa.kickMode != null) {
                        try { a.kickMode = com.eventbridge.common.model.KickMode.valueOf(psa.kickMode); } catch (Exception ignored) {}
                    }

                    scheduleStore.add(a);
                } catch (Exception ex) {
                    logger.warn("Skipping bad scheduled action in save file: {}", psa.id, ex);
                }
            }
        }

        newsletters.clear();
        if (st.newsletters != null) {
            newsletters.addAll(st.newsletters);
            newsletters.sort(Comparator.comparingLong((NewsletterContent n) -> n.sentEpochMillis).reversed());
        }

        newsletterReadByPlayer.clear();
        if (st.newsletterReadByPlayer != null) {
            st.newsletterReadByPlayer.forEach((uuidText, ids) -> {
                try {
                    UUID uuid = UUID.fromString(uuidText);
                    newsletterReadByPlayer.put(uuid, ids == null ? new HashSet<>() : new HashSet<>(ids));
                } catch (Exception ignored) {}
            });
        }

        logger.info("Loaded persisted EventBridge state.");
    }


    /** Separate server and world rules: protecting a server does not protect all its worlds. */
    private void reconcileProtectedPolicies() {
        if (config == null) return;
        boolean changed = false;
        for (var registered : proxy.getAllServers()) {
            String server = registered.getServerInfo().getName();
            ServerPolicy policy = policyOf(server);
            if (config.protectedServer(server, "always-open") && !policy.open) {
                policy.open = true;
                changed = true;
            }
            if (config.protectedServer(server, "always-public") && policy.whitelistEnabled) {
                policy.whitelistEnabled = false;
                changed = true;
            }
        }
        for (var entry : config.protectedWorlds().entrySet()) {
            String server = entry.getKey();
            if (!(entry.getValue() instanceof Map<?, ?> destinations)) continue;
            ServerPolicy policy = policyOf(server);
            for (var destinationEntry : destinations.entrySet()) {
                String destination = String.valueOf(destinationEntry.getKey());
                if (config.protectedWorld(server, destination, "always-open")
                        && !Boolean.TRUE.equals(policy.destinationOpenOverrides.get(destination))) {
                    policy.destinationOpenOverrides.put(destination, true);
                    changed = true;
                }
                if (config.protectedWorld(server, destination, "always-public")
                        && Boolean.TRUE.equals(policy.destinationWhitelistEnabled.get(destination))) {
                    policy.destinationWhitelistEnabled.put(destination, false);
                    changed = true;
                }
            }
        }
        if (changed) {
            saveState();
            logger.info("Reconciled protected server/world states and saved state.json.");
        }
    }

    private void saveState() {
        PersistedState st = new PersistedState();

        // policies
        Map<String, PersistedPolicy> pols = new HashMap<>();
        // We don’t have a direct “all policies” accessor, so add one (below) OR keep a local map.
        // Easiest: add a method in PolicyRegistry to expose a snapshot.
        policyRegistry.snapshot().forEach((name, policy) -> {
            PersistedPolicy pp = new PersistedPolicy();

            pp.open = policy.open;

            // NEW
            pp.whitelistEnabled = policy.whitelistEnabled;

            pp.whitelist = policy.whitelist.stream().map(UUID::toString).toList();

            // NEW
            pp.bypass = policy.bypass.stream().map(UUID::toString).toList();
            pp.destinationOpenOverrides = new HashMap<>(policy.destinationOpenOverrides);
            pp.destinationWhitelistEnabled = new HashMap<>(policy.destinationWhitelistEnabled);
            pp.destinationWhitelists = new HashMap<>();
            policy.destinationWhitelists.forEach((destinationId, entries) ->
                    pp.destinationWhitelists.put(destinationId, entries.stream().map(UUID::toString).sorted().toList()));

            pols.put(name, pp);
        });
        st.policies = pols;

        // scheduled actions
        st.scheduled = scheduleStore.upcomingSorted().stream().map(a -> {
            PersistedScheduledAction psa = new PersistedScheduledAction();
            psa.id = a.id;
            psa.serverName = a.serverName;
            psa.action = (a.action == null) ? null : a.action.name();
            psa.executeAtEpochMillis = a.executeAtEpochMillis;
            psa.createdBy = (a.createdBy == null) ? null : a.createdBy.toString();
            psa.note = a.note;
            psa.kickMode = (a.kickMode == null) ? null : a.kickMode.name();
            return psa;
        }).toList();

        st.events = eventStore.sortedAll().stream().map(def -> {
            PersistedEventDefinition pe = new PersistedEventDefinition();
            pe.id = def.id;
            pe.name = def.name;
            pe.serverName = def.serverName;
            pe.gameType = def.gameType;
            pe.startEpochMillis = def.startEpochMillis;
            pe.endEpochMillis = def.endEpochMillis;
            pe.params = def.params;
            pe.publishToPlayers = def.publishToPlayers;
            pe.description = def.description;
            pe.status = def.status == null ? null : def.status.name();
            pe.createdEpochMillis = def.createdEpochMillis;
            pe.createdBy = def.createdBy;
            return pe;
        }).toList();

        st.eventPolicyOverrides = eventStore.policyOverrides().stream().map(ov -> {
            PersistedEventPolicyOverride po = new PersistedEventPolicyOverride();
            po.eventId = ov.eventId;
            po.serverName = ov.serverName;
            po.previousOpen = ov.previousOpen;
            po.previousWhitelistEnabled = ov.previousWhitelistEnabled;
            return po;
        }).toList();

        st.newsletters = new ArrayList<>(newsletters);
        Map<String, List<String>> newsletterReads = new HashMap<>();
        newsletterReadByPlayer.forEach((uuid, ids) -> newsletterReads.put(uuid.toString(), new ArrayList<>(ids)));
        st.newsletterReadByPlayer = newsletterReads;

        storage.save(st);
    }



    private void tickEvents() {
        long now = System.currentTimeMillis();
        boolean changed = false;

        for (EventDefinition def : eventStore.sortedAll()) {
            if (def == null) continue;
            if (def.status != EventStatus.SCHEDULED) continue;
            if (def.startEpochMillis <= 0L) continue;

            maybeBroadcastSignupWarning(def, now);
            maybeBroadcastUpcomingBossbar(def, now);

            if (def.startEpochMillis > now) continue;

            if (eventStore.hasRunningOnServer(def.serverName)) continue;

            GameProvider provider = gameProviderRegistry.get(def.gameType);
            if (provider == null) {
                logger.warn("Cannot auto-start event {}: missing provider {}", def.id, def.gameType);
                continue;
            }

            try {
                StartResult sr = provider.start(def);
                if (!sr.ok) {
                    logger.warn("Auto-start failed for event {}: {}", def.id, sr.message);
                    continue;
                }

                eventStore.markRunning(def);
                applyEventPolicyOverride(def);
                logger.info("Auto-started event {} ({}) on {}", def.id, def.name, def.serverName);
                changed = true;

                startEventWithCountdown(def);

                sendGameStartWhenPlayersArrive(def);

            } catch (Exception ex) {
                logger.warn("Exception auto-starting event {}", def.id, ex);
            }
        }

        if (changed) {
            saveState();
            broadcastCalendarAndStateRefresh();
        }
    }

    private final Set<String> signupWarningsSent = new HashSet<>();

    private void maybeBroadcastSignupWarning(EventDefinition def, long now) {
        if (def == null || def.id == null) return;
        if (!def.signupEnabled) return;
        if (!def.publishToPlayers) return;
        if (signupWarningsSent.contains(def.id)) return;

        long millisUntilStart = def.startEpochMillis - now;

        if (millisUntilStart > 60_000L || millisUntilStart <= 0L) {
            return;
        }

        signupWarningsSent.add(def.id);

        Component signupButton = Component.text("§a§l[CLICK TO SIGN UP]")
                .clickEvent(ClickEvent.runCommand("/eventsignup " + def.id))
                .hoverEvent(HoverEvent.showText(Component.text("Click to sign up for " + safe(def.name))));

        Component message = Component.text("§d[EventBridge] §f" + safe(def.name)
                        + " §7starts in §e60 seconds §7on §b" + def.serverName + " §7")
                .append(signupButton)
                .append(Component.text("\n§bBedrock players: §7type §f/warp event-signup §7and click the NPC."));

        for (Player p : proxy.getAllPlayers()) {
            p.sendMessage(message);
            p.showTitle(
                    net.kyori.adventure.title.Title.title(
                            Component.text("§dEvent Starting Soon"),
                            Component.text("§f" + safe(def.name) + " §7in §e60s")
                    )
            );
        }
    }


    private void maybeBroadcastUpcomingBossbar(EventDefinition def, long now) {
        if (!upcomingBossbarsEnabled) return;
        if (def == null || def.id == null) return;
        if (!def.signupEnabled) return;
        if (!def.publishToPlayers) return;
        if (def.status != EventStatus.SCHEDULED && def.status != EventStatus.PAUSED) return;

        long millisUntilStart = def.startEpochMillis - now;
        if (millisUntilStart <= 60_000L) return;

        if (millisUntilStart <= 10 * 60_000L && millisUntilStart > 9 * 60_000L) {
            if (bossbar10MinSent.add(def.id)) {
                showTemporaryEventBossbar("§dUpcoming Event §f" + safe(def.name) + " §7starts in §e10m", 10);
            }
            return;
        }

        if (millisUntilStart <= 5 * 60_000L && millisUntilStart > 4 * 60_000L) {
            if (bossbar5MinSent.add(def.id)) {
                showTemporaryEventBossbar("§dUpcoming Event §f" + safe(def.name) + " §7starts in §e5m", 10);
            }
        }
    }

    private void showTemporaryEventBossbar(String title, int seconds) {
        var bar = net.kyori.adventure.bossbar.BossBar.bossBar(
                Component.text(title),
                1.0f,
                net.kyori.adventure.bossbar.BossBar.Color.PURPLE,
                net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS
        );

        for (Player p : proxy.getAllPlayers()) {
            p.showBossBar(bar);
        }

        proxy.getScheduler().buildTask(this, () -> {
            for (Player p : proxy.getAllPlayers()) {
                p.hideBossBar(bar);
            }
        }).delay(seconds, TimeUnit.SECONDS).schedule();
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent e) {
        if (!e.getIdentifier().equals(channel)) return;

        Envelope env = Codec.decode(e.getData());
        if (env == null || env.type == null || env.v != Proto.PROTOCOL_VERSION) return;

        if (env.type.equals(Proto.BACKEND_STATUS)
                && e.getSource() instanceof com.velocitypowered.api.proxy.ServerConnection sc) {

            BackendStatus st = Codec.decodePayload(env, BackendStatus.class);

            if (st != null && st.serverName != null) {
                backendStatusRegistry.set(st.serverName, st.open);
                logger.info("Backend {} reports open={}", st.serverName, st.open);
            }
            return;

        }


        if(env.type.equals(Proto.WORLD_INVENTORY)
                && e.getSource() instanceof com.velocitypowered.api.proxy.ServerConnection sc){
            e.setResult(PluginMessageEvent.ForwardResult.handled());
            WorldInventory inventory=Codec.decodePayload(env,WorldInventory.class);
            if(inventory!=null && inventory.worlds!=null && inventory.worlds.size()<=1000){
                String source=sc.getServerInfo().getName().toLowerCase(java.util.Locale.ROOT);
                Set<String> loaded=new HashSet<>();
                for(String world:inventory.worlds){
                    if(world!=null && world.matches("[a-zA-Z0-9_.-]{1,80}"))
                        loaded.add(world.toLowerCase(java.util.Locale.ROOT));
                }
                backendWorlds.put(source,Set.copyOf(loaded));
                backendWorldTimes.put(source,System.currentTimeMillis());
            }
            return;
        }

        // Paper -> Velocity (player initiated)
        if (!(e.getTarget() instanceof Player player)) return;

        switch (env.type) {
            case Proto.ADMIN_PANEL_REQUEST -> sendAdminPanel(player);
            case Proto.ADMIN_POLICY_SET -> handleAdminPolicySet(player, env);
            case Proto.ADMIN_WORLD_POLICY_SET -> handleAdminWorldPolicySet(player, env);
            case Proto.STATE_REQUEST -> sendSnapshot(player);
            case Proto.CONNECT_REQUEST -> handleConnect(player, env);
            case Proto.DESTINATION_REQUEST -> handleDestinationRequest(player, env);
            case Proto.RETURN_LOCATION_SNAPSHOT -> handleReturnLocationSnapshot(player, env, e);
            case Proto.SCHEDULE_CREATE_REQUEST -> handleScheduleCreate(player, env);
            case Proto.SCHEDULE_DELETE_REQUEST -> handleScheduleDelete(player, env);
            case Proto.ADMIN_WHITELIST_SET -> handleAdminWhitelistSet(player, env);
            case Proto.ADMIN_KICK_REQUEST -> handleAdminKick(player, env);
            case Proto.ADMIN_WHITELIST_MODIFY_REQUEST -> handleAdminWhitelistModify(player, env);
            case Proto.ADMIN_WHITELIST_LIST_REQUEST -> handleAdminWhitelistList(player, env);
            case Proto.GAME_RESULT -> handleGameResult(env);
            case Proto.EVENT_CALENDAR_REQUEST -> handleEventCalendarRequest(player, env);
            case Proto.GAME_PROVIDER_LIST_REQUEST -> handleGameProviderListRequest(player);
            case Proto.EVENT_CREATE_REQUEST -> handleEventCreate(player, env);
            case Proto.EVENT_START_REQUEST -> handleEventStart(player, env);
            case Proto.EVENT_STOP_REQUEST -> handleEventStop(player, env);
            case Proto.EVENT_CANCEL_REQUEST -> handleEventCancel(player, env);
            case Proto.GAME_SESSION_SNAPSHOT -> handleGameSessionSnapshot(env);
            case Proto.EVENT_RUNTIME_STATE -> handleRuntimeState(env);
            case Proto.EVENT_SIGNUP_REQUEST -> handleEventSignup(player, env);
            case Proto.EVENT_SIGNUP_REMOVE_REQUEST -> handleEventSignupRemove(player, env);
            case Proto.EVENT_SIGNUP_STATUS_REQUEST -> handleEventSignupStatus(player, env);
            case Proto.NEWSLETTER_CREATE_REQUEST -> handleNewsletterCreate(player, env);
            case Proto.NEWSLETTER_LIST_REQUEST -> sendNewsletterList(player);
            case Proto.NEWSLETTER_READ_REQUEST -> handleNewsletterRead(player, env);
            case "EVENT_SIGNUP" -> handleEventSignup(player, env);

            case Proto.EVENT_RUNTIME_COMPLETE -> handleRuntimeComplete(env);

            default -> logger.debug("Ignoring unknown packet: {}", env.type);

        }
    }

    private void handleGameResult(Envelope env) {
        GameResult result = Codec.decodePayload(env, GameResult.class);

        if (result == null || result.eventId == null || result.eventId.isBlank()) {
            logger.warn("Game result missing event id.");
            return;
        }

        EventDefinition def;

        synchronized (stateLock) {
            def = eventStore.get(result.eventId);
            if (def == null) {
                logger.warn("Game result for unknown event {}", result.eventId);
                return;
            }

            gameSessionSnapshots.remove(def.id);

            if (hgStatsManager != null) {
                hgStatsManager.recordResult(result, proxy);
            }
        }

        logger.info("Game result received for {}", result.eventId);
    }

    private void handleGameSessionSnapshot(Envelope env) {
        GameSessionSnapshot snap = Codec.decodePayload(env, GameSessionSnapshot.class);

        if (snap == null || snap.eventId == null || snap.eventId.isBlank()) {
            logger.warn("Game session snapshot missing event id.");
            return;
        }

        synchronized (stateLock) {
            gameSessionSnapshots.put(snap.eventId, snap);
        }

        broadcastCalendarAndStateRefresh();
    }

    private void handleRuntimeState(Envelope env) {
        EventRuntimeStateSnapshot snap =
                Codec.decodePayload(env, EventRuntimeStateSnapshot.class);

        if (snap == null || snap.eventId == null || snap.eventId.isBlank()) {
            logger.warn("[RT] Runtime state packet missing event id.");
            return;
        }

        synchronized (stateLock) {
            runtimeStates.put(snap.eventId, snap);
        }


        broadcastCalendarAndStateRefresh();
    }

    private void handleRuntimeComplete(Envelope env) {
        EventRuntimeComplete req = Codec.decodePayload(env, EventRuntimeComplete.class);
        if (req == null || req.eventId == null || req.eventId.isBlank()) {
            logger.warn("Runtime complete packet missing event id.");
            return;
        }

        EventDefinition def;

        synchronized (stateLock) {
            def = eventStore.get(req.eventId);
            if (def == null) {
                logger.warn("Runtime complete for unknown event {}", req.eventId);
                return;
            }

            if (def.status == EventStatus.ENDED || def.status == EventStatus.CANCELLED || def.status == EventStatus.PAUSED) {
                GameProvider provider = gameProviderRegistry.get(def.gameType);
                if (provider != null) {
                    provider.stop(def);
                }

                runtimeStates.remove(def.id);
                gameSessionSnapshots.remove(def.id);
                saveState();
                broadcastCalendarAndStateRefresh();
                returnPlayersFromEventServer(def);
                return;
            }

            restoreEventPolicyIfOwned(def);

            GameProvider provider = gameProviderRegistry.get(def.gameType);
            if (provider != null) {
                provider.stop(def);
            }

            def.endEpochMillis = System.currentTimeMillis();
            eventStore.markEnded(def);
            runtimeStates.remove(def.id);
            gameSessionSnapshots.remove(def.id);
            saveState();;
        }

        if (req.winnerName != null && !req.winnerName.isBlank()) {
            announceWinnerBossbar(def.name, req.winnerName);
        }

        signupWarningsSent.remove(def.id);
        bossbar10MinSent.remove(def.id);
        bossbar5MinSent.remove(def.id);
        returnPlayersFromEventServer(def);
        logger.info("Event runtime completed: {}", def.id);
        broadcastCalendarAndStateRefresh();
    }

    private void announceWinnerBossbar(String eventName, String winnerName) {
        var bar = net.kyori.adventure.bossbar.BossBar.bossBar(
                net.kyori.adventure.text.Component.text(
                        "§6" + winnerName + " §fwon §d" + safe(eventName) + "§f!"
                ),
                1.0f,
                net.kyori.adventure.bossbar.BossBar.Color.YELLOW,
                net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS
        );

        for (Player p : proxy.getAllPlayers()) {
            p.showBossBar(bar);
        }

        proxy.getScheduler().buildTask(this, () -> {
            for (Player p : proxy.getAllPlayers()) {
                p.hideBossBar(bar);
            }
        }).delay(60, TimeUnit.SECONDS).schedule();
    }

    private void returnPlayersFromEventServer(EventDefinition def) {
        if (def == null || def.serverName == null) return;

        Optional<RegisteredServer> hub = resolveServer(hubServerName);
        Optional<RegisteredServer> eventServer = resolveServer(def.serverName);

        if (eventServer.isEmpty()) return;

        for (Player p : eventServer.get().getPlayersConnected()) {
            // Claim/remove the return point before starting the transfer. Runtime-complete
            // can be received more than once, and leaving it in the map caused multiple
            // simultaneous apply packets (and duplicate chat messages).
            ReturnLocationSnapshot saved = returnLocations.remove(p.getUniqueId());
            Optional<RegisteredServer> target = saved != null && saved.server != null
                    ? resolveServer(saved.server)
                    : hub;

            if (target.isEmpty()) {
                if (saved != null) returnLocations.putIfAbsent(p.getUniqueId(), saved);
                continue;
            }

            p.createConnectionRequest(target.get()).fireAndForget();
            if (saved != null) {
                deliverReturnLocationAfterConnect(p, saved, 0);
            }
        }
    }

    private void captureReturnLocationThenConnect(Player player, RegisteredServer target) {
        if (player == null || target == null) return;

        // Keep the first location so moving between event worlds never overwrites the true origin.
        if (!returnLocations.containsKey(player.getUniqueId())) {
            player.getCurrentServer().ifPresent(sc -> sc.sendPluginMessage(
                    channel,
                    Codec.encode(Proto.PROTOCOL_VERSION, Proto.RETURN_LOCATION_CAPTURE_REQUEST, new Object())
            ));
        }

        proxy.getScheduler().buildTask(this, () -> {
            if (player.isActive()) {
                player.createConnectionRequest(target).fireAndForget();
            }
        }).delay(200, TimeUnit.MILLISECONDS).schedule();
    }

    private void handleReturnLocationSnapshot(Player player, Envelope env, PluginMessageEvent messageEvent) {
        ReturnLocationSnapshot snapshot = Codec.decodePayload(env, ReturnLocationSnapshot.class);
        if (player == null || snapshot == null || snapshot.world == null || snapshot.world.isBlank()) return;

        // IMPORTANT: use the backend that actually SENT the snapshot, not the player's
        // current backend. The player may already have connected to the event server by
        // the time this packet reaches Velocity.
        String originServer = null;
        if (messageEvent != null && messageEvent.getSource() instanceof com.velocitypowered.api.proxy.ServerConnection source) {
            originServer = source.getServerInfo().getName();
        }
        if (originServer == null || originServer.isBlank()) {
            originServer = player.getCurrentServer()
                    .map(sc -> sc.getServerInfo().getName())
                    .orElse(null);
        }

        if (originServer != null && !originServer.isBlank()) {
            snapshot.server = originServer;
            returnLocations.putIfAbsent(player.getUniqueId(), snapshot);
            logger.info("Saved event return point for {} on {}/{} at {}, {}, {}",
                    player.getUsername(), snapshot.server, snapshot.world,
                    snapshot.x, snapshot.y, snapshot.z);
        }
    }

    private void deliverReturnLocationAfterConnect(Player player, ReturnLocationSnapshot saved, int attempt) {
        if (player == null || saved == null || attempt >= 12) return;

        proxy.getScheduler().buildTask(this, () -> {
            if (!player.isActive()) return;

            boolean onTarget = player.getCurrentServer()
                    .map(sc -> sc.getServerInfo().getName().equalsIgnoreCase(saved.server))
                    .orElse(false);

            if (onTarget) {
                sendReturnLocationApply(player, saved);
                returnLocations.remove(player.getUniqueId(), saved);
            } else {
                deliverReturnLocationAfterConnect(player, saved, attempt + 1);
            }
        }).delay(250, TimeUnit.MILLISECONDS).schedule();
    }

    private void sendReturnLocationApply(Player player, ReturnLocationSnapshot saved) {
        if (player == null || saved == null) return;
        player.getCurrentServer().ifPresent(sc -> sc.sendPluginMessage(
                channel,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.RETURN_LOCATION_APPLY, saved)
        ));
    }

    private void handleEventSignup(Player player, Envelope env) {
        EventSignupRequest req = Codec.decodePayload(env, EventSignupRequest.class);

        if (req.eventId.equalsIgnoreCase("next")) {
            EventDefinition next = nextPublicSignupEvent();
            if (next == null) {
                sendResult(player, false, "No upcoming public signup event found.");
                return;
            }
            req.eventId = next.id;
        }

        if (req == null || req.eventId == null || req.eventId.isBlank()) {
            sendResult(player, false, "Missing event id.");
            return;
        }

        synchronized (stateLock) {
            EventDefinition def = eventStore.get(req.eventId);
            if (def == null) {
                sendResult(player, false, "Unknown event.");
                return;
            }

            if (!def.signupEnabled) {
                sendResult(player, false, "Signups are not enabled for this event.");
                return;
            }

            if (def.signupCloseEpochMillis > 0L && System.currentTimeMillis() >= def.signupCloseEpochMillis) {
                sendResult(player, false, "Signups are closed for this event.");
                return;
            }

            if (def.status != EventStatus.SCHEDULED && def.status != EventStatus.PAUSED) {
                sendResult(player, false, "This event is no longer accepting signups.");
                return;
            }

            if (def.signedUpPlayers == null) {
                def.signedUpPlayers = new java.util.HashSet<>();
            }

            if (def.signedUpPlayers.contains(player.getUniqueId())) {
                def.signedUpPlayers.remove(player.getUniqueId());
                saveState();
                sendResult(player, true, "Left event signup.");
            } else {
                if (def.signupCap != null && def.signupCap > 0 && def.signedUpPlayers.size() >= def.signupCap) {
                    sendResult(player, false, "This event is full.");
                    return;
                }

                def.signedUpPlayers.add(player.getUniqueId());
                saveState();
                sendResult(player, true, "Signed up for " + def.name + ".");
            }

            sendEventSignupStatus(player, def);
        }
    }

    private void handleEventSignupRemove(Player player, Envelope env) {
        EventSignupRequest req = Codec.decodePayload(env, EventSignupRequest.class);
        if (req == null || req.eventId == null || req.eventId.isBlank()) {
            sendResult(player, false, "Missing event id.");
            return;
        }

        synchronized (stateLock) {
            EventDefinition def = eventStore.get(req.eventId);
            if (def == null) {
                sendResult(player, false, "Unknown event.");
                return;
            }

            if (def.signedUpPlayers == null || !def.signedUpPlayers.remove(player.getUniqueId())) {
                sendResult(player, false, "You were not signed up.");
                sendEventSignupStatus(player, def);
                return;
            }

            saveState();
            sendResult(player, true, "You left signup for " + def.name + ".");
            sendEventSignupStatus(player, def);
        }
    }

    private void handleEventSignupStatus(Player player, Envelope env) {
        EventSignupRequest req = Codec.decodePayload(env, EventSignupRequest.class);
        if (req == null || req.eventId == null || req.eventId.isBlank()) {
            sendResult(player, false, "Missing event id.");
            return;
        }

        synchronized (stateLock) {
            EventDefinition def = eventStore.get(req.eventId);
            if (def == null) {
                sendResult(player, false, "Unknown event.");
                return;
            }

            sendEventSignupStatus(player, def);
        }
    }

    private void sendEventSignupStatus(Player player, EventDefinition def) {
        EventSignupStatusSnapshot snap = new EventSignupStatusSnapshot();
        snap.eventId = def.id;
        snap.signedUpCount = def.signedUpPlayers == null ? 0 : def.signedUpPlayers.size();
        snap.viewerSignedUp = def.signedUpPlayers != null && def.signedUpPlayers.contains(player.getUniqueId());
        snap.signupCap = def.signupCap;

        player.getCurrentServer().ifPresent(conn ->
                conn.sendPluginMessage(
                        channel,
                        Codec.encode(Proto.PROTOCOL_VERSION, Proto.EVENT_SIGNUP_STATUS_SNAPSHOT, snap)
                )
        );
    }

    private void applyRuntimeState(List<EventSummary> list) {
        if (list == null) return;

        for (EventSummary ev : list) {
            if (ev == null || ev.id == null) continue;

            GameSessionSnapshot gs = gameSessionSnapshots.get(ev.id);

            if (gs != null) {
                ev.runtimePhase = gs.phase == null ? null : gs.phase.name();
                ev.runtimeAlivePlayers = gs.alivePlayers;
                ev.runtimeEliminatedPlayers = gs.eliminatedPlayers;
                ev.runtimeSpectators = gs.spectators;
                ev.runtimeCountdownSeconds = gs.countdownSeconds;
                ev.runtimeWinner = gs.winner;
                continue;
            }

            EventRuntimeStateSnapshot rt = runtimeStates.get(ev.id);
            if (rt == null) continue;

            if (rt == null) continue;

            ev.runtimePhase = rt.phase;
            ev.runtimeAlivePlayers = rt.alivePlayers;
            ev.runtimeEliminatedPlayers = rt.eliminatedPlayers;
            ev.runtimeSpectators = rt.spectators;
            ev.runtimeCountdownSeconds = rt.countdownSeconds;
            ev.runtimeWinner = rt.winnerName;

        }
    }

    private void handleEventCalendarRequest(Player player, Envelope env) {
        EventCalendarRequest req = Codec.decodePayload(env, EventCalendarRequest.class);
        boolean includeUnpublished = req != null && req.includeUnpublished && player.hasPermission("eventbridge.admin");

        EventCalendarSnapshot snap = new EventCalendarSnapshot(
                includeUnpublished ? eventStore.runningAll() : eventStore.runningPublished(),
                includeUnpublished ? eventStore.upcomingAll() : eventStore.upcomingPublished(),
                System.currentTimeMillis()
        );

        applyRuntimeState(snap.running);
        applyRuntimeState(snap.upcoming);
        snap.signupCounts = new HashMap<>();
        snap.viewerSignedUp = new HashSet<>();

        for (EventDefinition def : eventStore.sortedAll()) {
            int count = def.signedUpPlayers == null ? 0 : def.signedUpPlayers.size();
            snap.signupCounts.put(def.id, count);

            if (def.signedUpPlayers != null && def.signedUpPlayers.contains(player.getUniqueId())) {
                snap.viewerSignedUp.add(def.id);
            }
        }

        player.getCurrentServer().ifPresent(conn ->
                conn.sendPluginMessage(
                        channel,
                        Codec.encode(Proto.PROTOCOL_VERSION, Proto.EVENT_CALENDAR_SNAPSHOT, snap)
                )
        );
    }

    private void handleGameProviderListRequest(Player player) {
        GameProviderListSnapshot snap = new GameProviderListSnapshot(gameProviderRegistry.descriptors());

        player.getCurrentServer().ifPresent(conn ->
                conn.sendPluginMessage(
                        channel,
                        Codec.encode(Proto.PROTOCOL_VERSION, Proto.GAME_PROVIDER_LIST_SNAPSHOT, snap)
                )
        );
    }

    private void handleEventCreate(Player player, Envelope env) {
        if (!requireAdmin(player)) return;

        EventCreateRequest req = Codec.decodePayload(env, EventCreateRequest.class);
        if (req == null) {
            sendResult(player, false, "Missing event payload.");
            return;
        }

        if (req.name == null || req.name.isBlank()) {
            sendResult(player, false, "Event name is required.");
            return;
        }

        Optional<RegisteredServer> opt = resolveServer(req.serverName);
        if (opt.isEmpty()) {
            sendResult(player, false, "Unknown server: " + req.serverName);
            return;
        }

        String canonicalServer = opt.get().getServerInfo().getName();

        GameProvider provider = gameProviderRegistry.get(req.gameType);
        if (provider == null) {
            sendResult(player, false, "Unknown game type: " + req.gameType);
            return;
        }

        var validation = provider.validate(req.params == null ? Map.of() : req.params);
        if (!validation.ok) {
            sendResult(player, false, validation.message);
            return;
        }

        EventDefinition def = new EventDefinition();
        def.id = UUID.randomUUID().toString();
        def.name = req.name.trim();
        def.serverName = canonicalServer;
        def.gameType = provider.key();
        def.startEpochMillis = req.startEpochMillis;
        def.description = req.description;
        def.endEpochMillis = req.endEpochMillis;
        def.params = (req.params == null) ? new HashMap<>() : new HashMap<>(req.params);
        def.publishToPlayers = req.publishToPlayers;
        def.status = EventStatus.SCHEDULED;
        def.createdEpochMillis = System.currentTimeMillis();
        def.createdBy = player.getUniqueId().toString();
        def.signupEnabled = req.signupEnabled;
        def.signupCap = req.signupCap;
        def.signupCloseEpochMillis = req.signupCloseEpochMillis;


        synchronized (stateLock) {
            eventStore.put(def);
            saveState();
        }

        audit(player, "EVENT_CREATE", canonicalServer, def.name + " [" + def.gameType + "]");
        sendResult(player, true, "Created event " + def.name + " on " + canonicalServer);
        sendAdminPanel(player);

        maybeBroadcastNewEvent(def);
        broadcastCalendarAndStateRefresh();

    }

    private void maybeBroadcastNewEvent(EventDefinition def) {
        if (def == null) return;
        if (!def.publishToPlayers) return;
        if (!def.signupEnabled) return;
        if (def.startEpochMillis <= 0L) return;

        long now = System.currentTimeMillis();
        long millisUntilStart = def.startEpochMillis - now;

        if (millisUntilStart <= 60_000L) return;

        long minutes = Math.max(1, millisUntilStart / 60_000L);

        Component signupButton = Component.text(" §a§l[SIGN UP]")
                .clickEvent(ClickEvent.runCommand("/eventsignup " + def.id))
                .hoverEvent(HoverEvent.showText(Component.text("Click to sign up for " + safe(def.name))));

        Component msg = Component.text("§d[EventBridge] §fNew event scheduled: §b"
                        + safe(def.name)
                        + " §7in §e" + minutes + "m"
                        + " §7on §b" + def.serverName)
                .append(signupButton)
                .append(Component.text("\n§bBedrock players: §7use §f/eventsignup next §7or the signup NPC."));

        for (Player p : proxy.getAllPlayers()) {
            p.sendMessage(msg);
        }
    }

    private void handleEventStart(Player player, Envelope env) {
        if (!requireAdmin(player)) return;

        EventActionRequest req = Codec.decodePayload(env, EventActionRequest.class);
        if (req == null || req.eventId == null || req.eventId.isBlank()) {
            sendResult(player, false, "Missing event id.");
            return;
        }

        EventDefinition def;

        synchronized (stateLock) {
            def = eventStore.get(req.eventId);
            if (def == null) {
                sendResult(player, false, "Unknown event.");
                return;
            }

            if (def.status == EventStatus.RUNNING) {
                sendResult(player, false, "Event is already running.");
                return;
            }

            if (def.status == EventStatus.ENDED || def.status == EventStatus.CANCELLED) {
                sendResult(player, false, "Event can no longer be started.");
                return;
            }

            if (def.status != EventStatus.SCHEDULED && def.status != EventStatus.PAUSED) {
                sendResult(player, false, "Event is not in a startable state.");
                return;
            }

            Optional<RegisteredServer> opt = resolveServer(def.serverName);
            if (opt.isEmpty()) {
                sendResult(player, false, "Unknown target server.");
                return;
            }

            ServerPing ping;
            try {
                ping = opt.get().ping().get(1200, TimeUnit.MILLISECONDS);
            } catch (Exception ex) {
                sendResult(player, false, "Server is offline/unreachable.");
                return;
            }

            if (ping == null) {
                sendResult(player, false, "Server is offline/unreachable.");
                return;
            }

            if (eventStore.hasRunningOnServer(def.serverName)) {
                sendResult(player, false, "Another event is already running on that server.");
                return;
            }

            GameProvider provider = gameProviderRegistry.get(def.gameType);
            if (provider == null) {
                sendResult(player, false, "Missing provider for " + def.gameType);
                return;
            }

            var start = provider.start(def);
            if (!start.ok) {
                sendResult(player, false, start.message);
                return;
            }

            eventStore.markRunning(def);
            applyEventPolicyOverride(def);
            saveState();
        }

        broadcastEventStarting(def);
        startEventWithCountdown(def);

        sendGameStartWhenPlayersArrive(def);

        audit(player, "EVENT_START", req.eventId, "");
        sendResult(player, true, "Event started.");
        sendAdminPanel(player);
        sendSnapshot(player);
        broadcastCalendarAndStateRefresh();
    }

    private void broadcastEventStarting(EventDefinition def) {
        if (def == null || def.serverName == null) return;

        String eventName = (def.name == null || def.name.isBlank()) ? "Event" : def.name;

        for (Player p : proxy.getAllPlayers()) {
            p.sendMessage(net.kyori.adventure.text.Component.text(
                    "[EventBridge] " + eventName + " is starting now on " + def.serverName + "."
            ));
        }
    }

    private void startEventWithCountdown(EventDefinition def) {
        if (def == null || def.signedUpPlayers == null || def.signedUpPlayers.isEmpty()) return;

        final int countdown = 10;

        for (int i = countdown; i >= 1; i--) {
            final int seconds = i;

            proxy.getScheduler().buildTask(this, () -> {
                for (UUID uuid : def.signedUpPlayers) {
                    proxy.getPlayer(uuid).ifPresent(p ->
                            p.sendMessage(net.kyori.adventure.text.Component.text(
                                    "§d[EventBridge] §f" + safe(def.name) + " §7starting in §e" + seconds + "s"
                            ))
                    );
                }
            }).delay(countdown - i, TimeUnit.SECONDS).schedule();
        }

        // Final teleport after countdown
        proxy.getScheduler().buildTask(this, () -> {
            dispatchSignedUpPlayers(def);
        }).delay(countdown, TimeUnit.SECONDS).schedule();
    }

    private String safe(String s) {
        return (s == null || s.isBlank()) ? "Event" : s;
    }

    private void handleEventStop(Player player, Envelope env) {
        if (!requireAdmin(player)) return;

        EventActionRequest req = Codec.decodePayload(env, EventActionRequest.class);
        if (req == null || req.eventId == null || req.eventId.isBlank()) {
            sendResult(player, false, "Missing event id.");
            return;
        }

        synchronized (stateLock) {
            EventDefinition def = eventStore.get(req.eventId);
            if (def == null) {
                sendResult(player, false, "Unknown event.");
                return;
            }

            if (def.status != EventStatus.RUNNING) {
                sendResult(player, false, "Event is not running.");
                return;
            }

            sendRuntimeStop(def, "Admin paused event");

            GameProvider provider = gameProviderRegistry.get(def.gameType);
            if (provider == null) {
                sendResult(player, false, "Missing provider for " + def.gameType);
                return;
            }

            StopResult sr = provider.stop(def);
            if (!sr.ok) {
                sendResult(player, false, sr.message);
                return;
            }

            restoreEventPolicyIfOwned(def);
            eventStore.markPaused(def);
            runtimeStates.remove(def.id);
            gameSessionSnapshots.remove(def.id);
            saveState();
        }

        sendResult(player, true, "Event paused.");
    }

    private void handleEventCancel(Player player, Envelope env) {
        if (!requireAdmin(player)) return;

        EventActionRequest req = Codec.decodePayload(env, EventActionRequest.class);
        if (req == null || req.eventId == null || req.eventId.isBlank()) {
            sendResult(player, false, "Missing event id.");
            return;
        }

        synchronized (stateLock) {
            EventDefinition def = eventStore.get(req.eventId);
            if (def == null) {
                sendResult(player, false, "Unknown event.");
                return;
            }

            if (def.status == EventStatus.RUNNING) {
                sendRuntimeStop(def, "Admin stopped event");
                GameProvider provider = gameProviderRegistry.get(def.gameType);
                if (provider == null) {
                    sendResult(player, false, "Missing provider for " + def.gameType);
                    return;
                }
                var stop = provider.stop(def);
                if (!stop.ok) {
                    sendResult(player, false, stop.message);
                    return;
                }
            }

            restoreEventPolicyIfOwned(def);
            def.endEpochMillis = System.currentTimeMillis();
            eventStore.markCancelled(def);
            signupWarningsSent.remove(def.id);
            bossbar10MinSent.remove(def.id);
            bossbar5MinSent.remove(def.id);
            saveState();
        }


        audit(player, "EVENT_CANCEL", req.eventId, "");
        sendResult(player, true, "Event cancelled.");
        sendAdminPanel(player);
        sendSnapshot(player);
    }

    private void sendRuntimeStop(EventDefinition def, String reason) {
        if (def == null || def.serverName == null || def.id == null) return;

        EventRuntimeStop req = new EventRuntimeStop(def.id, reason);

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.EVENT_RUNTIME_STOP,
                req
        );

        proxy.getAllPlayers().forEach(player ->
                player.getCurrentServer().ifPresent(serverConn -> {
                    if (!serverConn.getServerInfo().getName().equalsIgnoreCase(def.serverName)) {
                        return;
                    }

                    serverConn.sendPluginMessage(channel, payload);
                })
        );
    }

    private void sendWhitelistListSnapshot(com.velocitypowered.api.proxy.Player actor, String serverName) {
        if (actor == null || serverName == null || serverName.isBlank()) return;

        String key = policyKey(serverName);

        // If you don't actually have getByKey(), just use get(key).
        // var policy = policyRegistry.getByKey(key);
        var policy = policyRegistry.get(key);

        AdminWhitelistListSnapshot snap = new AdminWhitelistListSnapshot();
        snap.serverName = key;
        snap.uuids = policy.whitelist.stream().map(UUID::toString).sorted().toList();

        byte[] payload = Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_WHITELIST_LIST_SNAPSHOT, snap);
        actor.sendPluginMessage(channel, payload);
    }

    private void handleAdminWhitelistList(Player player, Envelope env) {
        var req = Codec.decodePayload(env, com.eventbridge.common.net.payload.AdminWhitelistListRequest.class);
        if (req == null || req.serverName == null || req.serverName.isBlank()) {
            sendResult(player, false, "Missing server name.");
            return;
        }
        if (!player.hasPermission("eventbridge.admin")) {
            sendResult(player, false, "No permission.");
            return;
        }

        String key = policyKey(req.serverName);
        ServerPolicy pol = policyRegistry.getByKey(key);
        String destinationId = (req.destinationId == null || req.destinationId.isBlank()) ? null
                : req.destinationId.toLowerCase(java.util.Locale.ROOT);

        Set<UUID> source = destinationId == null ? pol.whitelist : pol.destinationWhitelist(destinationId);
        List<String> list = source.stream().map(UUID::toString).sorted().toList();

        var snap = new com.eventbridge.common.net.payload.AdminWhitelistListSnapshot(key, destinationId, list);

        player.getCurrentServer().ifPresent(conn ->
                conn.sendPluginMessage(channel,
                        Codec.encode(Proto.PROTOCOL_VERSION, Proto.ADMIN_WHITELIST_LIST_SNAPSHOT, snap)
                )
        );
    }


    private void handleAdminWhitelistModify(Player player, Envelope env) {
        var req = Codec.decodePayload(env, com.eventbridge.common.net.payload.AdminWhitelistModifyRequest.class);

        if (req == null || req.serverName == null || req.serverName.isBlank()
                || req.targetUuid == null || req.targetUuid.isBlank()) {
            sendResult(player, false, "Missing server/target.");
            return;
        }

        if (!player.hasPermission("eventbridge.admin")) {
            sendResult(player, false, "No permission.");
            return;
        }

        UUID target;
        try {
            target = UUID.fromString(req.targetUuid);
        } catch (Exception ex) {
            sendResult(player, false, "Bad UUID: " + req.targetUuid);
            return;
        }

        boolean changed;
        synchronized (stateLock) {
            String key = policyKey(req.serverName);
            ServerPolicy pol = policyRegistry.getByKey(key);
            String destinationId = (req.destinationId == null || req.destinationId.isBlank()) ? null
                    : req.destinationId.toLowerCase(java.util.Locale.ROOT);
            Set<UUID> targetList = destinationId == null ? pol.whitelist : pol.destinationWhitelist(destinationId);
            changed = req.add ? targetList.add(target) : targetList.remove(target);
            saveState();
        }

        sendResult(player, true, "Whitelist " + (req.add ? "ADD" : "REMOVE") + " " + target
                + (changed ? "" : " (no change)"));

        sendAdminPanel(player); // refresh push
        sendSnapshot(player);
    }

    private void applyEventPolicyOverride(EventDefinition def) {
        if (def == null || def.serverName == null || def.serverName.isBlank()) return;

        ServerPolicy pol = policyOf(def.serverName);

        EventPolicyOverride override = new EventPolicyOverride(
                def.id,
                def.serverName,
                pol.open,
                pol.whitelistEnabled
        );
        eventStore.putPolicyOverride(override);

        if (def.publishToPlayers) {
            pol.open = true;
            pol.whitelistEnabled = false;
        } else {
            pol.open = config != null && config.protectedServer(def.serverName, "always-open");
            pol.whitelistEnabled = config == null || !config.protectedServer(def.serverName, "always-public");
        }
    }

    private void restoreEventPolicyIfOwned(EventDefinition def) {
        if (def == null || def.serverName == null || def.serverName.isBlank() || def.id == null) return;

        if (!eventStore.isPolicyOverrideOwnedBy(def.serverName, def.id)) {
            return;
        }

        EventPolicyOverride override = eventStore.getPolicyOverrideForServer(def.serverName);
        if (override == null) return;

        ServerPolicy pol = policyOf(def.serverName);
        pol.open = override.previousOpen || (config != null && config.protectedServer(def.serverName, "always-open"));
        pol.whitelistEnabled = override.previousWhitelistEnabled && !(config != null && config.protectedServer(def.serverName, "always-public"));

        eventStore.clearPolicyOverrideForServer(def.serverName);
    }

    private void sendSnapshot(Player player) {
        // Copy servers to a stable list so ordering is deterministic
        List<RegisteredServer> registered = new ArrayList<>(proxy.getAllServers());
        registered.sort(Comparator.comparing(rs -> rs.getServerInfo().getName().toLowerCase()));

        // Ping each server asynchronously, producing ServerInfo
        List<CompletableFuture<ServerInfo>> futures = registered.stream()
                .map(rs -> rs.ping()
                        .orTimeout(1200, TimeUnit.MILLISECONDS) // tweak timeout if needed
                        .handle((ping, ex) -> toServerInfo(rs, ping, ex, player)))
                .toList();

        // When all pings complete, build snapshot and send it back to Paper
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenRun(() -> {
                    List<ServerInfo> servers = futures.stream()
                            .map(CompletableFuture::join)
                            .toList();

                    StateSnapshot snap = new StateSnapshot(servers);
                    snap.navigationYaml = config == null ? "navigation: {}\n" : config.navigationYaml();


                    player.getCurrentServer().ifPresent(conn ->
                            conn.sendPluginMessage(
                                    channel,
                                    Codec.encode(
                                            Proto.PROTOCOL_VERSION,
                                            Proto.STATE_SNAPSHOT,
                                            snap
                                    )
                            )

                    );
                })
                .exceptionally(ex -> {
                    logger.warn("Failed to build/send snapshot", ex);
                    sendResult(player, false, "Failed to load server list.");
                    return null;
                });
    }



    private void handleAdminKick(Player player, Envelope env) {
        var req = Codec.decodePayload(env, AdminKickRequest.class);

        if (req == null || req.serverName == null || req.serverName.isBlank()) {
            sendResult(player, false, "Missing server name.");
            return;
        }

        KickMode mode;
        try {
            mode = KickMode.valueOf(req.mode.toUpperCase());
        } catch (Exception ex) {
            mode = KickMode.TO_HUB;
        }

        audit(player, "KICK", req.serverName, mode.name());
        kickNonAdminPlayersFromServer(req.serverName, mode, player);


        sendResult(player, true, "Kicked players from " + req.serverName);
        sendAdminPanel(player);
    }


    private void handleScheduleCreate(Player player, Envelope env) {
        ScheduleCreateRequest req = Codec.decodePayload(env, ScheduleCreateRequest.class);
        if (req == null || req.serverName == null || req.serverName.isBlank()) {
            sendResult(player, false, "Missing server name.");
            return;
        }

        Optional<RegisteredServer> opt = resolveServer(req.serverName);
        if (opt.isEmpty()) {
            sendResult(player, false, "Unknown server: " + req.serverName);
            return;
        }
        String canonical = opt.get().getServerInfo().getName();

        if (req.action == null || req.action.isBlank()) {
            sendResult(player, false, "Missing action.");
            return;
        }
        if (req.executeAtEpochMillis <= 0) {
            sendResult(player, false, "Missing/invalid time.");
            return;
        }

        ScheduledAction a = new ScheduledAction();
        a.id = UUID.randomUUID().toString();
        a.serverName = canonical; // ✅ canonical name
        a.executeAtEpochMillis = req.executeAtEpochMillis;
        a.note = req.note;
        a.createdBy = player.getUniqueId();

        try {
            a.action = ScheduledActionType.valueOf(req.action.toUpperCase());
        } catch (Exception ex) {
            sendResult(player, false, "Invalid action: " + req.action);
            return;
        }

        if (req.kickMode != null) {
            try { a.kickMode = KickMode.valueOf(req.kickMode.toUpperCase()); } catch (Exception ignored) {}
        }

        scheduleStore.add(a);
        saveState();

        audit(player, "SCHED_CREATE", a.serverName, a.action + " @" + a.executeAtEpochMillis);
        sendResult(player, true, "Scheduled " + a.action + " for " + a.serverName + " (id " + a.id + ")");
        sendAdminPanel(player);
    }

    private void handleScheduleDelete(Player player, Envelope env) {
        ScheduleDeleteRequest req = Codec.decodePayload(env, ScheduleDeleteRequest.class);
        if (req == null || req.id == null || req.id.isBlank()) {
            sendResult(player, false, "Missing schedule id.");
            return;
        }

        boolean removed = scheduleStore.deleteById(req.id);
        if (!removed) {
            sendResult(player, false, "No schedule found with id " + req.id);
            return;
        }
        saveState();

        sendResult(player, true, "Deleted schedule " + req.id);
        sendAdminPanel(player);
        // saveState();
        audit(player, "SCHED_DELETE", req.id, "");

    }

    private void dispatchSignedUpPlayers(EventDefinition def) {
        if (def == null || def.id == null || def.serverName == null) return;

        Set<UUID> signedUp = def.signedUpPlayers;
        if (signedUp == null || signedUp.isEmpty()) return;

        Optional<RegisteredServer> opt = resolveServer(def.serverName);
        if (opt.isEmpty()) return;

        RegisteredServer target = opt.get();

        for (UUID uuid : signedUp) {
            proxy.getPlayer(uuid).ifPresent(player -> captureReturnLocationThenConnect(player, target));
        }
    }

    private ServerInfo toServerInfo(RegisteredServer rs, ServerPing ping, Throwable ex, Player viewer) {
        String name = rs.getServerInfo().getName();

        boolean reachable = (ex == null && ping != null);

        var policy = policyOf(name);
        boolean adminOpen = policy.open;
        boolean whitelistEnabled = policy.whitelistEnabled;

        boolean backendOpen = backendStatusRegistry.isOpen(name);
        boolean effectiveOpen = reachable && adminOpen && backendOpen;

        int playersConnectedViaProxy = rs.getPlayersConnected().size();

        ServerInfo info = new ServerInfo(
                name,
                prettifyName(name),
                reachable,
                adminOpen,
                effectiveOpen,
                whitelistEnabled,
                reachable ? playersConnectedViaProxy : 0,
                eventStore.activeForServer(name),
                eventStore.nextUpcomingForServer(name)
        );
        info.worldOpenOverrides = new HashMap<>(policy.destinationOpenOverrides);
        info.worldWhitelistEnabled = new HashMap<>(policy.destinationWhitelistEnabled);

        boolean globalBypass = isWhitelistBypass(viewer);
        boolean serverPermission = viewer.hasPermission("eventbridge.access.server." + permissionKey(name));
        boolean serverManual = policy.whitelist.contains(viewer.getUniqueId());
        info.accessAllowed = !policy.whitelistEnabled || globalBypass || serverPermission || serverManual;

        info.worldAccess = new HashMap<>();
        Set<String> destinationIds = new HashSet<>();
        destinationIds.addAll(policy.destinationWhitelistEnabled.keySet());
        destinationIds.addAll(policy.destinationWhitelists.keySet());
        for (String destinationId : destinationIds) {
            boolean enabled = policy.destinationWhitelistEnabled.getOrDefault(destinationId, false);
            boolean allowed = !enabled || globalBypass
                    || viewer.hasPermission("eventbridge.access.world." + permissionKey(name) + "." + permissionKey(destinationId))
                    || policy.destinationWhitelist(destinationId).contains(viewer.getUniqueId());
            info.worldAccess.put(destinationId, allowed);
        }
        return info;
    }

    // fields (ONE place only)
    private final Deque<AuditEntry> audit = new ArrayDeque<>();
    private static final int AUDIT_MAX = 100;

    private synchronized void audit(Player actor, String action, String server, String detail) {
        audit.addLast(new AuditEntry(
                System.currentTimeMillis(),
                actor.getUniqueId().toString(),
                action,
                server,
                detail
        ));
        while (audit.size() > AUDIT_MAX) audit.removeFirst();
    }

    private synchronized List<AuditEntry> auditSnapshot() {
        return new ArrayList<>(audit);
    }




    private String prettifyName(String raw) {
        // "campus_spawn" -> "Campus Spawn", "event-01" -> "Event 01"
        String cleaned = raw.replace('_', ' ').replace('-', ' ').trim();
        if (cleaned.isEmpty()) return raw;

        String[] parts = cleaned.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            sb.append(Character.toUpperCase(p.charAt(0)));
            if (p.length() > 1) sb.append(p.substring(1).toLowerCase());
            sb.append(' ');
        }
        return sb.toString().trim();
    }

    private boolean hasBypass(Player player, String server) {
        // Permission-based bypass (preferred)
        // You can map this to whatever permission system you use.
        // Example idea: eventbridge.bypass.* or eventbridge.bypass.<server>
        if (player.hasPermission("eventbridge.bypass.*")) return true;
        if (player.hasPermission("eventbridge.bypass." + server.toLowerCase())) return true;

        // Optional explicit bypass set
        return policyRegistry.get(server).bypass.contains(player.getUniqueId());
    }

    private boolean isWhitelisted(Player player, String server) {
        return policyRegistry.get(server).whitelist.contains(player.getUniqueId());
    }




    private boolean isWhitelistBypass(Player p) {
        return p.hasPermission("eventbridge.admin")
                || p.hasPermission("eventbridge.bypass.whitelist");
    }

    private String permissionKey(String raw) {
        return raw == null ? "" : raw.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
    }

    private boolean isKickBypass(Player p) {
        return p.hasPermission("eventbridge.admin")
                || p.hasPermission("eventbridge.bypass.kick");
    }

    private void handleDestinationRequest(Player player, Envelope env) {
        DestinationRequest req = Codec.decodePayload(env, DestinationRequest.class);
        if (req == null || req.server == null || req.server.isBlank()
                || req.destinationId == null || req.destinationId.isBlank()) {
            sendResult(player, false, "Missing destination information.");
            return;
        }

        Optional<RegisteredServer> opt = resolveServer(req.server.trim());
        if (opt.isEmpty()) {
            sendResult(player, false, "Unknown server: " + req.server);
            return;
        }

        RegisteredServer target = opt.get();
        String canonicalName = target.getServerInfo().getName();
        req.server = canonicalName;

        // Paper includes the exact location the player is standing at when they click a
        // destination. Save/update it for that backend + world before doing any navigation.
        // Unlike the event return point, this is deliberately updated every time so Creative,
        // Survival, event worlds, etc. each remember their own most recent position.
        if (req.returnLocation != null && req.returnLocation.world != null
                && !req.returnLocation.world.isBlank()) {
            player.getCurrentServer().ifPresent(sc -> {
                ReturnLocationSnapshot current = req.returnLocation;
                current.server = sc.getServerInfo().getName();
                saveWorldLocation(player.getUniqueId(), current);
            });
        }

        ServerPolicy policy = policyOf(canonicalName);
        EventDefinition runningEvent = eventStore.runningDefinitionForServer(canonicalName);
        if (runningEvent != null && !runningEvent.publishToPlayers && !player.hasPermission("eventbridge.admin")) {
            sendResult(player, false, "This event is not publicly available.");
            return;
        }

        boolean bypass = isWhitelistBypass(player);
        boolean serverPermission = player.hasPermission("eventbridge.access.server." + permissionKey(canonicalName));
        boolean whitelisted = policy.whitelist.contains(player.getUniqueId()) || serverPermission;
        if (!policy.open && !bypass && !whitelisted) {
            sendResult(player, false, canonicalName + " is CLOSED.");
            return;
        }
        if (policy.whitelistEnabled && !bypass && !whitelisted) {
            sendResult(player, false, "This server is private. You are not allowed to join.");
            return;
        }

        String destinationKey = req.destinationId.toLowerCase(java.util.Locale.ROOT);
        boolean worldWhitelistEnabled = policy.destinationWhitelistEnabled.getOrDefault(destinationKey, false);
        boolean worldPermission = player.hasPermission("eventbridge.access.world." + permissionKey(canonicalName) + "." + permissionKey(destinationKey));
        boolean worldWhitelisted = policy.destinationWhitelist(destinationKey).contains(player.getUniqueId());
        if (worldWhitelistEnabled && !bypass && !worldPermission && !worldWhitelisted) {
            sendResult(player, false, "That world is private. You are not allowed to join.");
            return;
        }

        Boolean worldOverride = policy.destinationOpenOverrides.get(req.destinationId);
        req.openOverride = worldOverride;
        if (Boolean.FALSE.equals(worldOverride) && !bypass) {
            sendResult(player, false, "That world is currently CLOSED.");
            return;
        }

        boolean sameBackend = player.getCurrentServer()
                .map(sc -> sc.getServerInfo().getName().equalsIgnoreCase(canonicalName))
                .orElse(false);
        boolean sameWorld = req.returnLocation != null
                && req.returnLocation.world != null
                && req.world != null
                && req.returnLocation.world.equalsIgnoreCase(req.world);

        // Clicking the world you're already standing in is never navigation and must not
        // consume/apply any saved position.
        if (sameBackend && sameWorld) {
            sendResult(player, false, "You are already in that world.");
            return;
        }

        ReturnLocationSnapshot savedTarget = getWorldLocation(
                player.getUniqueId(), canonicalName, req.world
        );

        if (sameBackend) {
            if (savedTarget != null) {
                sendReturnLocationApply(player, savedTarget);
            } else {
                // First visit to this world: use its configured EventBridge spawn.
                sendDestinationTeleport(player, req);
            }
            return;
        }

        sendResult(player, true, "Connecting to " + canonicalName + "...");
        player.createConnectionRequest(target).fireAndForget();

        if (savedTarget != null) {
            deliverReturnLocationAfterConnect(player, savedTarget, 0);
        } else {
            // First visit to this backend/world: connect and use its configured destination spawn.
            deliverDestinationAfterConnect(player, req, 0);
        }
    }

    private void saveWorldLocation(UUID playerId, ReturnLocationSnapshot location) {
        if (playerId == null || location == null || location.server == null || location.world == null
                || location.server.isBlank() || location.world.isBlank()) return;

        worldLocations.computeIfAbsent(playerId, ignored -> new java.util.concurrent.ConcurrentHashMap<>())
                .put(worldLocationKey(location.server, location.world), copyLocation(location));
    }

    private ReturnLocationSnapshot getWorldLocation(UUID playerId, String server, String world) {
        if (playerId == null || server == null || world == null || server.isBlank() || world.isBlank()) return null;
        Map<String, ReturnLocationSnapshot> locations = worldLocations.get(playerId);
        if (locations == null) return null;
        ReturnLocationSnapshot saved = locations.get(worldLocationKey(server, world));
        return saved == null ? null : copyLocation(saved);
    }

    private String worldLocationKey(String server, String world) {
        return server.toLowerCase(java.util.Locale.ROOT) + "\u0000" + world.toLowerCase(java.util.Locale.ROOT);
    }

    private ReturnLocationSnapshot copyLocation(ReturnLocationSnapshot source) {
        return new ReturnLocationSnapshot(
                source.server, source.world,
                source.x, source.y, source.z,
                source.yaw, source.pitch
        );
    }

    private void deliverDestinationAfterConnect(Player player, DestinationRequest req, int attempt) {
        if (player == null || req == null || attempt >= 10) {
            if (player != null && attempt >= 10) {
                sendResult(player, false, "Connected, but the destination world could not be opened.");
            }
            return;
        }

        proxy.getScheduler().buildTask(this, () -> {
            if (!player.isActive()) return;

            boolean onTarget = player.getCurrentServer()
                    .map(sc -> sc.getServerInfo().getName().equalsIgnoreCase(req.server))
                    .orElse(false);

            if (onTarget) {
                sendDestinationTeleport(player, req);
            } else {
                deliverDestinationAfterConnect(player, req, attempt + 1);
            }
        }).delay(250, TimeUnit.MILLISECONDS).schedule();
    }

    private void sendDestinationTeleport(Player player, DestinationRequest req) {
        player.getCurrentServer().ifPresent(sc -> sc.sendPluginMessage(
                channel,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.DESTINATION_TELEPORT, req)
        ));
    }

    private void handleConnect(Player player, Envelope env) {
        ConnectRequest req = Codec.decodePayload(env, ConnectRequest.class);
        if (req == null || req.server == null || req.server.isBlank()) {
            sendResult(player, false, "Missing server name.");
            return;
        }

        String input = req.server.trim();

        Optional<RegisteredServer> opt = resolveServer(input);
        if (opt.isEmpty()) {
            sendResult(player, false, "Unknown server: " + input);
            return;
        }

        RegisteredServer target = opt.get();
        String canonicalName = target.getServerInfo().getName();
        ServerPolicy policy = policyOf(canonicalName);

        // NEW: unpublished running event gate
        EventDefinition runningEvent = eventStore.runningDefinitionForServer(canonicalName);
        if (runningEvent != null && !runningEvent.publishToPlayers && !player.hasPermission("eventbridge.admin")) {
            sendResult(player, false, "This event is not publicly available.");
            return;
        }

        boolean bypass = isWhitelistBypass(player);
        boolean serverPermission = player.hasPermission("eventbridge.access.server." + permissionKey(canonicalName));
        boolean whitelisted = policy.whitelist.contains(player.getUniqueId()) || serverPermission;

        if (!policy.open && !bypass && !whitelisted) {
            sendResult(player, false, canonicalName + " is CLOSED.");
            return;
        }

        if (policy.whitelistEnabled && !bypass && !whitelisted) {
            sendResult(player, false, "This server is private. You are not allowed to join.");
            return;
        }

        ReturnLocationSnapshot savedReturn = returnLocations.get(player.getUniqueId());
        if (savedReturn != null && savedReturn.server != null
                && savedReturn.server.equalsIgnoreCase(canonicalName)) {
            sendResult(player, true, "Returning you to where you joined from...");
            player.createConnectionRequest(target).fireAndForget();
            deliverReturnLocationAfterConnect(player, savedReturn, 0);
            return;
        }

        sendResult(player, true, "Connecting to " + canonicalName + "...");
        if (runningEvent != null) {
            captureReturnLocationThenConnect(player, target);
        } else {
            player.createConnectionRequest(target).connect();
        }
    }

    private void handleAdminWorldPolicySet(Player player, Envelope env) {
        if (!requireAdmin(player)) return;

        AdminWorldPolicySetRequest req = Codec.decodePayload(env, AdminWorldPolicySetRequest.class);
        if (req == null || req.serverName == null || req.serverName.isBlank()
                || req.destinationId == null || req.destinationId.isBlank()) {
            sendResult(player, false, "Missing server/world information.");
            return;
        }

        Optional<RegisteredServer> opt = resolveServer(req.serverName.trim());
        if (opt.isEmpty()) {
            sendResult(player, false, "Unknown server: " + req.serverName);
            return;
        }

        String server = opt.get().getServerInfo().getName();
        String destinationId = req.destinationId.trim();
        if (!req.open && config != null && config.protectedWorld(server, destinationId, "always-open")) {
            sendResult(player, false, "This world is protected from closing.");
            return;
        }
        ServerPolicy policy = policyOf(server);
        policy.destinationOpenOverrides.put(destinationId, req.open);
        saveState();

        audit(player, req.open ? "WORLD_OPEN" : "WORLD_CLOSE", server, destinationId);
        sendResult(player, true, "World " + destinationId + " " + (req.open ? "OPEN" : "CLOSED") + " on " + server);
        sendAdminPanel(player);
    }

    private void handleAdminWhitelistSet(Player player, Envelope env) {
        AdminWhitelistToggleRequest req = Codec.decodePayload(env, AdminWhitelistToggleRequest.class);
        if (req == null || req.serverName == null || req.serverName.isBlank()) {
            sendResult(player, false, "Missing server name.");
            return;
        }

        if (!requireAdmin(player)) return;
        String key = policyKey(req.serverName);
        ServerPolicy policy = policyRegistry.getByKey(key);
        String destinationId = (req.destinationId == null || req.destinationId.isBlank()) ? null
                : req.destinationId.toLowerCase(java.util.Locale.ROOT);
        if (req.enabled && config != null && (destinationId == null
                ? config.protectedServer(key, "always-public")
                : config.protectedWorld(key, destinationId, "always-public"))) {
            sendResult(player, false, "This destination is protected from being made private.");
            return;
        }
        if (destinationId == null) {
            policy.whitelistEnabled = req.enabled;
        } else {
            policy.destinationWhitelistEnabled.put(destinationId, req.enabled);
        }
        saveState();

        sendResult(player, true, (destinationId == null ? "Server" : "World " + destinationId)
                + " whitelist " + (req.enabled ? "ENABLED" : "DISABLED") + " on " + req.serverName);
        sendAdminPanel(player);
    }


    private void sendResult(Player player, boolean success, String msg) {
        player.getCurrentServer().ifPresent(conn ->
                conn.sendPluginMessage(
                        channel,
                        Codec.encode(
                                Proto.PROTOCOL_VERSION,
                                Proto.ACTION_RESULT,
                                new ActionResult(success, msg)
                        )
                )
        );
    }

    private void sendAdminPanel(Player player) {
        // Send server list snapshot
        sendSnapshot(player);

        // Send schedule snapshot (calendar tab)
        ScheduleSnapshot scheduleSnap = new ScheduleSnapshot(scheduleStore.upcomingSorted());
        player.getCurrentServer().ifPresent(conn ->
                conn.sendPluginMessage(
                        channel,
                        Codec.encode(Proto.PROTOCOL_VERSION, Proto.SCHEDULE_SNAPSHOT, scheduleSnap)
                )
        );
        var auditSnap = new AuditSnapshot(auditSnapshot());
        player.getCurrentServer().ifPresent(conn ->
                conn.sendPluginMessage(
                        channel,
                        Codec.encode(Proto.PROTOCOL_VERSION, Proto.AUDIT_SNAPSHOT, auditSnap)
                )
        );

    }

    private void handleAdminPolicySet(Player player, Envelope env) {
        AdminPolicySetRequest req = Codec.decodePayload(env, AdminPolicySetRequest.class);

        if (req == null || req.serverName == null || req.serverName.isBlank()) {
            sendResult(player, false, "Missing server name.");
            return;
        }

        String input = req.serverName.trim();
        Optional<RegisteredServer> opt = resolveServer(input);
        if (opt.isEmpty()) {
            sendResult(player, false, "Unknown server: " + input);
            return;
        }
        String server = opt.get().getServerInfo().getName();
        ServerPolicy pol = policyOf(server);

        if (!req.open && config != null && config.protectedServer(server, "always-open")) {
            sendResult(player, false, "This server is protected from closing.");
            return;
        }
        boolean backendOnline = backendStatusRegistry.isOpen(server);
        boolean currentOpen = pol.open;

        if (!backendOnline) {
            sendResult(player, false, "Server is OFFLINE. Cannot change open/close state.");
            return;
        }

        if (currentOpen == req.open) {
            sendResult(player, false, "Server is already " + (req.open ? "OPEN." : "CLOSED."));
            return;
        }

        // Commit change
        pol.open = req.open;
        saveState();

        // Audit + feedback
        audit(player, req.open ? "OPEN" : "CLOSE", server, "");
        sendResult(player, true, (req.open ? "Opened " : "Closed ") + server);

        //  Force-close behavior: kick non-admins (admins/bypass stay)
        if (!req.open) {
            kickNonAdminPlayersFromServer(server, KickMode.TO_HUB, player); // actor for audit detail (optional)
            // Optional extra feedback
            // sendResult(player, true, "Closed " + server + " (kicked " + kicked + " non-admins).");
        }

        sendAdminPanel(player);
    }




    private static final String ADMIN_BYPASS_KICK_PERM = "eventbridge.bypass.kick";

    private boolean isBypass(Player p) {
        return p != null && (p.hasPermission("eventbridge.admin") || p.hasPermission(ADMIN_BYPASS_KICK_PERM));
    }

    private void kickNonAdminPlayersFromServer(String serverName, KickMode mode, Player actor) {
        if (serverName == null || serverName.isBlank()) return;

        Optional<RegisteredServer> optTarget = resolveServer(serverName);
        if (optTarget.isEmpty()) {
            if (actor != null) sendResult(actor, false, "Unknown server: " + serverName);
            return;
        }

        RegisteredServer target = optTarget.get();
        String canonical = target.getServerInfo().getName(); // canonical casing from proxy

        // hub protection (always compare canonical)
        if (canonical.equalsIgnoreCase(hubServerName)) {
            if (actor != null) sendResult(actor, false, "Cannot kick players from the hub server.");
            return;
        }

        var connected = target.getPlayersConnected();
        if (connected.isEmpty()) {
            if (actor != null) sendResult(actor, true, "No players to kick on " + canonical);
            return;
        }

        Optional<RegisteredServer> optHub = resolveServer(hubServerName);

        boolean kickedAnyone = false;

        for (Player pl : connected) {
            if (pl == null) continue;

            // exclude admins/bypass
            if (pl.hasPermission("eventbridge.admin") || pl.hasPermission("eventbridge.bypass.kick")) continue;

            kickedAnyone = true;

            if (mode == KickMode.DISCONNECT || optHub.isEmpty()) {
                pl.disconnect(Component.text("You were removed from " + canonical));
            } else {
                pl.createConnectionRequest(optHub.get()).connect();
            }
        }

        if (actor != null) {
            if (kickedAnyone) sendResult(actor, true, "Kicked players from " + canonical);
            else sendResult(actor, true, "No non-admin players to kick on " + canonical);
        }
    }

    /** Admin implies bypass. Separate node also supported. */
    private boolean shouldBypassKick(Player p) {
        return p.hasPermission("eventbridge.admin")
                || p.hasPermission("eventbridge.bypass.kick");
    }




    private void handleNewsletterCreate(Player player, Envelope env) {
        if (!requireAdmin(player)) return;

        NewsletterCreateRequest req = Codec.decodePayload(env, NewsletterCreateRequest.class);
        if (req == null || req.pages == null || req.pages.isEmpty()) {
            sendResult(player, false, "Hold a written/writable book with at least one page, then send it again.");
            return;
        }

        int totalChars = req.pages.stream().filter(Objects::nonNull).mapToInt(String::length).sum();
        if (req.pages.size() > 100 || totalChars > 100_000) {
            sendResult(player, false, "Newsletter is too large.");
            return;
        }

        NewsletterContent n = new NewsletterContent();
        n.id = UUID.randomUUID().toString();
        n.title = (req.title == null || req.title.isBlank()) ? "Event Newsletter" : req.title.trim();
        if (n.title.length() > 64) n.title = n.title.substring(0, 64);
        n.author = (req.author == null || req.author.isBlank()) ? player.getUsername() : req.author.trim();
        n.pages = new ArrayList<>(req.pages);
        n.richTextComponents = req.richTextComponents;
        n.sentEpochMillis = System.currentTimeMillis();

        synchronized (stateLock) {
            newsletters.add(0, n);
            saveState();
        }

        sendResult(player, true, "Newsletter sent to the server mailbox: " + n.title);

        for (Player online : proxy.getAllPlayers()) {
            Component msg = Component.text("📬 New Event Newsletter: ")
                    .append(Component.text(n.title))
                    .append(Component.text("  [OPEN MAILBOX]")
                            .clickEvent(ClickEvent.runCommand("/mailbox"))
                            .hoverEvent(HoverEvent.showText(Component.text("Open your EventBridge mailbox"))));
            online.sendMessage(msg);
        }
    }

    private void sendNewsletterList(Player player) {
        NewsletterListSnapshot snap = new NewsletterListSnapshot();
        Set<String> read = newsletterReadByPlayer.getOrDefault(player.getUniqueId(), Collections.emptySet());

        synchronized (stateLock) {
            for (NewsletterContent n : newsletters) {
                if (n == null || n.id == null) continue;
                NewsletterSummary sum = new NewsletterSummary();
                sum.id = n.id;
                sum.title = n.title;
                sum.author = n.author;
                sum.sentEpochMillis = n.sentEpochMillis;
                sum.read = read.contains(n.id);
                if (!sum.read) snap.unreadCount++;
                snap.newsletters.add(sum);
            }
        }

        player.getCurrentServer().ifPresent(conn -> conn.sendPluginMessage(
                channel,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.NEWSLETTER_LIST_SNAPSHOT, snap)
        ));
    }

    private void handleNewsletterRead(Player player, Envelope env) {
        NewsletterReadRequest req = Codec.decodePayload(env, NewsletterReadRequest.class);
        if (req == null || req.id == null || req.id.isBlank()) return;

        NewsletterContent found = null;
        synchronized (stateLock) {
            for (NewsletterContent n : newsletters) {
                if (n != null && req.id.equals(n.id)) {
                    found = n;
                    break;
                }
            }
            if (found == null) {
                sendResult(player, false, "That newsletter no longer exists.");
                return;
            }
            newsletterReadByPlayer.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>()).add(req.id);
            saveState();
        }

        NewsletterContent payload = found;
        player.getCurrentServer().ifPresent(conn -> conn.sendPluginMessage(
                channel,
                Codec.encode(Proto.PROTOCOL_VERSION, Proto.NEWSLETTER_CONTENT, payload)
        ));
    }

    private int unreadNewsletterCount(UUID uuid) {
        Set<String> read = newsletterReadByPlayer.getOrDefault(uuid, Collections.emptySet());
        int count = 0;
        synchronized (stateLock) {
            for (NewsletterContent n : newsletters) {
                if (n != null && n.id != null && !read.contains(n.id)) count++;
            }
        }
        return count;
    }

    private void sendNewsletterLoginNotice(Player player) {
        int unread = unreadNewsletterCount(player.getUniqueId());
        if (unread <= 0) return;

        Component msg = Component.text("📬 You have " + unread + " unread Event Newsletter" + (unread == 1 ? "" : "s") + ". ")
                .append(Component.text("[OPEN MAILBOX]")
                        .clickEvent(ClickEvent.runCommand("/mailbox"))
                        .hoverEvent(HoverEvent.showText(Component.text("Read your server newsletters"))));
        player.sendMessage(msg);
    }

}
