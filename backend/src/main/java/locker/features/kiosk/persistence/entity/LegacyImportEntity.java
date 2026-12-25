package locker.features.kiosk.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "legacy_imports")
public class LegacyImportEntity {
    @Id
    @Column(name = "import_key", length = 64)
    private String importKey;

    @Column(name = "source_path", nullable = false, columnDefinition = "text")
    private String sourcePath;

    @Column(name = "imported_at", nullable = false)
    private Instant importedAt;

    protected LegacyImportEntity() {}

    public LegacyImportEntity(String importKey, String sourcePath, Instant importedAt) {
        this.importKey = importKey;
        this.sourcePath = sourcePath;
        this.importedAt = importedAt;
    }
}
