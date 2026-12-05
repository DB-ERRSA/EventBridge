package com.eventbridge.paper;

import com.eventbridge.common.model.ServerInfo;
import com.eventbridge.common.model.StateSnapshot;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public final class EbWhitelistTab implements TabCompleter {

    private final EventBridgePaper plugin;

    public EbWhitelistTab(EventBridgePaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!(sender instanceof Player p)) return List.of();
        if (!p.hasPermission("eventbridge.admin")) return List.of();

        // /ebwhitelist <add|remove|list> <server> <player>
        if (args.length == 1) {
            return prefix(args[0], List.of("add", "remove", "list"));
        }

        if (args.length == 2) {
            // server suggestions from the last snapshot cached on Paper
            return prefix(args[1], getServerNamesFor(p.getUniqueId()));
        }

        if (args.length == 3) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("add") || sub.equals("remove")) {
                // suggest online player names as convenience
                return prefix(args[2], plugin.getServer().getOnlinePlayers()
                        .stream().map(pl -> pl.getName()).collect(Collectors.toList()));
            }
        }

        return List.of();
    }

    private List<String> getServerNamesFor(UUID playerId) {
        StateSnapshot snap = plugin.getLastSnapshot(playerId);
        if (snap == null || snap.servers == null) return List.of();
        List<String> names = new ArrayList<>();
        for (ServerInfo si : snap.servers) {
            if (si != null && si.name != null && !si.name.isBlank()) names.add(si.name);
        }
        // keep deterministic ordering
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    private static List<String> prefix(String raw, List<String> options) {
        String a = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(a))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }
}
