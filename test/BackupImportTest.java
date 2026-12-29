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
            + "\"workHistories\": [{\"id\": 1, \"date\": \"2026-06-01\", \"startTime\": \"08:00\", \"endTime\": \"09:30\","
            + " \"fieldId\": 1, \"fieldName\": \"第一圃場\", \"cropId\": 1, \"cropName\": \"トマト\", \"pesticideId\": 7, \"content\": \"除草\"},"
            + " {\"id\": 2, \"date\": \"not-a-date\", \"content\": \"不正\"}],"
            + "\"soilDiagnostics\": [{\"id\": 1, \"diagnosticDate\": \"2026-05-01\", \"fieldId\": 1, \"fieldName\": \"第一圃場\","
            + " \"cec\": 12.5, \"phH2O\": 6.4}],"
            + "\"myPesticides\": [{\"id\": 7, \"registrationId\": 3, \"registrationNumber\": \"12345\","
            + " \"pesticideName\": \"テスト剤\", \"dilution\": \"1000\", \"sprayVolume\": \"100L\","
            + " \"stockQuantity\": 2.5, \"stockUnit\": \"L\", \"notes\": null},"
            + " {\"id\": 8, \"registrationNumber\": \"\", \"dilution\": \"500\"}]"
            + "}";

    @Test
    public void parseKeepsValidEntriesAndSkipsInvalidOnes() {
        BackupImport.Parsed parsed = BackupImport.parse(SAMPLE);
        assertEquals(1, parsed.crops.size());
        assertEquals("トマト", parsed.crops.get(0).getName());
        assertTrue(parsed.crops.get(0).getIntroduced() != null);
        assertEquals(Long.valueOf(1L), parsed.cropSourceIds.get(0));
        assertEquals(1, parsed.fields.size());
        assertEquals("第一圃場", parsed.fields.get(0).getName());
        assertEquals(Long.valueOf(1L), parsed.fieldSourceIds.get(0));
        // Invalid entries: empty crop name, inverted field bounds,
        // bad work-history date, my-pesticide without registration number.
        assertEquals(4, parsed.errors.size());
    }

    @Test
    public void parseRestoresRemainingSectionsWithSourceReferences() {
        BackupImport.Parsed parsed = BackupImport.parse(SAMPLE);
        assertEquals(0, parsed.deferredCount);

        assertEquals(1, parsed.myPesticides.size());
        BackupImport.ParsedMyPesticide pesticide = parsed.myPesticides.get(0);
        assertEquals("12345", pesticide.registrationNumber);
        assertEquals(Long.valueOf(7L), pesticide.sourceId);
        assertEquals("1000", pesticide.definition.getDilution());
        assertEquals(0, pesticide.definition.getStockQuantity().compareTo(new java.math.BigDecimal("2.5")));

        assertEquals(1, parsed.soilDiagnostics.size());
        BackupImport.ParsedSoilDiagnostic diagnostic = parsed.soilDiagnostics.get(0);
        assertEquals(Long.valueOf(1L), diagnostic.sourceFieldId);
        assertEquals(java.time.LocalDate.of(2026, 5, 1), diagnostic.diagnostic.getDiagnosticDate());
        assertEquals(0, diagnostic.diagnostic.getPhH2O().compareTo(new java.math.BigDecimal("6.4")));

        assertEquals(1, parsed.workHistories.size());
        BackupImport.ParsedWorkHistory workHistory = parsed.workHistories.get(0);
        assertEquals(Long.valueOf(1L), workHistory.sourceFieldId);
        assertEquals(Long.valueOf(1L), workHistory.sourceCropId);
        assertEquals(Long.valueOf(7L), workHistory.sourcePesticideId);
        assertEquals("除草", workHistory.workHistory.getContent());
        assertEquals(java.time.LocalTime.of(8, 0), workHistory.workHistory.getStartTime());
    }

    @Test
    public void parseRejectsNegativeStockAndBadTimes() {
        BackupImport.Parsed parsed = BackupImport.parse("{"
                + "\"format\": \"open-agriculture-diary-backup\", \"version\": 1,"
                + "\"myPesticides\": [{\"registrationNumber\": \"1\", \"stockQuantity\": -1}],"
                + "\"workHistories\": [{\"date\": \"2026-06-01\", \"startTime\": \"25:00\"}]}");
        assertEquals(0, parsed.myPesticides.size());
        assertEquals(0, parsed.workHistories.size());
        assertEquals(2, parsed.errors.size());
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
        assertTrue(empty.isEmpty());
        assertTrue(empty.errors.isEmpty());
    }
}
