package kg.ecla.techmarket.model;

import java.nio.file.Path;
import java.time.LocalDateTime;

/** A backup that was saved: where, how many bytes and when. */
public record BackupResult(Path file, long size, LocalDateTime createdAt) {
}
