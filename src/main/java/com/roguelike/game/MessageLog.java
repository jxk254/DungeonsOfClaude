package com.roguelike.game;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** A rolling log of coloured game messages. */
public class MessageLog {

    public record Entry(String text, Color color) {}

    private static final int MAX = 200;
    private final Deque<Entry> entries = new ArrayDeque<>();

    public static final Color DEFAULT = new Color(0xCFCFCF);
    public static final Color GOOD = new Color(0x7CD05A);
    public static final Color BAD = new Color(0xE0503C);
    public static final Color MAGIC = new Color(0xC08CFF);
    public static final Color WARN = new Color(0xE8D24A);
    public static final Color SYSTEM = new Color(0x6FD0E0);

    public void add(String text) { add(text, DEFAULT); }

    public void add(String text, Color color) {
        entries.addLast(new Entry(text, color));
        while (entries.size() > MAX) entries.removeFirst();
    }

    /** The most recent {@code n} entries, oldest first. */
    public List<Entry> latest(int n) {
        List<Entry> all = new ArrayList<>(entries);
        int from = Math.max(0, all.size() - n);
        return all.subList(from, all.size());
    }
}
