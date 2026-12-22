package net.litelauncher.frontend.popup;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.frontend.canvas.PixelCanvas;

import javax.swing.TransferHandler;
import java.awt.Point;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Accepts a file dragged from another application. */
public final class FileDropArea extends TransferHandler {

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final String extension;
    private final Consumer<Path> onDrop;
    private transient BooleanSupplier enabled = () -> true;

    /** @param extension of the files to look for, an empty one means any file */
    public FileDropArea(int x, int y, int width, int height, String extension, Consumer<Path> onDrop) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.extension = extension;
        this.onDrop = onDrop;
    }

    public void setEnabledWhen(BooleanSupplier condition) {
        enabled = condition;
    }

    @Override
    public boolean canImport(TransferSupport support) {
        if (!support.isDrop() || !support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
                || !enabled.getAsBoolean() || !contains(support)) {
            return false;
        }
        support.setDropAction(COPY);
        return true;
    }

    private boolean contains(TransferSupport support) {
        int scale = ((PixelCanvas) support.getComponent()).scale();
        Point point = support.getDropLocation().getDropPoint();
        int dropX = point.x / scale;
        int dropY = point.y / scale;
        return dropX >= x && dropX < x + width && dropY >= y && dropY < y + height;
    }

    @Override
    public boolean importData(TransferSupport support) {
        if (!canImport(support)) {
            return false;
        }
        try {
            List<?> files = (List<?>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
            for (Object item : files) {
                File file = (File) item;
                if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(extension)) {
                    onDrop.accept(file.toPath());
                    return true;
                }
            }
        } catch (UnsupportedFlavorException | IOException exception) {
            LauncherLog.error("Unable to read the dropped file.", exception);
        }
        return false;
    }
}
