package com.hatkid.mkxpz.kif;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Sprite pack import and lookup. Plain Java, no Android. */
public final class SpriteFiles
{
    private SpriteFiles() {}

    private static final Pattern FUSION = Pattern.compile("(\\d+)\\.(\\d+)([a-z]*)\\.png");
    private static final Pattern SINGLE = Pattern.compile("(\\d+)(?:_\\d+)?([a-z]*)\\.png");

    public interface Progress { void update(int imported); }

    /** Where a ZIP entry belongs inside the game folder, or null to skip it. */
    static String target(String entry)
    {
        String path = entry.replace('\\', '/').toLowerCase(Locale.ROOT);
        String name = path.substring(path.lastIndexOf('/') + 1);
        // Sprite sheets use the same names but are not single sprites
        if (path.contains("spritesheet") || path.startsWith("__macosx/"))
            return null;
        Matcher f = FUSION.matcher(name);
        if (f.matches()) {
            boolean generated = ("/" + path).contains("/battlers/");
            return (generated ? "Graphics/Battlers/" : "Graphics/CustomBattlers/indexed/")
                + f.group(1) + "/" + name;
        }
        Matcher s = SINGLE.matcher(name);
        if (s.matches()) {
            if (("/" + path).contains("/battlers/"))
                return "Graphics/Battlers/" + name.substring(0, name.length() - 4 - s.group(2).length()) + "/" + name;
            return "Graphics/BaseSprites/" + name;
        }
        return null;
    }

    /** Unpacks the sprites in a ZIP into the game. Returns how many. */
    public static int importPack(InputStream in, File game, Progress p) throws IOException
    {
        int count = 0;
        byte[] buf = new byte[65536];
        Set<String> made = new HashSet<>();
        try (ZipInputStream zin = new ZipInputStream(new BufferedInputStream(in, 65536))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String to = e.isDirectory() ? null : target(e.getName());
                if (to == null)
                    continue;
                File out = new File(game, to);   // built from digits and a-z only
                File dir = out.getParentFile();
                if (made.add(dir.getPath()) && !dir.isDirectory() && !dir.mkdirs())
                    throw new IOException("Cannot create " + dir);
                File part = new File(dir, out.getName() + ".part");
                try (OutputStream os = new FileOutputStream(part)) {
                    int r;
                    while ((r = zin.read(buf)) > 0)
                        os.write(buf, 0, r);
                }
                if (!part.renameTo(out))
                    throw new IOException("Cannot save " + out);
                if (++count % 100 == 0 && p != null)
                    p.update(count);
            }
        }
        if (count == 0)
            throw new IOException("No sprites found. Expected PNG names like 25.png or 25.6a.png");
        return count;
    }

    /** All sprites on the phone, grouped by Pokedex number. */
    public static final class Index
    {
        public final Map<Integer, List<File>> base = new HashMap<>();
        public final Map<Integer, List<File>> asHead = new HashMap<>();
        public final Map<Integer, List<File>> asBody = new HashMap<>();
    }

    private static void add(Map<Integer, List<File>> map, String number, File f)
    {
        if (number.length() > 6) return;
        int n = Integer.parseInt(number);
        List<File> list = map.get(n);
        if (list == null) map.put(n, list = new ArrayList<>());
        list.add(f);
    }

    private static File[] list(File dir)
    {
        File[] files = dir.listFiles();
        if (files == null) return new File[0];
        Arrays.sort(files, (a, b) -> natural(a.getName()).compareTo(natural(b.getName())));
        return files;
    }

    private static String natural(String name)
    {
        Matcher m = Pattern.compile("\\d+").matcher(name);
        StringBuffer out = new StringBuffer();
        while (m.find())
            m.appendReplacement(out, String.format(Locale.ROOT, "%8s", m.group()).replace(' ', '0'));
        m.appendTail(out);
        return out.toString().replace(".png", " ");
    }

    public static Index scan(File game)
    {
        Index index = new Index();
        for (File f : list(new File(game, "Graphics/BaseSprites"))) {
            Matcher m = SINGLE.matcher(f.getName().toLowerCase(Locale.ROOT));
            if (m.matches()) add(index.base, m.group(1), f);
        }
        for (File head : list(new File(game, "Graphics/CustomBattlers/indexed")))
            for (File f : list(head)) {
                Matcher m = FUSION.matcher(f.getName().toLowerCase(Locale.ROOT));
                if (m.matches()) {
                    add(index.asHead, m.group(1), f);
                    add(index.asBody, m.group(2), f);
                }
            }
        return index;
    }
}
