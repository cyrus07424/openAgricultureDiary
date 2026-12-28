import org.junit.Test;
import utils.BackupImport;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BackupImportTest {

    private static final String SAMPLE = "{"
            + "\"format\": \"open-agriculture-diary-backup\", \"version\": 1,"
            + "\"crops\": [{\"id\": 1, \"name\": \"トマト\", \"introduced\": \"2026-04-01T00:00:00Z\", \"discontinued\": null},"
            + " {\"id\": 2, \"name\": \"\", \"introduced\": null, \"discontinued\": null}],"
            + "\"fields\": [{\"id\": 1, \"name\": \"第一圃場\", \"northEastLatitude\": 35.1, \"northEastLongitude\": 138.1,"
            + " \"southWestLatitude\": 35.0, \"southWestLongitude\": 138.0},"
            + " {\"id\": 2, \"name\": \"不正な圃場\", \"northEastLatitude\": 35.0, \"northEastLongitude\": 138.0,"
            + " \"southWestLatitude\": 35.1, \"southWestLongitude\": 138.1}],"
            + "\"workHistories\": [{\"id\": 1}], \"soilDiagnostics\": [], \"myPesticides\": [{\"id\": 1}, {\"id\": 2}]"
            + "}";

    @Test
    public void parseKeepsValidEntriesAndSkipsInvalidOnes() {
        BackupImport.Parsed parsed = BackupImport.parse(SAMPLE);
        assertEquals(1, parsed.crops.size());
        assertEquals("トマト", parsed.crops.get(0).getName());
        assertTrue(parsed.crops.get(0).getIntroduced() != null);
        assertEquals(1, parsed.fields.size());
        assertEquals("第一圃場", parsed.fields.get(0).getName());
        assertEquals(2, parsed.errors.size());
    }

    @Test
    public void parseCountsDeferredSections() {
        BackupImport.Parsed parsed = BackupImport.parse(SAMPLE);
        assertEquals(3, parsed.deferredCount);
    }

    @Test
    public void parseRejectsWrongFormatAndBrokenJson() {
        assertTrue(BackupImport.parse("{\"format\": \"other\"}").errors.contains("invalid-format"));
        assertTrue(BackupImport.parse("not json").errors.contains("invalid-json"));
        assertTrue(BackupImport.parse("{\"format\": \"open-agriculture-diary-backup\", \"version\": 99}")
                .errors.contains("unsupported-version"));
    }

    @Test
    public void parseAcceptsPlainIsoDatesAndEmptyBackup() {
        BackupImport.Parsed parsed = BackupImport.parse("{"
                + "\"format\": \"open-agriculture-diary-backup\", \"version\": 1,"
                + "\"crops\": [{\"name\": \"きゅうり\", \"introduced\": \"2026-05-01\"}], \"fields\": []}");
        assertEquals(1, parsed.crops.size());
        assertTrue(parsed.errors.isEmpty());
        BackupImport.Parsed empty = BackupImport.parse(
                "{\"format\": \"open-agriculture-diary-backup\", \"version\": 1, \"crops\": [], \"fields\": []}");
        assertEquals(0, empty.crops.size());
        assertEquals(0, empty.deferredCount);
        assertTrue(empty.errors.isEmpty());
    }
}
