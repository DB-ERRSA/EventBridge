package com.eventbridge.spleef;

import com.eventbridge.common.Proto;
import com.eventbridge.common.net.Codec;
import com.eventbridge.common.net.Envelope;
import com.eventbridge.common.net.payload.EventRuntimeComplete;
import com.eventbridge.common.net.payload.EventRuntimeStop;
import com.eventbridge.common.net.payload.SpleefStartRequest;
import com.eventbridge.spleef.arena.SpleefArenaDefinitionPaper;
import com.eventbridge.spleef.arena.SpleefArenaRegistryPaper;
import com.eventbridge.spleef.listener.SpleefBlockListener;
import com.eventbridge.spleef.listener.SpleefPlayerListener;
import com.eventbridge.spleef.listener.SpleefPvpListener;
import com.eventbridge.spleef.listener.SpleefWorldListener;
import com.eventbridge.spleef.runtime.*;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class SpleefPaper extends JavaPlugin implements PluginMessageListener {

    private SpleefGameSessionManager sessionManager;
    private SpleefArenaRegistryPaper arenaRegistry;
    private SpleefSpawnManager spawnManager;
    private SpleefPlayerListener playerListener;
    private SpleefUiManager uiManager;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Could not create plugin data folder: " + getDataFolder().getAbsolutePath());
        }

        saveResource("arenas.yml", false);

        this.sessionManager = new SpleefGameSessionManager(this);
        this.arenaRegistry = new SpleefArenaRegistryPaper();
        this.spawnManager = new SpleefSpawnManager();
        this.playerListener = new SpleefPlayerListener(this);
        this.uiManager = new SpleefUiManager(this);

        File arenasFile = new File(getDataFolder(), "arenas.yml");

        Bukkit.getMessenger().registerOutgoingPluginChannel(this, Proto.CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(this, Proto.CHANNEL, this);

        Bukkit.getScheduler().runTask(this, () -> arenaRegistry.load(arenasFile));

        Bukkit.getPluginManager().registerEvents(playerListener, this);
        Bukkit.getPluginManager().registerEvents(new SpleefWorldListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SpleefPvpListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SpleefBlockListener(this), this);

        getLogger().info("SpleefPaper enabled.");
    }

    public SpleefGameSessionManager sessionManager() {
        return sessionManager;
    }

    public SpleefArenaRegistryPaper arenaRegistry() {
        return arenaRegistry;
    }

    public SpleefSpawnManager spawnManager() {
        return spawnManager;
    }

    public SpleefMatchRuntime activeMatch() {
        return sessionManager.activeMatch();
    }

    public SpleefArenaDefinitionPaper currentArena() {
        return sessionManager.currentArena();
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!Proto.CHANNEL.equals(channel)) return;

        Envelope env = Codec.decode(message);
        if (env == null) {
            getLogger().warning("[Spleef] Envelope decode returned null.");
            return;
        }

        if (Proto.SPLEEF_START.equals(env.type)) {
            SpleefStartRequest req = Codec.decodePayload(env, SpleefStartRequest.class);
            if (req == null) {
                getLogger().warning("[Spleef] SpleefStartRequest decode returned null.");
                return;
            }

            getLogger().info("[Spleef] SPLEEF_START received eventId=" + req.eventId + " arena=" + req.arenaId);
            sessionManager.start(req);
            return;
        }

        if (Proto.EVENT_RUNTIME_STOP.equals(env.type)) {
            EventRuntimeStop req = Codec.decodePayload(env, EventRuntimeStop.class);
            if (req == null || req.eventId == null) return;

            SpleefMatchRuntime match = activeMatch();
            if (match != null && req.eventId.equals(match.eventId)) {
                Bukkit.broadcastMessage("§c[Spleef] Event stopped by admin.");
                sessionManager.stop(req.reason == null ? "Admin stopped event" : req.reason);
            }
        }
    }

    public void startMatch(SpleefStartRequest req) {
        getLogger().info("[Spleef] Starting match eventId=" + req.eventId + " arena=" + req.arenaId);

        SpleefArenaDefinitionPaper arena = arenaRegistry.get(req.arenaId);
        if (arena == null) {
            getLogger().warning("[Spleef] Arena not found: " + req.arenaId);
            return;
        }

        Set<UUID> participants = req.participants == null
                ? new HashSet<>()
                : new HashSet<>(req.participants);

        SpleefMatchRuntime runtime = new SpleefMatchRuntime();

        sessionManager.setActiveSession(
                new SpleefGameSession(req, arena, runtime)
        );

        runtime.eventId = req.eventId;
        runtime.arenaId = req.arenaId;
        runtime.countdownSeconds = Math.max(1, req.countdownSeconds);
        runtime.deathY = req.deathY;
        runtime.countdownRunning = true;
        runtime.active = false;
        runtime.ended = false;

        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean participant = participants.contains(p.getUniqueId());

            if (!participant) {
                p.setGameMode(GameMode.SPECTATOR);
                p.sendMessage("§7[Spleef] You are spectating this event.");
                continue;
            }

            Location spawn = spawnManager.assignSpawn(arena, p.getUniqueId());
            if (spawn == null) {
                getLogger().warning("[Spleef] No spawn for " + p.getName());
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
            p.getInventory().addItem(new ItemStack(Material.DIAMOND_SHOVEL));

            playerListener.freeze(p);

            runtime.participants.add(p.getUniqueId());
            runtime.alivePlayers.add(p.getUniqueId());
        }


        sendRuntimeState("COUNTDOWN", runtime.countdownSeconds, null);
        startCountdown();
    }

    public void forceStopMatch(String reason) {
        SpleefMatchRuntime match = activeMatch();
        if (match == null) return;

        match.ended = true;
        match.active = false;
        match.countdownRunning = false;
        match.cancelledByAdmin = true;

        sendRuntimeState("CANCELLED", 0, null);
        Bukkit.broadcastMessage("§c[Spleef] Match cancelled: §7" + reason);

        cancelRuntimeTasks();
        endMatchCleanup();
    }


    private void startCountdown() {
        if (activeMatch() == null) return;

        final int countdown = Math.max(1, activeMatch().countdownSeconds);
        final int[] seconds = {countdown};

        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeMatch() == null || activeMatch().ended) {
                    cancel();
                    return;
                }

                if (seconds[0] <= 0) {
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        if (activeMatch().alivePlayers.contains(p.getUniqueId())) {
                            playerListener.unfreeze(p);
                            p.sendTitle("§aGO!", "§7Break the floor!", 0, 40, 10);
                            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 1.6f);
                        }
                    }

                    activeMatch().countdownRunning = false;
                    activeMatch().active = true;

                    sendRuntimeState("ACTIVE", 0, null);
                    uiManager.updateBossbar("§aSPLEEF ACTIVE", 1.0f, BossBar.Color.GREEN);

                    startFallCheckTask();

                    cancel();
                    return;
                }

                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (activeMatch().alivePlayers.contains(p.getUniqueId())) {
                        p.sendTitle("§e" + seconds[0], "§7Get ready", 0, 20, 5);
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.2f);
                    }
                }

                uiManager.updateBossbar(
                        "§eSpleef starts in " + seconds[0] + "s",
                        seconds[0] / (float) countdown,
                        BossBar.Color.YELLOW
                );

                sendRuntimeState("COUNTDOWN", seconds[0], null);
                seconds[0]--;
            }
        };

        runnable.runTaskTimer(this, 0L, 20L);
        activeMatch().countdownTaskId = runnable.getTaskId();
    }

    private void startFallCheckTask() {
        if (activeMatch() == null) return;

        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeMatch() == null || activeMatch().ended) {
                    cancel();
                    return;
                }

                for (UUID uuid : new HashSet<>(activeMatch().alivePlayers)) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p == null || !p.isOnline()) continue;

                    if (p.getLocation().getY() <= activeMatch().deathY) {
                        eliminatePlayer(p);
                    }
                }

                checkForWinner();
            }
        };

        runnable.runTaskTimer(this, 20L, 20L);
        activeMatch().fallCheckTaskId = runnable.getTaskId();
    }

    public void eliminatePlayer(Player p) {
        if (activeMatch() == null || p == null) return;
        UUID id = p.getUniqueId();

        if (!activeMatch().alivePlayers.remove(id)) return;

        activeMatch().eliminatedPlayers.add(id);
        activeMatch().placementOrder.add(id);

        p.setGameMode(GameMode.SPECTATOR);
        p.sendTitle("§cEliminated", "§7You fell!", 0, 40, 10);
        p.sendMessage("§c[Spleef] You were eliminated.");

        Bukkit.broadcastMessage("§e[Spleef] §f" + p.getName() + " §7was eliminated. §f"
                + activeMatch().alivePlayers.size() + " §7remain.");

        checkForWinner();
    }

    public void checkForWinner() {
        if (activeMatch() == null || activeMatch().ended) return;
        if (!activeMatch().active) return;
        if (activeMatch().alivePlayers.size() > 1) return;

        activeMatch().ended = true;
        activeMatch().active = false;
        activeMatch().countdownRunning = false;
        activeMatch().endedNaturally = true;

        UUID winnerId = activeMatch().alivePlayers.stream().findFirst().orElse(null);
        String winnerName = null;

        if (winnerId == null) {
            Bukkit.broadcastMessage("§e[Spleef] Match ended with no winner.");
        } else {
            Player winner = Bukkit.getPlayer(winnerId);
            winnerName = winner != null ? winner.getName() : winnerId.toString();
            Bukkit.broadcastMessage("§a[Spleef] Winner: §f" + winnerName);
        }

        activeMatch().winnerName = winnerName;
        sendRuntimeState("ENDED", 0, winnerName);
        startCleanupCountdown(10);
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

                remaining[0]--;
            }
        };

        runnable.runTaskTimer(this, 0L, 20L);
        activeMatch().cleanupTaskId = runnable.getTaskId();
    }

    private void cancelRuntimeTasks() {
        if (activeMatch() == null) return;

        cancelTask(activeMatch().countdownTaskId);
        cancelTask(activeMatch().fallCheckTaskId);
        cancelTask(activeMatch().cleanupTaskId);

        activeMatch().clearTaskIds();
    }

    private void cancelTask(Integer taskId) {
        if (taskId != null) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
    }

    public void sendRuntimeState(String phase, int countdown, String winner) {
        sendGameSessionSnapshot(countdown, winner);
    }

    public void sendGameSessionSnapshot(int countdown, String winner) {
        if (sessionManager == null || sessionManager.session() == null) return;

        var snap = sessionManager.session().snapshot();
        snap.countdownSeconds = countdown;
        if (winner != null) snap.winner = winner;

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

        sendRuntimeComplete();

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

            p.sendMessage("§7[Spleef] Match cleanup complete.");
        }


        cancelRuntimeTasks();

        if (uiManager != null) {
            uiManager.clearUi();
        }

        restoreBrokenBlocks();
        spawnManager.clearAssignments();
        sessionManager.clearActiveSession();

        getLogger().info("[Spleef] Match cleanup complete.");
    }

    private void restoreBrokenBlocks() {
        SpleefMatchRuntime match = activeMatch();
        if (match == null) return;

        match.brokenBlocks.forEach((loc, data) -> {
            if (loc == null || data == null || loc.getWorld() == null) return;
            loc.getBlock().setBlockData(data, false);
        });

        match.brokenBlocks.clear();
    }

    private void sendRuntimeComplete() {
        if (activeMatch() == null || activeMatch().eventId == null) return;

        EventRuntimeComplete complete =
                new EventRuntimeComplete(activeMatch().eventId, activeMatch().winnerName);

        complete.statsEligible = activeMatch().participants.size() >= 2;
        complete.endedNaturally = activeMatch().endedNaturally;
        complete.cancelledByAdmin = activeMatch().cancelledByAdmin;

        int total = activeMatch().participants.size();

        for (UUID uuid : activeMatch().participants) {
            int placement;
            if (activeMatch().alivePlayers.contains(uuid)) {
                placement = 1;
            } else {
                int eliminatedIndex = activeMatch().placementOrder.indexOf(uuid);
                placement = eliminatedIndex < 0 ? total : total - eliminatedIndex;
            }

            complete.killsByPlayer.put(uuid.toString(), 0);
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
    }
}