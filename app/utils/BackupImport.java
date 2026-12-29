package utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.Crop;
import models.Field;
import models.MyPesticide;
import models.SoilDiagnostic;
import models.WorkHistory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Parses a backup document produced by {@link BackupJson} (issue #116,
 * import increments). Restores every exported section: crops and fields
 * first (other records reference them), then my-pesticide definitions,
 * soil diagnostics and work histories. Cross references are kept as the
 * source ids from the backup file; the caller remaps them to the newly
 * created records and resolves pesticide registrations by their
 * registration number.
 *
 * Parsing is conservative: an entry that fails validation is skipped
 * and reported in {@link Parsed#errors} instead of aborting the whole
 * import, mirroring the other defensive parsers in this package.
 */
public final class BackupImport {

    public static final String FORMAT = "open-agriculture-diary-backup";
    public static final int MAX_ENTRIES_PER_SECTION = 1000;

    private BackupImport() {
    }

    /** A soil diagnostic plus the source id of the field it belongs to. */
    public static final class ParsedSoilDiagnostic {
        public final SoilDiagnostic diagnostic;
        public final Long sourceFieldId;

        ParsedSoilDiagnostic(SoilDiagnostic diagnostic, Long sourceFieldId) {
            this.diagnostic = diagnostic;
            this.sourceFieldId = sourceFieldId;
        }
    }

    /** A my-pesticide definition plus the registration number of its master record. */
    public static final class ParsedMyPesticide {
        public final MyPesticide definition;
        public final Long sourceId;
        public final String registrationNumber;

        ParsedMyPesticide(MyPesticide definition, Long sourceId, String registrationNumber) {
            this.definition = definition;
            this.sourceId = sourceId;
            this.registrationNumber = registrationNumber;
        }
    }

    /** A work history entry plus the source ids of its references. */
    public static final class ParsedWorkHistory {
        public final WorkHistory workHistory;
        public final Long sourceFieldId;
        public final Long sourceCropId;
        public final Long sourcePesticideId;

        ParsedWorkHistory(WorkHistory workHistory, Long sourceFieldId, Long sourceCropId, Long sourcePesticideId) {
            this.workHistory = workHistory;
            this.sourceFieldId = sourceFieldId;
            this.sourceCropId = sourceCropId;
            this.sourcePesticideId = sourcePesticideId;
        }
    }

    public static final class Parsed {
        public final List<Crop> crops = new ArrayList<>();
        /** Source ids parallel to {@link #crops}. */
        public final List<Long> cropSourceIds = new ArrayList<>();
        public final List<Field> fields = new ArrayList<>();
        /** Source ids parallel to {@link #fields}. */
        public final List<Long> fieldSourceIds = new ArrayList<>();
        public final List<ParsedMyPesticide> myPesticides = new ArrayList<>();
        public final List<ParsedSoilDiagnostic> soilDiagnostics = new ArrayList<>();
        public final List<ParsedWorkHistory> workHistories = new ArrayList<>();
        public final List<String> errors = new ArrayList<>();
        /** Kept for compatibility with earlier increments; always 0 now. */
        public int deferredCount = 0;

        public boolean isEmpty() {
            return crops.isEmpty() && fields.isEmpty() && myPesticides.isEmpty()
                    && soilDiagnostics.isEmpty() && workHistories.isEmpty();
        }
    }

    public static Parsed parse(String json) {
        Parsed parsed = new Parsed();
        JsonNode root;
        try {
            root = new ObjectMapper().readTree(json);
        } catch (Exception e) {
            parsed.errors.add("invalid-json");
            return parsed;
        }
        if (root == null || !root.isObject()
                || !FORMAT.equals(root.path("format").asText(""))) {
            parsed.errors.add("invalid-format");
            return parsed;
        }
        if (root.has("version") && root.path("version").asInt(1) != 1) {
            parsed.errors.add("unsupported-version");
            return parsed;
        }

        JsonNode crops = root.path("crops");
        if (crops.isArray()) {
            int index = 0;
            for (JsonNode node : crops) {
                index++;
                if (index > MAX_ENTRIES_PER_SECTION) {
                    parsed.errors.add("crops:too-many");
                    break;
                }
                Crop crop = parseCrop(node);
                if (crop == null) {
                    parsed.errors.add("crops[" + index + "]:invalid");
                } else {
                    parsed.crops.add(crop);
                    parsed.cropSourceIds.add(longOrNull(node.path("id")));
                }
            }
        }

        JsonNode fields = root.path("fields");
        if (fields.isArray()) {
            int index = 0;
            for (JsonNode node : fields) {
                index++;
                if (index > MAX_ENTRIES_PER_SECTION) {
                    parsed.errors.add("fields:too-many");
                    break;
                }
                Field field = parseField(node);
                if (field == null) {
                    parsed.errors.add("fields[" + index + "]:invalid");
                } else {
                    parsed.fields.add(field);
                    parsed.fieldSourceIds.add(longOrNull(node.path("id")));
                }
            }
        }

        JsonNode myPesticides = root.path("myPesticides");
        if (myPesticides.isArray()) {
            int index = 0;
            for (JsonNode node : myPesticides) {
                index++;
                if (index > MAX_ENTRIES_PER_SECTION) {
                    parsed.errors.add("myPesticides:too-many");
                    break;
                }
                ParsedMyPesticide entry = parseMyPesticide(node);
                if (entry == null) {
                    parsed.errors.add("myPesticides[" + index + "]:invalid");
                } else {
                    parsed.myPesticides.add(entry);
                }
            }
        }

        JsonNode soilDiagnostics = root.path("soilDiagnostics");
        if (soilDiagnostics.isArray()) {
            int index = 0;
            for (JsonNode node : soilDiagnostics) {
                index++;
                if (index > MAX_ENTRIES_PER_SECTION) {
                    parsed.errors.add("soilDiagnostics:too-many");
                    break;
                }
                ParsedSoilDiagnostic entry = parseSoilDiagnostic(node);
                if (entry == null) {
                    parsed.errors.add("soilDiagnostics[" + index + "]:invalid");
                } else {
                    parsed.soilDiagnostics.add(entry);
                }
            }
        }

        JsonNode workHistories = root.path("workHistories");
        if (workHistories.isArray()) {
            int index = 0;
            for (JsonNode node : workHistories) {
                index++;
                if (index > MAX_ENTRIES_PER_SECTION) {
                    parsed.errors.add("workHistories:too-many");
                    break;
                }
                ParsedWorkHistory entry = parseWorkHistory(node);
                if (entry == null) {
                    parsed.errors.add("workHistories[" + index + "]:invalid");
                } else {
                    parsed.workHistories.add(entry);
                }
            }
        }

        return parsed;
    }

    private static Crop parseCrop(JsonNode node) {
        String name = node.path("name").asText("").trim();
        if (name.isEmpty()) {
            return null;
        }
        Crop crop = new Crop();
        crop.setName(name);
        try {
            crop.setIntroduced(parseDate(node.path("introduced")));
            crop.setDiscontinued(parseDate(node.path("discontinued")));
        } catch (RuntimeException e) {
            return null;
        }
        return crop;
    }

    private static Date parseDate(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asText("").trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Date.from(Instant.parse(text));
        } catch (RuntimeException e) {
            // Fall back to a plain ISO date (yyyy-MM-dd).
            return Date.from(LocalDate.parse(text).atStartOfDay(ZoneOffset.UTC).toInstant());
        }
    }

    private static Field parseField(JsonNode node) {
        String name = node.path("name").asText("").trim();
        if (name.isEmpty()) {
            return null;
        }
        Field field = new Field();
        field.setName(name);
        field.setNorthEastLatitude(numberOrNull(node.path("northEastLatitude")));
        field.setNorthEastLongitude(numberOrNull(node.path("northEastLongitude")));
        field.setSouthWestLatitude(numberOrNull(node.path("southWestLatitude")));
        field.setSouthWestLongitude(numberOrNull(node.path("southWestLongitude")));
        return field.hasValidBounds() ? field : null;
    }

    private static ParsedMyPesticide parseMyPesticide(JsonNode node) {
        String registrationNumber = node.path("registrationNumber").asText("").trim();
        if (registrationNumber.isEmpty()) {
            return null;
        }
        MyPesticide definition = new MyPesticide();
        definition.setDilution(textOrNull(node.path("dilution")));
        definition.setSprayVolume(textOrNull(node.path("sprayVolume")));
        definition.setNotes(textOrNull(node.path("notes")));
        definition.setStockQuantity(decimalOrNull(node.path("stockQuantity")));
        if (definition.getStockQuantity() != null && definition.getStockQuantity().signum() < 0) {
            return null;
        }
        definition.setStockUnit(textOrNull(node.path("stockUnit")));
        return new ParsedMyPesticide(definition, longOrNull(node.path("id")), registrationNumber);
    }

    private static ParsedSoilDiagnostic parseSoilDiagnostic(JsonNode node) {
        LocalDate date = parseLocalDate(node.path("diagnosticDate"));
        if (date == null) {
            return null;
        }
        SoilDiagnostic diagnostic = new SoilDiagnostic();
        diagnostic.setDiagnosticDate(date);
        diagnostic.setCec(decimalOrNull(node.path("cec")));
        diagnostic.setEc(decimalOrNull(node.path("ec")));
        diagnostic.setPhH2O(decimalOrNull(node.path("phH2O")));
        diagnostic.setPhKCL(decimalOrNull(node.path("phKCL")));
        diagnostic.setNh4N(decimalOrNull(node.path("nh4N")));
        diagnostic.setNo3N(decimalOrNull(node.path("no3N")));
        diagnostic.setAvailableNitrogen(decimalOrNull(node.path("availableNitrogen")));
        diagnostic.setP2O5(decimalOrNull(node.path("p2O5")));
        diagnostic.setPhosphorusAbsorptionCoefficient(decimalOrNull(node.path("phosphorusAbsorptionCoefficient")));
        diagnostic.setK2O(decimalOrNull(node.path("k2O")));
        diagnostic.setCaO(decimalOrNull(node.path("caO")));
        diagnostic.setMgO(decimalOrNull(node.path("mgO")));
        diagnostic.setHumus(decimalOrNull(node.path("humus")));
        return new ParsedSoilDiagnostic(diagnostic, longOrNull(node.path("fieldId")));
    }

    private static ParsedWorkHistory parseWorkHistory(JsonNode node) {
        LocalDate date = parseLocalDate(node.path("date"));
        if (date == null) {
            return null;
        }
        WorkHistory workHistory = new WorkHistory();
        workHistory.setDate(date);
        try {
            workHistory.setStartTime(parseLocalTime(node.path("startTime")));
            workHistory.setEndTime(parseLocalTime(node.path("endTime")));
        } catch (RuntimeException e) {
            return null;
        }
        workHistory.setContent(node.path("content").asText(""));
        return new ParsedWorkHistory(workHistory,
                longOrNull(node.path("fieldId")),
                longOrNull(node.path("cropId")),
                longOrNull(node.path("pesticideId")));
    }

    private static LocalDate parseLocalDate(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asText("").trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static LocalTime parseLocalTime(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asText("").trim();
        if (text.isEmpty()) {
            return null;
        }
        return LocalTime.parse(text);
    }

    private static Double numberOrNull(JsonNode node) {
        return node.isNumber() ? node.asDouble() : null;
    }

    private static BigDecimal decimalOrNull(JsonNode node) {
        return node.isNumber() ? new BigDecimal(node.asText()) : null;
    }

    private static Long longOrNull(JsonNode node) {
        return node.isNumber() ? node.asLong() : null;
    }

    private static String textOrNull(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asText("");
        return text.isEmpty() ? null : text;
    }
}
