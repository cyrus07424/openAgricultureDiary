package utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.Crop;
import models.Field;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Parses a backup document produced by {@link BackupJson} (issue #116,
 * import increment). This increment restores the base entities that
 * other records depend on: crops and fields. Work histories, soil
 * diagnostics and my-pesticide definitions are counted as deferred so
 * the caller can tell the user they were not restored yet.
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

    public static final class Parsed {
        public final List<Crop> crops = new ArrayList<>();
        public final List<Field> fields = new ArrayList<>();
        public final List<String> errors = new ArrayList<>();
        public int deferredCount = 0;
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
                }
            }
        }

        parsed.deferredCount = countArray(root, "workHistories")
                + countArray(root, "soilDiagnostics")
                + countArray(root, "myPesticides");
        return parsed;
    }

    private static int countArray(JsonNode root, String name) {
        JsonNode node = root.path(name);
        return node.isArray() ? node.size() : 0;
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

    private static Double numberOrNull(JsonNode node) {
        return node.isNumber() ? node.asDouble() : null;
    }
}
