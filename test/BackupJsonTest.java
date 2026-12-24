import models.Crop;
import models.Field;
import models.WorkHistory;
import org.junit.Test;
import utils.BackupJson;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BackupJsonTest {

    @Test
    public void escapeHandlesQuotesAndControls() {
        assertEquals("a\\\"b\\\\c\\nd", BackupJson.escape("a\"b\\c\nd"));
        assertEquals(null, BackupJson.escape(null));
    }

    @Test
    public void buildIncludesAllSectionsAndReferences() {
        Crop crop = new Crop();
        crop.setName("トマト \"test\"");
        Field field = new Field();
        field.setName("第一圃場");
        WorkHistory w = new WorkHistory();
        w.setDate(LocalDate.of(2026, 4, 1));
        w.setStartTime(LocalTime.of(9, 0));
        w.setEndTime(LocalTime.of(10, 0));
        w.setField(field);
        w.setCrop(crop);
        w.setContent("播種");
        String json = BackupJson.build("muse", List.of(crop), List.of(field), List.of(w), List.of(), List.of());
        assertTrue(json.contains("\"format\": \"open-agriculture-diary-backup\""));
        assertTrue(json.contains("\"crops\": ["));
        assertTrue(json.contains("トマト \\\"test\\\""));
        assertTrue(json.contains("\"fieldName\": \"第一圃場\""));
        assertTrue(json.contains("\"soilDiagnostics\": []"));
        assertTrue(json.contains("\"myPesticides\": []"));
    }

    @Test
    public void buildWithNoDataIsValidShape() {
        String json = BackupJson.build("muse", List.of(), List.of(), List.of(), List.of(), List.of());
        assertTrue(json.contains("\"crops\": []"));
        assertTrue(json.endsWith("}\n"));
    }
}
