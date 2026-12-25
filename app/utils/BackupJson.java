package utils;

import models.Crop;
import models.Field;
import models.MyPesticide;
import models.PesticideRegistration;
import models.SoilDiagnostic;
import models.WorkHistory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Builds the full backup document (issue #116, export increment):
 * every record owned by one user as a single JSON document.
 * References between records are kept as ids plus human readable
 * names so the file stays usable without a database. Import is not
 * part of this increment.
 */
public final class BackupJson {

    private BackupJson() {
    }

    public static String escape(String value) {
        if (value == null) {
            return null;
        }
        StringBuilder out = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                case '\b': out.append("\\b"); break;
                case '\f': out.append("\\f"); break;
                default:
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
            }
        }
        return out.toString();
    }

    private static String str(String value) {
        return value == null ? "null" : "\"" + escape(value) + "\"";
    }

    private static String num(Number value) {
        return value == null ? "null" : value.toString();
    }

    private static String dec(BigDecimal value) {
        return value == null ? "null" : value.toPlainString();
    }

    public static String build(String username,
                               List<Crop> crops,
                               List<Field> fields,
                               List<WorkHistory> workHistories,
                               List<SoilDiagnostic> soilDiagnostics,
                               List<MyPesticide> myPesticides) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"format\": \"open-agriculture-diary-backup\",\n");
        json.append("  \"version\": 1,\n");
        json.append("  \"exportedAt\": ").append(str(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))).append(",\n");
        json.append("  \"user\": ").append(str(username)).append(",\n");

        json.append("  \"crops\": [");
        for (int i = 0; i < crops.size(); i++) {
            Crop c = crops.get(i);
            if (i > 0) json.append(",");
            json.append("\n    {\"id\": ").append(num(c.getId()))
                .append(", \"name\": ").append(str(c.getName()))
                .append(", \"introduced\": ").append(str(c.getIntroduced() == null ? null : c.getIntroduced().toInstant().toString()))
                .append(", \"discontinued\": ").append(str(c.getDiscontinued() == null ? null : c.getDiscontinued().toInstant().toString()))
                .append("}");
        }
        json.append(crops.isEmpty() ? "],\n" : "\n  ],\n");

        json.append("  \"fields\": [");
        for (int i = 0; i < fields.size(); i++) {
            Field f = fields.get(i);
            if (i > 0) json.append(",");
            json.append("\n    {\"id\": ").append(num(f.getId()))
                .append(", \"name\": ").append(str(f.getName()))
                .append(", \"northEastLatitude\": ").append(num(f.getNorthEastLatitude()))
                .append(", \"northEastLongitude\": ").append(num(f.getNorthEastLongitude()))
                .append(", \"southWestLatitude\": ").append(num(f.getSouthWestLatitude()))
                .append(", \"southWestLongitude\": ").append(num(f.getSouthWestLongitude()))
                .append("}");
        }
        json.append(fields.isEmpty() ? "],\n" : "\n  ],\n");

        json.append("  \"workHistories\": [");
        for (int i = 0; i < workHistories.size(); i++) {
            WorkHistory w = workHistories.get(i);
            if (i > 0) json.append(",");
            json.append("\n    {\"id\": ").append(num(w.getId()))
                .append(", \"date\": ").append(str(w.getDate() == null ? null : w.getDate().toString()))
                .append(", \"startTime\": ").append(str(w.getStartTime() == null ? null : w.getStartTime().toString()))
                .append(", \"endTime\": ").append(str(w.getEndTime() == null ? null : w.getEndTime().toString()))
                .append(", \"fieldId\": ").append(w.getField() == null ? "null" : num(w.getField().getId()))
                .append(", \"fieldName\": ").append(str(w.getField() == null ? null : w.getField().getName()))
                .append(", \"cropId\": ").append(w.getCrop() == null ? "null" : num(w.getCrop().getId()))
                .append(", \"cropName\": ").append(str(w.getCrop() == null ? null : w.getCrop().getName()))
                .append(", \"pesticideId\": ").append(w.getPesticide() == null ? "null" : num(w.getPesticide().getId()))
                .append(", \"content\": ").append(str(w.getContent()))
                .append("}");
        }
        json.append(workHistories.isEmpty() ? "],\n" : "\n  ],\n");

        json.append("  \"soilDiagnostics\": [");
        for (int i = 0; i < soilDiagnostics.size(); i++) {
            SoilDiagnostic s = soilDiagnostics.get(i);
            if (i > 0) json.append(",");
            json.append("\n    {\"id\": ").append(num(s.getId()))
                .append(", \"diagnosticDate\": ").append(str(s.getDiagnosticDate() == null ? null : s.getDiagnosticDate().toString()))
                .append(", \"fieldId\": ").append(s.getField() == null ? "null" : num(s.getField().getId()))
                .append(", \"fieldName\": ").append(str(s.getField() == null ? null : s.getField().getName()))
                .append(", \"cec\": ").append(dec(s.getCec()))
                .append(", \"ec\": ").append(dec(s.getEc()))
                .append(", \"phH2O\": ").append(dec(s.getPhH2O()))
                .append(", \"phKCL\": ").append(dec(s.getPhKCL()))
                .append(", \"nh4N\": ").append(dec(s.getNh4N()))
                .append(", \"no3N\": ").append(dec(s.getNo3N()))
                .append(", \"availableNitrogen\": ").append(dec(s.getAvailableNitrogen()))
                .append(", \"p2O5\": ").append(dec(s.getP2O5()))
                .append(", \"phosphorusAbsorptionCoefficient\": ").append(dec(s.getPhosphorusAbsorptionCoefficient()))
                .append(", \"k2O\": ").append(dec(s.getK2O()))
                .append(", \"caO\": ").append(dec(s.getCaO()))
                .append(", \"mgO\": ").append(dec(s.getMgO()))
                .append(", \"humus\": ").append(dec(s.getHumus()))
                .append("}");
        }
        json.append(soilDiagnostics.isEmpty() ? "],\n" : "\n  ],\n");

        json.append("  \"myPesticides\": [");
        for (int i = 0; i < myPesticides.size(); i++) {
            MyPesticide m = myPesticides.get(i);
            PesticideRegistration r = m.getPesticideRegistration();
            if (i > 0) json.append(",");
            json.append("\n    {\"id\": ").append(num(m.getId()))
                .append(", \"registrationId\": ").append(r == null ? "null" : num(r.getId()))
                .append(", \"registrationNumber\": ").append(str(r == null ? null : r.getRegistrationNumber()))
                .append(", \"pesticideName\": ").append(str(r == null ? null : r.getPesticideName()))
                .append(", \"dilution\": ").append(str(m.getDilution()))
                .append(", \"sprayVolume\": ").append(str(m.getSprayVolume()))
                .append(", \"stockQuantity\": ").append(dec(m.getStockQuantity()))
                .append(", \"stockUnit\": ").append(str(m.getStockUnit()))
                .append(", \"notes\": ").append(str(m.getNotes()))
                .append("}");
        }
        json.append(myPesticides.isEmpty() ? "]\n" : "\n  ]\n");
        json.append("}\n");
        return json.toString();
    }
}
