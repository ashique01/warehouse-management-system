
package com.wms.persistence;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvUtilsTest {

    @Test
    void shouldEncodeSimpleFields() {
        assertEquals(
                "101,Ashique,ash@example.com",
                CsvUtils.encodeRow(
                        List.of("101", "Ashique", "ash@example.com")
                )
        );
    }

    @Test
    void shouldEscapeCommas() {
        assertEquals(
                "\"Warehouse, Sydney\",100",
                CsvUtils.encodeRow(
                        List.of("Warehouse, Sydney", "100")
                )
        );
    }

    @Test
    void shouldEscapeQuotationMarks() {
        assertEquals(
                "\"Product \"\"A\"\"\"",
                CsvUtils.encodeRow(List.of("Product \"A\""))
        );
    }

    @Test
    void shouldParseMultipleRecords() {
        assertEquals(
                List.of(
                        List.of("ID", "Name"),
                        List.of("1", "Ashique"),
                        List.of("2", "Bimohit")
                ),
                CsvUtils.parse(
                        "ID,Name\n1,Ashique\n2,Bimohit\n"
                )
        );
    }

    @Test
    void shouldParseQuotedCommas() {
        assertEquals(
                List.of(List.of("1", "Warehouse, Sydney")),
                CsvUtils.parse("1,\"Warehouse, Sydney\"")
        );
    }

    @Test
    void shouldParseEscapedQuotationMarks() {
        assertEquals(
                List.of(List.of("1", "Product \"A\"")),
                CsvUtils.parse("1,\"Product \"\"A\"\"\"")
        );
    }

    @Test
    void shouldParseMultilineFields() {
        assertEquals(
                List.of(List.of("1", "First line\nSecond line")),
                CsvUtils.parse("1,\"First line\nSecond line\"")
        );
    }

    @Test
    void shouldPreserveEmptyFields() {
        assertEquals(
                List.of(List.of("1", "", "3", "")),
                CsvUtils.parse("1,,3,")
        );
    }

    @Test
    void shouldRejectUnclosedQuotes() {
        assertThrows(
                IllegalArgumentException.class,
                () -> CsvUtils.parse("1,\"unfinished")
        );
    }

    @Test
    void shouldRejectUnexpectedCharactersAfterClosingQuote() {
        assertThrows(
                IllegalArgumentException.class,
                () -> CsvUtils.parse("1,\"value\"extra")
        );
    }

    @Test
    void shouldHandleEmptyContent() {
        assertTrue(CsvUtils.parse("").isEmpty());
    }

    @Test
    void shouldRoundTripComplexFields() {
        List<String> original = List.of(
                "101",
                "Product, A",
                "Description with \"quotes\"",
                "First line\nSecond line",
                ""
        );

        String encoded = CsvUtils.encodeRow(original);

        assertEquals(
                List.of(original),
                CsvUtils.parse(encoded)
        );
    }
}
