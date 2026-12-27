
package com.wms.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class CsvUtils {

    private CsvUtils() {
    }

    /**
     * Converts a list of fields into one CSV record.
     */
    public static String encodeRow(List<String> fields) {
        Objects.requireNonNull(fields, "Fields cannot be null.");

        List<String> encoded = new ArrayList<>();

        for (String field : fields) {
            String value = field == null ? "" : field;

            boolean requiresQuotes =
                    value.contains(",")
                    || value.contains("\"")
                    || value.contains("\n")
                    || value.contains("\r");

            if (requiresQuotes) {
                value = "\"" + value.replace("\"", "\"\"") + "\"";
            }

            encoded.add(value);
        }

        return String.join(",", encoded);
    }

    /**
     * Parses CSV content into records and fields.
     * Supports quoted commas, escaped quotes and multiline fields.
     */
    public static List<List<String>> parse(String content) {
        Objects.requireNonNull(content, "CSV content cannot be null.");

        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder field = new StringBuilder();

        boolean insideQuotes = false;
        boolean quoteClosed = false;

        for (int i = 0; i < content.length(); i++) {
            char current = content.charAt(i);

            if (insideQuotes) {
                if (current == '"') {
                    if (i + 1 < content.length()
                            && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        insideQuotes = false;
                        quoteClosed = true;
                    }
                } else {
                    field.append(current);
                }

                continue;
            }

            if (quoteClosed) {
                if (current == ',') {
                    record.add(field.toString());
                    field.setLength(0);
                    quoteClosed = false;
                } else if (current == '\n' || current == '\r') {
                    record.add(field.toString());
                    records.add(List.copyOf(record));

                    record.clear();
                    field.setLength(0);
                    quoteClosed = false;

                    if (current == '\r'
                            && i + 1 < content.length()
                            && content.charAt(i + 1) == '\n') {
                        i++;
                    }
                } else {
                    throw new IllegalArgumentException(
                            "Unexpected character after closing CSV quote "
                                    + "at position " + i
                    );
                }

                continue;
            }

            if (current == '"') {
                if (field.length() != 0) {
                    throw new IllegalArgumentException(
                            "Unexpected quote inside unquoted CSV field "
                                    + "at position " + i
                    );
                }

                insideQuotes = true;
            } else if (current == ',') {
                record.add(field.toString());
                field.setLength(0);
            } else if (current == '\n' || current == '\r') {
                record.add(field.toString());
                records.add(List.copyOf(record));

                record.clear();
                field.setLength(0);

                if (current == '\r'
                        && i + 1 < content.length()
                        && content.charAt(i + 1) == '\n') {
                    i++;
                }
            } else {
                field.append(current);
            }
        }

        if (insideQuotes) {
            throw new IllegalArgumentException(
                    "CSV content contains an unclosed quoted field."
            );
        }

        // Do not create an extra record after a final line terminator.
        if (quoteClosed || field.length() > 0
                || !record.isEmpty()
                || (!content.isEmpty()
                && content.charAt(content.length() - 1) == ',')) {
            record.add(field.toString());
            records.add(List.copyOf(record));
        }

        return List.copyOf(records);
    }
}
