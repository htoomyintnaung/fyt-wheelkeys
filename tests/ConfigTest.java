package dev.wheelkeys.editor;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class ConfigTest {
    private static int assertions;
    private static void check(boolean ok, String message) {
        assertions++;
        if (!ok) throw new AssertionError(message);
    }
    private static void rejects(String s, String description) throws Exception {
        try { KeyConfig.parse(s); throw new AssertionError("Accepted " + description); }
        catch (IOException expected) { assertions++; }
    }
    public static void main(String[] args) throws Exception {
        check(Actions.NAMES.length == 88, "Action catalog must match all dispatch slots");
        KeyConfig preset = KeyConfig.preset();
        String saved = preset.serialize();
        check(saved.split("\n").length == 88, "Exactly 88 entries");
        KeyConfig parsed = KeyConfig.parse(saved);
        for (int i=0;i<88;i++) check(parsed.actions[i] == ((i==2 || i==26)?3:i), "Wrong input " + i);
        check(parsed.names[2].equals("Joker"), "Joker name roundtrip");
        check(parsed.names[26].equals("Steering skip"), "Skip name roundtrip");
        check(parsed.namedCount()==2, "Only explicit names / remaps shown");
        check(parsed.changedCount()==2, "Both confirmed actions installed");
        StringBuilder numeric=new StringBuilder();for(int i=0;i<88;i++)numeric.append(i).append('\n');
        KeyConfig plain=KeyConfig.parse(numeric.toString());
        check(plain.actions[87]==87 && plain.namedCount()==0, "Numeric file import");
        String allOriginal = String.join("\n", Collections.nCopies(88, "-1")) + "\n";
        KeyConfig orig=KeyConfig.parse(allOriginal);
        check(orig.changedCount()==0 && orig.actions[3]==-1,"-1 is identity, not disable");
        check(KeyConfig.firmwareNumber("3: Name 87") == 3, "Leading number wins over comment digits");
        check(KeyConfig.firmwareNumber("Next = 3") == 3, "Firmware fallback last integer");
        check(KeyConfig.firmwareNumber("source 2 target 3") == 3, "Fallback positional parsing");
        check(KeyConfig.firmwareNumber("header without numbers") == null, "No integer");
        rejects("", "empty file");
        rejects(saved.substring(saved.indexOf('\n')+1), "87 entries");
        rejects(saved + "1: extra\n", "89 entries");
        rejects(saved.replaceFirst("0: Power", "88: Android keycode"), "out of range destination");
        rejects(saved.replaceFirst("0: Power", "-2: unsupported"), "unsupported negative");
        rejects(saved.replaceFirst("0: Power", "junk"), "malformed entry");
        check(KeyConfig.parse(saved.replace("\n","\r\n")).actions[26]==3,"CRLF import");
        parsed.names[26]="跳过 → song\nwith -> arrows";
        String clean=parsed.serialize();check(clean.split("\n").length==88,"Names cannot add lines");
        check(KeyConfig.parse(clean).names[26].equals("跳过 → song with → arrows"),"Unicode names roundtrip");
        Path dir=Files.createTempDirectory("wheelkeys-test-");File live=dir.resolve("keys.txt").toFile();
        try {
            KeyFiles.save(live,null,saved);
            check(KeyFiles.text(KeyFiles.read(live)).equals(saved),"New live file saved");
            check(!KeyFiles.backupFile(live).exists(),"No fabricated backup on first save");
            KeyConfig edited=KeyConfig.parse(saved);edited.actions[7]=8;
            KeyFiles.save(live,saved.getBytes(StandardCharsets.UTF_8),edited.serialize());
            check(KeyFiles.text(KeyFiles.read(KeyFiles.backupFile(live))).equals(saved),"Exact backup of original");
            try { KeyFiles.save(live,saved.getBytes(StandardCharsets.UTF_8),saved);throw new AssertionError("Conflict accepted"); }
            catch(IOException expected){assertions++;}
            check(KeyConfig.parse(KeyFiles.text(KeyFiles.read(live))).actions[7]==8,"Conflict leaves live file intact");
            try {KeyFiles.save(live,KeyFiles.read(live),"3\n");throw new AssertionError("Invalid save accepted");}
            catch(IOException expected){assertions++;}
            check(KeyConfig.parse(KeyFiles.text(KeyFiles.read(live))).actions[7]==8,"Bad save leaves live file intact");
            try {KeyFiles.read(new ByteArrayInputStream(new byte[131073]));throw new AssertionError("Oversize accepted");}
            catch(IOException expected){assertions++;}
        } finally {
            try(java.util.stream.Stream<Path> paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(IOException ignored){}});}
        }
        System.out.println("PASS · " + assertions + " assertions: format, presets, roundtrips, backups, conflict detection");
    }
}
