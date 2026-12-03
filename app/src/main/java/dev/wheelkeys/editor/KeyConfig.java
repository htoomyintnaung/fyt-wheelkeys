package dev.wheelkeys.editor;

import java.io.*;
import java.util.*;
import java.util.regex.*;

/** Mirrors the firmware's positional parser, with validation before accepting a file. */
public final class KeyConfig {
    public static final int COUNT = 88;
    public final int[] actions = new int[COUNT];
    public final String[] names = new String[COUNT];
    public KeyConfig() {
        for (int i = 0; i < COUNT; i++) { actions[i] = i; names[i] = ""; }
    }
    public static KeyConfig preset() {
        KeyConfig c = new KeyConfig();
        c.names[2] = "Joker"; c.actions[2] = 3;
        c.names[26] = "Steering skip"; c.actions[26] = 3;
        return c;
    }
    public boolean visible(int i) { return !names[i].isEmpty() || (actions[i] != i && actions[i] != -1); }
    public String title(int i) { return names[i].isEmpty() ? Actions.source(i) : names[i]; }
    public int namedCount() { int n = 0; for (int i = 0; i < COUNT; i++) if (visible(i)) n++; return n; }
    public int changedCount() { int n = 0; for (int i = 0; i < COUNT; i++) if (actions[i] != i && actions[i] != -1) n++; return n; }
    public static String cleanName(String s) {
        String v = s.replaceAll("[\\p{Cntrl}]", " ").replace("->", "→").trim();
        return v.length() > 60 ? v.substring(0, 60) : v;
    }
    public String serialize() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < COUNT; i++) {
            b.append(actions[i]).append(": ");
            if (!names[i].isEmpty()) b.append(cleanName(names[i])).append(" -> ");
            b.append(Actions.name(actions[i])).append('\n');
        }
        return b.toString();
    }
    public static KeyConfig parse(String text) throws IOException {
        if (text.length() > 131072) throw new IOException("File is too large to be a keys.txt mapping.");
        KeyConfig c = new KeyConfig();
        int entry = 0, lineNo = 0;
        BufferedReader r = new BufferedReader(new StringReader(text));
        String line;
        while ((line = r.readLine()) != null) {
            lineNo++;
            Integer value = firmwareNumber(line);
            if (value == null) {
                if (!line.trim().isEmpty()) throw new IOException("Line " + lineNo + " has no valid action number.");
                continue;
            }
            if (entry == COUNT) throw new IOException("More than 88 entries. This can crash the firmware parser.");
            if (value < -1 || value >= COUNT) throw new IOException("Unsupported action " + value + " on line " + lineNo + ". Use -1 or 0–87.");
            c.actions[entry] = value;
            int colon = line.indexOf(':');
            if (colon >= 0) {
                String label = line.substring(colon + 1).trim();
                int arrow = label.indexOf(" -> ");
                if (arrow >= 0) c.names[entry] = cleanName(label.substring(0, arrow));
            }
            entry++;
        }
        if (entry != COUNT) throw new IOException("Found " + entry + " entries; this editor requires all 88. A short file leaves stale mappings in the firmware.");
        return c;
    }
    static Integer firmwareNumber(String line) {
        String[] colonParts = line.split(":");
        if (colonParts.length >= 2) {
            try { return Integer.valueOf(colonParts[0].trim()); } catch (NumberFormatException ignored) {}
        }
        String[] tokens = line.replaceAll("[^0-9\\-]", " ").trim().split("\\s+");
        for (int i = tokens.length - 1; i >= 0; i--) {
            try { return Integer.valueOf(tokens[i]); } catch (NumberFormatException ignored) {}
        }
        return null;
    }
}
