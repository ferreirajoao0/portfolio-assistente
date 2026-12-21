package com.example.portfolioassistente.service;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class MarkdownCleaner {

    private static final Pattern COMMENTS = Pattern.compile("<!--.*?-->", Pattern.DOTALL);
    private static final Pattern PICTURE = Pattern.compile("<picture.*?</picture>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_IMG = Pattern.compile("<img\\b[^>]*>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern ALT = Pattern.compile("alt=\"([^\"]*)\"");
    private static final Pattern MD_IMG = Pattern.compile("!\\[([^\\]]*)\\]\\(([^)]*)\\)");
    private static final Pattern HTML_LINK = Pattern.compile("<a\\b[^>]*?href=\"([^\"]*)\"[^>]*>(.*?)</a>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern BLOCK_TAGS = Pattern.compile(
            "</?(h[1-6]|p|tr|td|th|table|div|br|li|ul|ol|em|strong|summary|details)\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANY_TAG = Pattern.compile("<[^>]+>");

    private static final String BADGE_HOST = "img.shields.io";

    private MarkdownCleaner() {
    }

    public static String clean(String text) {
        if (text == null) {
            return null;
        }
        String t = COMMENTS.matcher(text).replaceAll("");
        t = PICTURE.matcher(t).replaceAll("");

        // <img>: só os badges (shields.io) viram texto, usando o "alt"; o resto some
        t = HTML_IMG.matcher(t).replaceAll(m -> Matcher.quoteReplacement(badgeText(m.group())));
        // ![alt](url): mesma regra
        t = MD_IMG.matcher(t).replaceAll(m ->
                Matcher.quoteReplacement(m.group(2).contains(BADGE_HOST) ? m.group(1) : ""));

        // <a href="...">texto</a> vira [texto](link); sem texto, some
        t = HTML_LINK.matcher(t).replaceAll(m -> {
            String label = m.group(2).replaceAll("\\s+", " ").trim();
            return Matcher.quoteReplacement(label.isEmpty() ? "" : "[" + label + "](" + m.group(1) + ")");
        });

        t = BLOCK_TAGS.matcher(t).replaceAll("\n");
        t = ANY_TAG.matcher(t).replaceAll("");

        t = Arrays.stream(t.split("\n")).map(String::strip).collect(Collectors.joining("\n"));
        t = t.replaceAll("\n{3,}", "\n\n");
        return t.strip();
    }

    private static String badgeText(String imgTag) {
        if (!imgTag.contains(BADGE_HOST)) {
            return "";
        }
        Matcher alt = ALT.matcher(imgTag);
        return alt.find() ? alt.group(1) : "";
    }
}