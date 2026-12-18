package com.agentai.lokerradar.source;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Both boards are Next.js apps and ship their listing data in __NEXT_DATA__. */
public final class NextDataPage {

    private static final Pattern NEXT_DATA =
            Pattern.compile("<script id=\"__NEXT_DATA__\"[^>]*>(.*?)</script>", Pattern.DOTALL);

    private NextDataPage() {
    }

    public static JsonNode read(String html) {
        if (html == null || html.isBlank()) {
            throw new IllegalStateException("empty response body");
        }
        Matcher matcher = NEXT_DATA.matcher(html);
        if (!matcher.find()) {
            throw new IllegalStateException("no __NEXT_DATA__ in page");
        }
        return new ObjectMapper().readTree(matcher.group(1));
    }
}
