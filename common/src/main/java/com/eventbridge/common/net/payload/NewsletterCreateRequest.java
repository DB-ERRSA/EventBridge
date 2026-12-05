package com.eventbridge.common.net.payload;

import java.util.ArrayList;
import java.util.List;

public final class NewsletterCreateRequest {
    public String title;
    public String author;
    public List<String> pages = new ArrayList<>();
    /** True when pages contain Adventure Gson component JSON instead of legacy plain page strings. */
    public boolean richTextComponents;

    public NewsletterCreateRequest() {}
}
