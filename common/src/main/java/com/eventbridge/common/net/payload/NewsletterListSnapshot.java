package com.eventbridge.common.net.payload;

import java.util.ArrayList;
import java.util.List;

public final class NewsletterListSnapshot {
    public List<NewsletterSummary> newsletters = new ArrayList<>();
    public int unreadCount;

    public NewsletterListSnapshot() {}
}
