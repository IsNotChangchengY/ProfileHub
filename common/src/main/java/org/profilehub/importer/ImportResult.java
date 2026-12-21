package org.profilehub.importer;

import java.nio.file.Path;
import java.util.Map;

public record ImportResult(Status status, Path backup, String detail, Map<String, FileState> files) {
    public enum Status { SUCCESS, NOT_WRITTEN, ROLLED_BACK, INCOMPLETE }
    public enum FileState { ORIGINAL, REPLACED, RESTORED, CONFLICT, FAILED }

    public ImportResult {
        files = Map.copyOf(files);
    }

    public boolean successful() {
        return status == Status.SUCCESS;
    }

    static ImportResult rejected(String reason) {
        return new ImportResult(Status.NOT_WRITTEN, null, reason, Map.of());
    }
}
