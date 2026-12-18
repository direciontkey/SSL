package schemelite;

import arc.scene.style.Drawable;
import arc.scene.ui.TextButton;
import arc.scene.ui.layout.Cell;
import arc.scene.ui.layout.Table;
import arc.util.Log;
import arc.util.Reflect;
import mindustry.game.Schematic;
import mindustry.gen.Icon;
import mindustry.gen.Tex;
import mindustry.ui.FileChooser;
import mindustry.ui.Styles;
import mindustry.ui.dialogs.BaseDialog;
import mindustry.ui.dialogs.SchematicsDialog;

import static arc.Core.*;
import static mindustry.Vars.*;

/**
 * The vanilla schematics dialog with one change: importing goes through {@link LargeSchematics},
 * because the vanilla reader refuses everything bigger than 128x128.
 */
public class LargeSchematicsDialog extends SchematicsDialog {

    @Override
    public void showImport() {
        new ImportDialog().show();
    }

    /** Stores an imported schematic and shows it, the same way the vanilla dialog does. */
    private void imported(Schematic schematic) {
        schematic.removeSteamID();
        schematics.add(schematic);

        // both methods are private in the vanilla dialog
        try {
            Reflect.invoke(SchematicsDialog.class, this, "setup", null);
        } catch (Throwable error) {
            Log.err("Failed to refresh the schematics list", error);
        }
        try {
            Reflect.invoke(SchematicsDialog.class, this, "checkTags", new Object[] { schematic }, Schematic.class);
        } catch (Throwable error) {
            Log.err("Failed to add the tags of the schematic", error);
        }

        showInfo(schematic);
    }

    public class ImportDialog extends BaseDialog {

        public ImportDialog() {
            super("@editor.export");
            addCloseButton();

            cont.pane(pane -> {
                pane.margin(10f);
                pane.table(Tex.button, t -> {
                    t.defaults().size(280f, 60f).left();

                    if (steam) button(t, "browseworkshop", Icon.book, () -> platform.openWorkshop()).row();

                    button(t, "copy.import", Icon.copy, () -> {
                        try {
                            imported(LargeSchematics.readBase64(app.getClipboardText()));
                            ui.showInfoFade("@schematic.saved");
                        } catch (Throwable error) {
                            ui.showException(error);
                        }
                    }).disabled(b -> app.getClipboardText() == null || !app.getClipboardText().startsWith(schematicBaseStart)).row();

                    button(t, "importfile", Icon.download, () -> FileChooser.open(schematicExtension).submit(file -> {
                        try {
                            imported(LargeSchematics.read(file));
                        } catch (Throwable error) {
                            ui.showException(error);
                        }
                    })).row();
                });
            });
        }

        private Cell<TextButton> button(Table table, String text, Drawable image, Runnable listener) {
            return table.button("@schematic." + text, image, Styles.flatt, () -> {
                hide();
                listener.run();
            }).marginLeft(12f);
        }
    }
}
