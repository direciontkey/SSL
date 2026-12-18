package schemelite;

import arc.files.Fi;
import arc.math.geom.Point2;
import arc.struct.IntMap;
import arc.struct.Seq;
import arc.struct.StringMap;
import arc.util.Log;
import arc.util.Reflect;
import arc.util.Structs;
import arc.util.io.Reads;
import arc.util.serialization.Base64Coder;
import mindustry.content.Blocks;
import mindustry.core.Version;
import mindustry.ctype.ContentType;
import mindustry.game.Schematic;
import mindustry.game.Schematic.Stile;
import mindustry.game.Schematics;
import mindustry.io.JsonIO;
import mindustry.io.SaveFileReader;
import mindustry.io.TypeIO;
import mindustry.world.Block;
import mindustry.world.blocks.legacy.LegacyBlock;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.InflaterInputStream;

import static mindustry.Vars.*;

/**
 * A schematics loader that is not limited to 128x128.
 * <p>
 * The vanilla loader throws on any schematic with a side longer than 128 tiles, so such schematics are kept in
 * files with the {@link #largeExtension} extension: the vanilla loader skips those and this one reads them.
 * Based on ModedSchematics from Scheme Size by xzxADIxzx, cut down to this single job.
 */
public class LargeSchematics extends Schematics {

    /** Extension of the schematic files that the vanilla loader can't read. */
    public static final String largeExtension = "mtls";

    /** The vanilla loader refuses schematics that have a side longer than this. */
    public static final int vanillaLimit = 128;

    /** Copy paste from {@link Schematics}. */
    private static final byte[] header = { 'm', 's', 'c', 'h' };

    /** Foo's client reads large schematics on its own, so there is nothing to move or fix there. */
    private static final boolean isFoos = Structs.contains(Version.class.getDeclaredFields(), field -> field.getName().equals("foos"));

    /** How many oversized .msch files were renamed to .mtls while loading. */
    public int converted;

    // region loading and saving

    @Override
    public void loadSync() {
        super.loadSync();
        loadLarge();
    }

    /** Loads every schematic file that the vanilla loader skips or can't read. Safe to call more than once. */
    public void loadLarge() {
        for (Fi file : schematicDirectory.list()) {
            try {
                loadLarge(file);
            } catch (Throwable error) {
                Log.err("Failed to read schematic from file '@'", file);
                Log.err(error);
            }
        }
    }

    private void loadLarge(Fi file) throws IOException {
        boolean large = file.extension().equals(largeExtension);
        if (!large && !(file.extension().equals(schematicExtension) && isTooLarge(file))) return;

        // already loaded by an earlier pass
        if (isLoaded(file)) return;

        Fi target = large ? file : toLargeExtension(file);
        if (!target.equals(file)) converted++;

        all().add(read(target));
    }

    private boolean isLoaded(Fi file) {
        return all().contains(schematic -> file.equals(schematic.file));
    }

    @Override
    public void add(Schematic schematic) {
        super.add(schematic);

        // the vanilla loader would choke on a large .msch next time, so store it as .mtls right away
        Fi file = schematic.file;
        if (isFoos || file == null || !file.extension().equals(schematicExtension)) return;

        if (schematic.width > vanillaLimit || schematic.height > vanillaLimit) schematic.file = toLargeExtension(file);
    }

    /** Renames the file to the large extension. Returns the new file, or the same one if it couldn't be renamed. */
    private static Fi toLargeExtension(Fi file) {
        Fi dest = file.parent().child(file.nameWithoutExtension() + "." + largeExtension);
        if (dest.exists() || !file.file().renameTo(dest.file())) return file;
        return dest;
    }

    private static boolean isTooLarge(Fi file) {
        if (isFoos) return false;

        try (DataInputStream stream = new DataInputStream(file.read())) {
            for (byte b : header)
                if (stream.read() != b) return false; // missing header

            stream.read(); // schematic version

            try (DataInputStream data = new DataInputStream(new InflaterInputStream(stream))) {
                return data.readShort() > vanillaLimit || data.readShort() > vanillaLimit; // width and height
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    // endregion
    // region reading

    public static Schematic readBase64(String schematic) {
        try {
            return read(new ByteArrayInputStream(Base64Coder.decode(schematic.trim())));
        } catch (IOException error) {
            throw new RuntimeException(error);
        }
    }

    public static Schematic read(Fi file) throws IOException {
        Schematic schematic = read(new DataInputStream(file.read(1024)));
        schematic.file = file;

        if (!schematic.tags.containsKey("name")) schematic.tags.put("name", file.nameWithoutExtension());

        return schematic;
    }

    /** Copy paste from {@link Schematics}, without the size check. */
    public static Schematic read(InputStream input) throws IOException {
        for (byte b : header)
            if (input.read() != b) throw new IOException("Not a schematic file (missing header).");

        int ver = input.read();

        try (DataInputStream stream = new DataInputStream(new InflaterInputStream(input))) {
            short width = stream.readShort(), height = stream.readShort();

            StringMap map = new StringMap();
            int tags = stream.readUnsignedByte();
            for (int i = 0; i < tags; i++)
                map.put(stream.readUTF(), stream.readUTF());

            String[] labels = null;
            try { // try to read the categories, but skip if it fails
                labels = JsonIO.read(String[].class, map.get("labels", "[]"));
            } catch (Exception ignored) {}

            IntMap<Block> blocks = new IntMap<>();
            byte length = stream.readByte();
            for (int i = 0; i < length; i++) {
                String name = stream.readUTF();
                Block block = content.getByName(ContentType.block, SaveFileReader.fallback.get(name, name));
                blocks.put(i, block == null || block instanceof LegacyBlock ? Blocks.air : block);
            }

            int total = stream.readInt();
            Seq<Stile> tiles = new Seq<>(total);
            for (int i = 0; i < total; i++) {
                Block block = blocks.get(stream.readByte());
                int position = stream.readInt();
                Object config = ver == 0 ?
                        Reflect.invoke(Schematics.class, "mapConfig", new Object[] { block, stream.readInt(), position }, Block.class, int.class, int.class) :
                        TypeIO.readObject(Reads.get(stream));
                if (block != Blocks.air)
                    tiles.add(new Stile(block, Point2.x(position), Point2.y(position), config, stream.readByte()));
            }

            Schematic out = new Schematic(tiles, map, width, height);
            if (labels != null) out.labels.addAll(labels);
            return out;
        }
    }

    // endregion
}
