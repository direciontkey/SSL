package schemelite;

import arc.util.Log;
import mindustry.game.Schematics;
import mindustry.mod.Mod;

import static arc.Core.*;
import static mindustry.Vars.*;

/**
 * Raises the schematic size limit and makes the game able to load, save, import and export schematics that large.
 * There is no HUD, no buttons, no keybinds and no tools in this mod, on purpose.
 */
public class SchemeSizeLite extends Mod {

    /** New schematic size limit, in tiles. */
    public static final int maxSize = 512;

    /** The replacement loader, or null if something else had already replaced the vanilla one. */
    public static LargeSchematics loader;

    public SchemeSizeLite() {
        // since the 136th build the limit is a plain field, so no tricks are needed
        maxSchematicSize = maxSize;

        // nothing to replace on a server, and nothing to do if the loader was replaced already:
        // the mod was reimported through the mods dialog, or another mod got there first
        if (headless || schematics == null || schematics.getClass() != Schematics.class) return;

        assets.load(schematics = loader = new LargeSchematics());
        assets.unload(Schematics.class.getSimpleName()); // prevent dual loading
    }

    @Override
    public void init() {
        if (headless) return;

        if (loader == null) {
            Log.warn("Scheme Size Lite: the schematic loader was replaced by something else, so this mod does nothing.");
            return;
        }

        // second pass over the schematics folder, in case the game loaded the schematics again after our loader ran
        loader.loadLarge();

        // the vanilla dialog can't import schematics bigger than 128x128
        ui.schematics = new LargeSchematicsDialog();

        if (loader.converted > 0) ui.showOkText("@rename.name", "@rename.text", () -> {});
    }
}
