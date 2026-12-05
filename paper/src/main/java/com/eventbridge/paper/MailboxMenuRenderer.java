package com.eventbridge.paper;

import com.eventbridge.common.net.payload.NewsletterListSnapshot;
import com.eventbridge.common.net.payload.NewsletterSummary;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public final class MailboxMenuRenderer {
    private MailboxMenuRenderer() {}

    public static void render(Inventory inv, NewsletterListSnapshot snap) {
        inv.clear();

        ItemStack header = new ItemStack(snap != null && snap.unreadCount > 0 ? Material.CHEST : Material.ENDER_CHEST);
        ItemMeta hm = header.getItemMeta();
        hm.setDisplayName("§b§lEvent Newsletter Mailbox");
        List<String> hl = new ArrayList<>();
        int unread = snap == null ? 0 : snap.unreadCount;
        hl.add(unread > 0 ? "§e" + unread + " unread newsletter" + (unread == 1 ? "" : "s") : "§aYou're all caught up!");
        hl.add("§7Click a newsletter below to read it.");
        hm.setLore(hl);
        header.setItemMeta(hm);
        inv.setItem(49, header);

        if (snap == null || snap.newsletters == null || snap.newsletters.isEmpty()) {
            ItemStack empty = new ItemStack(Material.PAPER);
            ItemMeta em = empty.getItemMeta();
            em.setDisplayName("§7No newsletters yet");
            em.setLore(List.of("§8Server updates will appear here."));
            empty.setItemMeta(em);
            inv.setItem(22, empty);
            return;
        }

        int slot = 0;
        for (NewsletterSummary n : snap.newsletters) {
            if (n == null || n.id == null || slot >= 45) break;
            ItemStack it = new ItemStack(n.read ? Material.BOOK : Material.WRITTEN_BOOK);
            ItemMeta im = it.getItemMeta();
            im.setDisplayName((n.read ? "§7" : "§e§lNEW §r§f") + safe(n.title, "Event Newsletter"));
            List<String> lore = new ArrayList<>();
            lore.add("§7From: §f" + safe(n.author, "ERRSA Events Staff"));
            lore.add("§7Sent: §f" + formatTime(n.sentEpochMillis));
            lore.add("");
            lore.add(n.read ? "§7Click to read again." : "§aClick to open and mark as read.");
            im.setLore(lore);
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "NEWSLETTER_OPEN");
            im.getPersistentDataContainer().set(EventBridgeKeys.NEWSLETTER_ID, PersistentDataType.STRING, n.id);
            it.setItemMeta(im);
            inv.setItem(slot++, it);
        }
    }

    private static String formatTime(long epoch) {
        if (epoch <= 0L) return "Unknown";
        return new SimpleDateFormat("MMM d, yyyy h:mm a").format(new Date(epoch));
    }

    private static String safe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
