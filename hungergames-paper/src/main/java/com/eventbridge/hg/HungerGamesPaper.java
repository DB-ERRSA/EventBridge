package com.eventbridge.hg;

import com.eventbridge.common.Proto;
import com.eventbridge.common.net.Codec;
import com.eventbridge.common.net.Envelope;
import com.eventbridge.common.net.payload.EventRuntimeComplete;
import com.eventbridge.common.net.payload.EventRuntimeStop;
import com.eventbridge.common.net.payload.HGStartRequest;
import com.eventbridge.hg.arena.HGArenaDefinitionPaper;
import com.eventbridge.hg.arena.HGArenaRegistryPaper;
import com.eventbridge.hg.listener.*;
import com.eventbridge.hg.runtime.*;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.Sound;
import java.io.File;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;


public final class HungerGamesPaper extends JavaPlugin implements PluginMessageListener {
    private HGGameSessionManager sessionManager;
    private HGArenaRegistryPaper arenaRegistry;
    private HGSpawnManager spawnManager;
    private HGPlayerListener playerListener;
    private HGArenaResetManager arenaResetManager;
    private HGLootChestManager lootChestManager;
    private HGUiManager uiManager;
    private HGStatsManager statsManager;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Could not create plugin data folder: " + getDataFolder().getAbsolutePath());
        }

        saveResource("arenas.yml", false);
        saveResource("loot.yml", false);
        this.sessionManager = new HGGameSessionManager(this);
        this.arenaRegistry = new HGArenaRegistryPaper();
        this.spawnManager = new HGSpawnManager();
        this.arenaResetManager = new HGArenaResetManager(this);
        this.lootChestManager = new HGLootChestManager(this);
        this.uiManager = new HGUiManager(this);
        this.playerListener = new HGPlayerListener(this);
        this.statsManager = new HGStatsManager(getDataFolder());
        this.statsManager.load();
        this.lootChestManager = new HGLootChestManager(this);
        this.lootChestManager.load(new File(getDataFolder(), "loot.yml"));


        Bukkit.getPluginManager().registerEvents(new HGDamageListener(this), this);
        Bukkit.getPluginManager().registerEvents(arenaResetManager, this);
        Bukkit.getPluginManager().registerEvents(new HGWorldListener(this), this);
        Bukkit.getPluginManager().registerEvents(new HGPvpListener(this), this);
        File arenasFile = new File(getDataFolder(), "arenas.yml");
        Bukkit.getPluginManager().registerEvents(new HGSpectatorListener(this), this);
        Bukkit.getMessenger().registerOutgoingPluginChannel(this, Proto.CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(this, Proto.CHANNEL, this);
        Bukkit.getScheduler().runTask(this, () -> {
            arenaRegistry.load(arenasFile);
        });

        Bukkit.getPluginManager().registerEvents(playerListener, this);
        Bukkit.getPluginManager().registerEvents(new HGDeathListener(this), this);



        getLogger().info("HungerGamesPaper enabled.");
    }

    public HGGameSessionManager sessionManager() {
        return sessionManager;
    }

    public HGStatsManager statsManager() {
        return statsManager;
    }

    public HGArenaRegistryPaper arenaRegistry() {
        return arenaRegistry;
    }

    public HGSpawnManager spawnManager() {
        return spawnManager;
    }

    public HGMatchRuntime activeMatch() {
        return sessionManager.activeMatch();
    }

    public HGArenaDefinitionPaper currentArena() {
        return sessionManager.currentArena();
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!Proto.CHANNEL.equals(channel)) return;



        Envelope env = Codec.decode(message);
        if (env == null) {
            getLogger().warning("[HG DEBUG] Envelope decode returned null");
            return;
        }



        if (Proto.HG_START.equals(env.type)) {
            getLogger().info("[HG DEBUG] HG_START received");

            HGStartRequest req = Codec.decodePayload(env, HGStartRequest.class);
            if (req == null) {
                getLogger().warning("[HG DEBUG] HGStartRequest decode returned null");
                return;
            }

            getLogger().info("[HG DEBUG] startMatch about to run: eventId="
                    + req.eventId + " arena=" + req.arenaId + " ruleset=" + req.rulesetId);

            sessionManager.start(req);
        }

        if (Proto.EVENT_RUNTIME_STOP.equals(env.type)) {
            getLogger().info("[HG STOP DEBUG] EVENT_RUNTIME_STOP received");
            EventRuntimeStop req = Codec.decodePayload(env, EventRuntimeStop.class);
            if (req == null || req.eventId == null) return;
            getLogger().info("[HG STOP DEBUG] eventId=" + req.eventId);

            HGMatchRuntime match = activeMatch();

            if (match != null && req.eventId.equals(match.eventId)) {
                Bukkit.broadcastMessage("§c[HG] Event stopped by admin.");
                sessionManager.stop(req.reason == null ? "Admin stopped event" : req.reason);
            }
        }
    }

    public void forceStopMatch(String reason) {
        HGMatchRuntime match = activeMatch();
        if (match == null) return;

        match.ended = true;
        match.active = false;
        match.countdownRunning = false;
        match.cancelledByAdmin = true;
        match.statsEligible = false;

        sendRuntimeState("CANCELLED", 0, null);

        Bukkit.broadcastMessage("§c[HG] Match cancelled: §7" + reason);
        if (uiManager != null) {
            uiManager.clearUi();
        }
        cancelRuntimeTasks();
        endMatchCleanup();
    }

    public void sendRuntimeState(String phase, int countdown, String winner) {
        sendGameSessionSnapshot(countdown, winner);
    }

    public void startMatch(HGStartRequest req) {

        getLogger().info("[HG] Starting match eventId=" + req.eventId + " arena=" + req.arenaId);

        HGArenaDefinitionPaper arena = arenaRegistry.get(req.arenaId);
        if (arena == null) {
            getLogger().warning("[HG] Arena not found: " + req.arenaId);
            return;
        }

        Set<UUID> participants = req.participants == null
                ? new HashSet<>()
                : new HashSet<>(req.participants);

        lootChestManager.scanAndFill(
                arena,
                req.lootTier == null ? "standard" : req.lootTier
        );

        HGMatchRuntime runtime = new HGMatchRuntime();

        sessionManager.setActiveSession(
                new HGGameSession(req, arena, runtime)
        );
        runtime.eventId = req.eventId;
        runtime.arenaId = req.arenaId;
        runtime.rulesetId = req.rulesetId;
        runtime.countdownRunning = true;
        runtime.active = false;
        runtime.ended = false;
        runtime.chestRefillEnabled = req.chestRefillEnabled;
        runtime.chestRefillDelaySeconds = req.chestRefillDelaySeconds;
        runtime.deathmatchEnabled = req.deathmatchEnabled;
        runtime.deathmatchDelaySeconds = req.deathmatchDelaySeconds;
        runtime.countdownSeconds = req.countdownSeconds;
        runtime.graceSeconds = req.graceSeconds;



        getLogger().info("[HG DEBUG] Online players for match start: " + Bukkit.getOnlinePlayers().size());

        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean participant = participants.contains(p.getUniqueId());

            if (!participant) {
                p.setGameMode(GameMode.SPECTATOR);
                runtime.spectators.add(p.getUniqueId());

                if (arena.spectatorSpawn != null) {
                    p.teleport(arena.spectatorSpawn);
                }

                p.sendMessage("§7[HG] You are spectating this event.");
                continue;
            }

            Location spawn = spawnManager.assignSpawn(arena, p.getUniqueId());

            if (spawn == null) {
                getLogger().warning("[HG] No spawn for " + p.getName());
                continue;
            }


            p.getInventory().clear();
            p.getEnderChest().clear();
            p.setHealth(20.0);
            p.setFoodLevel(20);
            p.setSaturation(20.0f);
            p.setFireTicks(0);
            p.setExp(0);
            p.setLevel(0);
            p.getActivePotionEffects().forEach(effect -> p.removePotionEffect(effect.getType()));
            p.teleport(spawn);
            p.setGameMode(GameMode.SURVIVAL);
            playerListener.freeze(p);
            runtime.statsEligible = req.participants != null && req.participants.size() >= 2;

            getLogger().info("[HG STATS] participants="
                    + (req.participants == null ? 0 : req.participants.size())
                    + " alive=" + runtime.alivePlayers.size()
                    + " eligible=" + runtime.statsEligible);

            runtime.participants.add(p.getUniqueId());
            runtime.alivePlayers.add(p.getUniqueId());
            runtime.joinTimeMillis.put(p.getUniqueId(), System.currentTimeMillis());
        }


        setupArenaBorder(arena);
        sendRuntimeState("COUNTDOWN", 10, null);
        startCountdown();
    }


    private void sendMatchSummaries() {
        if (activeMatch() == null) return;

        int totalPlayers = activeMatch().participants.size();



        for (UUID uuid : activeMatch().participants) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;

            int kills = activeMatch().kills.getOrDefault(uuid, 0);

            int placement;
            if (activeMatch().alivePlayers.contains(uuid)) {
                placement = 1;
            } else {
                int eliminatedIndex = activeMatch().placementOrder.indexOf(uuid);
                placement = eliminatedIndex < 0
                        ? totalPlayers
                        : totalPlayers - eliminatedIndex;
            }

            boolean won = placement == 1;
            if (activeMatch().statsEligible && activeMatch().endedNaturally && !activeMatch().cancelledByAdmin) {
            }

            long start = activeMatch().joinTimeMillis.getOrDefault(uuid, System.currentTimeMillis());
            long aliveSeconds = Math.max(0, (System.currentTimeMillis() - start) / 1000L);

            if (!activeMatch().statsEligible || !activeMatch().endedNaturally || activeMatch().cancelledByAdmin) {
                p.sendMessage("§7Stats were not recorded for this match.");
            }

            p.sendMessage("§8§m--------------------------");
            p.sendMessage("§d§lHunger Games Summary");
            p.sendMessage("§7Winner: §6" + (activeMatch().winnerName == null ? "None" : activeMatch().winnerName));
            p.sendMessage("§7Your Placement: §f#" + placement);
            p.sendMessage("§7Kills: §c" + kills);
            p.sendMessage("§7Alive Time: §f" + formatDuration(aliveSeconds));
            p.sendMessage("§8§m--------------------------");
        }



    }

    private String formatDuration(long seconds) {
        long mins = seconds / 60L;
        long secs = seconds % 60L;
        return mins + "m " + secs + "s";
    }

    private void setupArenaBorder(HGArenaDefinitionPaper arena) {
        if (arena == null || arena.boundsPos1 == null || arena.boundsPos2 == null) return;
        if (arena.boundsPos1.getWorld() == null) return;

        int minX = Math.min(arena.boundsPos1.getBlockX(), arena.boundsPos2.getBlockX());
        int maxX = Math.max(arena.boundsPos1.getBlockX(), arena.boundsPos2.getBlockX());
        int minZ = Math.min(arena.boundsPos1.getBlockZ(), arena.boundsPos2.getBlockZ());
        int maxZ = Math.max(arena.boundsPos1.getBlockZ(), arena.boundsPos2.getBlockZ());

        double centerX = (minX + maxX) / 2.0;
        double centerZ = (minZ + maxZ) / 2.0;

        double sizeX = Math.abs(maxX - minX);
        double sizeZ = Math.abs(maxZ - minZ);

        double size = Math.max(sizeX, sizeZ) + 4.0;

        org.bukkit.WorldBorder border = arena.boundsPos1.getWorld().getWorldBorder();
        border.setCenter(centerX, centerZ);
        border.setSize(size);
        border.setDamageAmount(0.2);
        border.setDamageBuffer(1.0);
        border.setWarningDistance(10);

        getLogger().info("[HG] Arena border set. Size=" + size);
    }

    private void setupDeathmatchBorder(HGArenaDefinitionPaper arena) {
        if (arena == null || arena.deathmatchCenter == null) return;
        if (arena.deathmatchCenter.getWorld() == null) return;

        org.bukkit.WorldBorder border = arena.deathmatchCenter.getWorld().getWorldBorder();
        border.setCenter(arena.deathmatchCenter);
        border.setSize(60.0);
        border.setDamageBuffer(0.0);
        border.setDamageAmount(8.0);
        border.setWarningDistance(10);
        border.setSize(10.0, 90L);

        getLogger().info("[HG] Deathmatch border set.");
    }

    private void startBorderDamageTask() {
        if (activeMatch() == null) return;

        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {

                if (activeMatch() == null || activeMatch().ended) {
                    cancel();
                    return;
                }

                org.bukkit.WorldBorder border =
                        currentArena()
                                .deathmatchCenter
                                .getWorld()
                                .getWorldBorder();

                for (UUID uuid : activeMatch().alivePlayers) {

                    Player p = Bukkit.getPlayer(uuid);

                    if (p == null || !p.isOnline()) {
                        continue;
                    }

                    Location loc = p.getLocation();

                    double size = border.getSize() / 2.0;

                    double dx = Math.abs(loc.getX() - border.getCenter().getX());
                    double dz = Math.abs(loc.getZ() - border.getCenter().getZ());

                    boolean outside = dx > size || dz > size;

                    if (!outside) {
                        continue;
                    }

                    p.damage(2.0);

                    p.sendActionBar("§c⚠ Outside the arena boundary");

                    p.sendTitle(
                            "§cRETURN TO ARENA",
                            "§7Storm damage active",
                            0,
                            20,
                            5
                    );
                }
            }
        };

        runnable.runTaskTimer(this, 20L, 20L);

        activeMatch().borderDamageTaskId = runnable.getTaskId();
    }

    private void resetWorldBorder() {
        if (currentArena() == null || currentArena().boundsPos1 == null || currentArena().boundsPos1.getWorld() == null) return;

        org.bukkit.WorldBorder border = currentArena().boundsPos1.getWorld().getWorldBorder();
        border.setCenter(0, 0);
        border.setSize(59999968.0);
        border.setDamageAmount(0.2);
        border.setDamageBuffer(5.0);
    }

    private void startCountdown() {
        if (activeMatch() == null) return;
        playMatchSound(Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.2f);
        final int countdown = Math.max(1, activeMatch().countdownSeconds);
        final int[] seconds = {countdown};

        sendRuntimeState("COUNTDOWN", seconds[0], null);
        activeMatch().countdownRunning = true;
        activeMatch().active = false;

        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeMatch() == null || activeMatch().ended) {
                    cancel();
                    return;
                }

                if (seconds[0] <= 0) {
                    playMatchSound(Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1.4f);
                    Bukkit.getOnlinePlayers().forEach(p -> {
                        if (activeMatch().alivePlayers.contains(p.getUniqueId())) {
                            playerListener.unfreeze(p);
                            p.sendTitle("§aFIGHT!", "", 0, 40, 10);
                        }
                    });

                    activeMatch().countdownRunning = false;
                    activeMatch().active = true;
                    refreshSpectatorVisibility();
                    sendRuntimeState("ACTIVE", 0, null);
                    getLogger().info("[HG] Match is now ACTIVE");

                    cancel();

                    activeMatch().gracePeriod = true;
                    sendRuntimeState("GRACE_PERIOD", 0, null);
                    uiManager.updateBossbar("§aFIGHT!", 1.0f, BossBar.Color.GREEN);
                    updateScoreboard("GRACE");
                    startGracePeriod(Math.max(0, activeMatch().graceSeconds));
                    return;
                }

                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (activeMatch().alivePlayers.contains(p.getUniqueId())) {
                        p.sendTitle("§e" + seconds[0], "§7Get ready", 0, 20, 5);
                    }
                }

                uiManager.updateBossbar(
                        "§eStarting in " + seconds[0] + "s",
                        seconds[0] / (float) countdown,
                        BossBar.Color.YELLOW
                );
                updateScoreboard("COUNTDOWN");

                sendRuntimeState("COUNTDOWN", seconds[0], null);
                updateScoreboard("COUNTDOWN");
                seconds[0]--;
            }
        };

        runnable.runTaskTimer(this, 0L, 20L);
        activeMatch().countdownTaskId = runnable.getTaskId();
    }

    private void startGracePeriod(int seconds) {
        if (activeMatch() == null) return;

        final int[] remaining = {seconds};

        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeMatch() == null || activeMatch().ended) {
                    cancel();
                    return;
                }

                if (remaining[0] <= 0) {
                    activeMatch().gracePeriod = false;
                    Bukkit.broadcastMessage("§c[HG] Grace period ended. PvP is now enabled.");
                    sendRuntimeState("ACTIVE", 0, null);
                    updateScoreboard("ACTIVE");

                    startChestRefillTimer();
                    startDeathmatchTimer();

                    cancel();
                    return;
                }

                uiManager.updateBossbar(
                        "§eGrace Period: " + remaining[0] + "s",
                        remaining[0] / (float) seconds,
                        BossBar.Color.YELLOW
                );
                updateScoreboard("GRACE");
                remaining[0]--;
            }
        };

        runnable.runTaskTimer(this, 0L, 20L);
        activeMatch().graceTaskId = runnable.getTaskId();
    }

    private void startChestRefillTimer() {
        if (activeMatch() == null) return;
        if (!activeMatch().chestRefillEnabled) return;
        if (activeMatch().chestRefillDelaySeconds <= 0) return;

        final int delaySeconds = activeMatch().chestRefillDelaySeconds;

        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeMatch() == null || activeMatch().ended) {
                    cancel();
                    return;
                }

                lootChestManager.refill();
                playMatchSound(Sound.BLOCK_CHEST_OPEN, 1.0f, 1.0f);
                Bukkit.broadcastMessage("§6[HG] Chests have been refilled.");
                sendRuntimeState("ACTIVE", 0, null);
                updateScoreboard("ACTIVE");

                activeMatch().chestRefillTaskId = null;
            }
        };

        runnable.runTaskLater(this, delaySeconds * 20L);
        activeMatch().chestRefillTaskId = runnable.getTaskId();
    }

    private void startDeathmatchTimer() {
        if (activeMatch() == null) return;
        if (!activeMatch().deathmatchEnabled) return;
        if (activeMatch().deathmatchDelaySeconds <= 0) return;

        final int[] remaining = {activeMatch().deathmatchDelaySeconds};

        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeMatch() == null || activeMatch().ended) {
                    cancel();
                    return;
                }

                if (activeMatch().alivePlayers.size() <= 1) {
                    cancel();
                    return;
                }

                if (remaining[0] <= 0) {
                    startDeathmatch();
                    cancel();
                    return;
                }

                if (remaining[0] == 60 || remaining[0] == 30 || remaining[0] == 10) {
                    Bukkit.broadcastMessage("§c[HG] Deathmatch begins in §e" + remaining[0] + "§c seconds.");
                }
                uiManager.updateBossbar(
                        "§cDeathmatch in " + remaining[0] + "s",
                        remaining[0] / (float) activeMatch().deathmatchDelaySeconds,
                        BossBar.Color.RED
                );
                updateScoreboard("ACTIVE");
                remaining[0]--;
            }
        };

        runnable.runTaskTimer(this, 0L, 20L);
        activeMatch().deathmatchTaskId = runnable.getTaskId();
    }

    private void startDeathmatch() {
        if (activeMatch() == null || currentArena() == null) return;
        if (currentArena().deathmatchCenter == null) {
            Bukkit.broadcastMessage("§c[HG] Deathmatch failed: no deathmatch center set.");
            return;
        }
        playMatchSound(Sound.ENTITY_WITHER_SPAWN, 0.8f, 1.0f);
        activeMatch().deathmatchStarted = true;

        Bukkit.broadcastMessage("§c[HG] Deathmatch has begun!");
        sendRuntimeState("DEATHMATCH", 0, null);

        uiManager.updateBossbar("§cDEATHMATCH", 1.0f, BossBar.Color.RED);
        updateScoreboard("DEATHMATCH");

        setupDeathmatchBorder(currentArena());
        startBorderDamageTask();

        int i = 0;
        for (UUID uuid : activeMatch().alivePlayers) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || !p.isOnline()) continue;

            Location base = currentArena().deathmatchCenter.clone();

            double angle = (2.0 * Math.PI * i) / Math.max(1, activeMatch().alivePlayers.size());
            double radius = 6.0;

            Location spot = base.add(
                    Math.cos(angle) * radius,
                    0,
                    Math.sin(angle) * radius
            );
            p.setHealth(20.0);
            p.setFoodLevel(20);
            p.setSaturation(20.0f);
            p.setFireTicks(0);
            p.setFallDistance(0.0f);
            p.getActivePotionEffects().forEach(effect ->
                    p.removePotionEffect(effect.getType())
            );
            p.teleport(spot);
            p.sendTitle("§cDEATHMATCH", "§7Fight to the end", 0, 50, 10);
            i++;
        }
    }

    public void checkForWinner() {

        if (!activeMatch().active && !activeMatch().gracePeriod && !activeMatch().deathmatchStarted) {
            return;
        }

        if (activeMatch() == null || activeMatch().ended) return;

        if (activeMatch().alivePlayers.size() > 1) return;
        playMatchSound(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        activeMatch().ended = true;
        activeMatch().active = false;
        activeMatch().countdownRunning = false;

        UUID winnerId = activeMatch().alivePlayers.stream().findFirst().orElse(null);

        String winnerName = null;

        if (winnerId == null) {
            Bukkit.broadcastMessage("§e[HG] Match ended with no winner.");
        } else {
            Player winner = Bukkit.getPlayer(winnerId);
            winnerName = winner != null ? winner.getName() : winnerId.toString();
            Bukkit.broadcastMessage("§a[HG] Winner: §f" + winnerName);
        }

        activeMatch().winnerName = winnerName;
        activeMatch().endedNaturally = true;
        if (!activeMatch().statsEligible) {
            Bukkit.broadcastMessage("§e[HG] Match ended, but stats were not recorded because there were not enough players.");
        }
        sendRuntimeState("ENDED", 0, winnerName);
        startCleanupCountdown(10);
    }

    public void handleRuntimeJoin(Player p) {
        if (activeMatch() == null || currentArena() == null) return;

        UUID id = p.getUniqueId();

        if (activeMatch().alivePlayers.contains(id)) {
            p.setGameMode(GameMode.SURVIVAL);
            p.sendMessage("§a[HG] You rejoined the active match.");
            refreshSpectatorVisibility();
            return;
        }

        p.setGameMode(GameMode.SPECTATOR);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline()) return;

            if (activeMatch() == null || currentArena() == null) return;

            if (activeMatch().eliminatedPlayers.contains(id)) {
                makeSpectator(p, "§7[HG] You rejoined as a spectator.");
            } else {
                makeSpectator(p, "§7[HG] You joined as a spectator.");
            }
        }, 20L);
    }

    private void updateScoreboard(String phase) {
        if (uiManager == null || activeMatch() == null) return;
        uiManager.updateSidebar(phase);
    }


    private void startCleanupCountdown(int seconds) {
        if (activeMatch() == null) return;

        final int[] remaining = {seconds};

        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeMatch() == null) {
                    cancel();
                    return;
                }

                if (remaining[0] <= 0) {
                    Bukkit.broadcastMessage("§c[HG] Server closing now.");
                    cancel();
                    endMatchCleanup();
                    return;
                }



                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendTitle("§cServer closing", "§e" + remaining[0] + " seconds", 0, 20, 5);
                }

                uiManager.updateBossbar(
                        "§cServer closing in " + remaining[0] + "s",
                        remaining[0] / (float) seconds,
                        BossBar.Color.PURPLE
                );
                updateScoreboard("CLEANUP");
                remaining[0]--;
            }
        };

        runnable.runTaskTimer(this, 0L, 20L);
        activeMatch().cleanupTaskId = runnable.getTaskId();
    }

    private void cancelRuntimeTasks() {
        if (activeMatch() == null) return;

        cancelTask(activeMatch().countdownTaskId);
        cancelTask(activeMatch().graceTaskId);
        cancelTask(activeMatch().chestRefillTaskId);
        cancelTask(activeMatch().deathmatchTaskId);
        cancelTask(activeMatch().cleanupTaskId);

        activeMatch().clearTaskIds();
    }

    private void cancelTask(Integer taskId) {
        if (taskId != null) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
    }

    private void playMatchSound(Sound sound, float volume, float pitch) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), sound, volume, pitch);
        }
    }

    public void sendGameSessionSnapshot(int countdown, String winner) {
        if (sessionManager == null || sessionManager.session() == null) return;

        var snap = sessionManager.session().snapshot();
        snap.countdownSeconds = countdown;

        if (winner != null) {
            snap.winner = winner;
        }

        byte[] payload = Codec.encode(
                Proto.PROTOCOL_VERSION,
                Proto.GAME_SESSION_SNAPSHOT,
                snap
        );

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPluginMessage(this, Proto.CHANNEL, payload);
            break;
        }
    }

    public void endMatchCleanup() {
        if (activeMatch() == null) return;

        Location lobby = currentArena() != null ? currentArena().lobbySpawn : null;

        for (Player p : Bukkit.getOnlinePlayers()) {
            playerListener.unfreeze(p);
            p.setGameMode(GameMode.SURVIVAL);
            p.getInventory().clear();
            p.setHealth(20.0);
            p.setFoodLevel(20);
            p.setFireTicks(0);
            p.getActivePotionEffects().forEach(effect -> p.removePotionEffect(effect.getType()));

            if (lobby != null) {
                p.teleport(lobby);
            }

            p.sendMessage("§7[HG] Match cleanup complete.");
        }

        sendRuntimeState("CLEANUP", 0, null);

        if (sessionManager != null && sessionManager.session() != null) {
            var result = sessionManager.session().result();

            byte[] resultPayload = Codec.encode(
                    Proto.PROTOCOL_VERSION,
                    Proto.GAME_RESULT,
                    result
            );

            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendPluginMessage(this, Proto.CHANNEL, resultPayload);
                break;
            }

            getLogger().info("[HG] Sent GAME_RESULT for " + result.eventId);
        }

        if (activeMatch().eventId != null) {
            EventRuntimeComplete complete =
                    new EventRuntimeComplete(activeMatch().eventId, activeMatch().winnerName);

            complete.statsEligible = activeMatch().statsEligible;
            complete.endedNaturally = activeMatch().endedNaturally;
            complete.cancelledByAdmin = activeMatch().cancelledByAdmin;

            for (UUID uuid : activeMatch().participants) {
                int kills = activeMatch().kills.getOrDefault(uuid, 0);

                int placement;
                if (activeMatch().alivePlayers.contains(uuid)) {
                    placement = 1;
                } else {
                    int eliminatedIndex = activeMatch().placementOrder.indexOf(uuid);
                    placement = eliminatedIndex < 0
                            ? activeMatch().participants.size()
                            : activeMatch().participants.size() - eliminatedIndex;
                }

                complete.killsByPlayer.put(uuid.toString(), kills);
                complete.placementByPlayer.put(uuid.toString(), placement);
            }

            byte[] payload = Codec.encode(
                    Proto.PROTOCOL_VERSION,
                    Proto.EVENT_RUNTIME_COMPLETE,
                    complete
            );

            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendPluginMessage(this, Proto.CHANNEL, payload);
                break;
            }

            getLogger().info("[HG] Sent EVENT_RUNTIME_COMPLETE for " + activeMatch().eventId);
        }

        cleanupArenaEntities();
        spawnManager.clearAssignments();
        lootChestManager.clearContainers();
        arenaResetManager.resetArena();
        resetWorldBorder();
        cancelRuntimeTasks();
        if (uiManager != null) {
            uiManager.clearUi();
        }

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            for (Player target : Bukkit.getOnlinePlayers()) {
                viewer.showPlayer(this, target);
            }
        }

        sendMatchSummaries();
        sessionManager.clearActiveSession();

        getLogger().info("[HG] Match cleanup complete.");
    }

    private void cleanupArenaEntities() {
        if (currentArena() == null || currentArena().boundsPos1 == null || currentArena().boundsPos2 == null) return;
        if (currentArena().boundsPos1.getWorld() == null) return;

        var world = currentArena().boundsPos1.getWorld();

        int minX = Math.min(currentArena().boundsPos1.getBlockX(), currentArena().boundsPos2.getBlockX());
        int maxX = Math.max(currentArena().boundsPos1.getBlockX(), currentArena().boundsPos2.getBlockX());
        int minY = Math.min(currentArena().boundsPos1.getBlockY(), currentArena().boundsPos2.getBlockY());
        int maxY = Math.max(currentArena().boundsPos1.getBlockY(), currentArena().boundsPos2.getBlockY());
        int minZ = Math.min(currentArena().boundsPos1.getBlockZ(), currentArena().boundsPos2.getBlockZ());
        int maxZ = Math.max(currentArena().boundsPos1.getBlockZ(), currentArena().boundsPos2.getBlockZ());

        world.getEntities().forEach(entity -> {
            if (entity instanceof Player) return;

            Location loc = entity.getLocation();
            if (loc.getBlockX() >= minX && loc.getBlockX() <= maxX
                    && loc.getBlockY() >= minY && loc.getBlockY() <= maxY
                    && loc.getBlockZ() >= minZ && loc.getBlockZ() <= maxZ) {
                entity.remove();
            }
        });
    }

    public void makeSpectator(Player p, String message) {
        if (activeMatch() == null || currentArena() == null || p == null) return;

        activeMatch().spectators.add(p.getUniqueId());
        activeMatch().alivePlayers.remove(p.getUniqueId());

        playerListener.unfreeze(p);

        p.setGameMode(GameMode.SPECTATOR);
        p.getInventory().clear();
        p.getInventory().setItem(
                0,
                com.eventbridge.hg.listener.HGSpectatorListener.spectatorCompass()
        );

        if (currentArena().spectatorSpawn != null) {
            p.teleport(currentArena().spectatorSpawn);
        }

        p.sendMessage(message);
        p.sendTitle("§7Spectating", "§f" + activeMatch().alivePlayers.size() + " players remain", 0, 40, 10);

        sendRuntimeState(
                activeMatch().deathmatchStarted ? "DEATHMATCH" :
                        activeMatch().gracePeriod ? "GRACE_PERIOD" :
                                activeMatch().active ? "ACTIVE" :
                                        activeMatch().countdownRunning ? "COUNTDOWN" : "WAITING",
                0,
                null
        );
        refreshSpectatorVisibility();
        updateScoreboard(activeMatch().deathmatchStarted ? "DEATHMATCH" : "SPECTATING");
    }

    public void refreshSpectatorVisibility() {
        if (activeMatch() == null) return;

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (viewer.equals(target)) continue;

                if (activeMatch().spectators.contains(target.getUniqueId())
                        && activeMatch().alivePlayers.contains(viewer.getUniqueId())) {
                    viewer.hidePlayer(this, target);
                } else {
                    viewer.showPlayer(this, target);
                }
            }
        }
    }

}