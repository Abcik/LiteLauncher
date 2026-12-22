package net.litelauncher.backend.download;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.i18n.I18n;

import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Makes sure that files are on disk and downloads the missing ones in parallel. */
public final class DownloadService {

    public void download(DownloadFile file, TaskMonitor monitor) throws DownloadException {
        download(List.of(file), monitor);
    }

    public void download(List<DownloadFile> files, TaskMonitor monitor) throws DownloadException {
        monitor.checkCancelled();
        Collection<DownloadFile> unique = uniqueByPath(files);
        if (unique.isEmpty()) {
            return;
        }

        DownloadProgress progress = new DownloadProgress(unique, monitor);
        String checking = I18n.text("progress.checkingFiles");
        DownloadBatch batch = new DownloadBatch(progress, monitor);
        for (DownloadFile file : unique) {
            monitor.checkCancelled();
            if (file.isPresent()) {
                progress.fileAlreadyPresent(file);
            } else if (file.url().isBlank()) {
                throw new DownloadException("There is no download address for " + file);
            } else {
                batch.add(file);
            }
            progress.reportSometimes(checking);
        }
        progress.report(checking);
        LauncherLog.info("Download check: total=" + unique.size() + ", missing=" + batch.size());

        batch.run();
    }

    private static Collection<DownloadFile> uniqueByPath(List<DownloadFile> files) {
        Map<Path, DownloadFile> result = new LinkedHashMap<>();
        for (DownloadFile file : files) {
            result.putIfAbsent(file.path().normalize(), file);
        }
        return result.values();
    }
}
