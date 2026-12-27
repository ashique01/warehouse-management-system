
package com.wms.persistence;

import com.wms.model.evaluation.Evaluation;
import com.wms.model.evaluation.EvaluationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;


class EvaluationRepositoryTest {

    @TempDir
    Path tempDir;

    private FileManager fileManager;
    private EvaluationRepository repository;

    private static final List<String> HEADER = List.of(
            "evaluation_id",
            "employee_id",
            "week_start",
            "week_end",
            "performance_score",
            "productivity_score",
            "attendance_score",
            "final_score",
            "evaluated_by_user_id",
            "created_at",
            "status",
            "reviewed_by_user_id",
            "reviewed_at",
            "review_comment");

    private static final LocalDate WEEK_START = LocalDate.of(2026, 12, 21);

    private static final Instant CREATED_AT = Instant.parse("2026-12-27T10:30:00Z");

    private static final Instant REVIEWED_AT = Instant.parse("2026-12-27T11:45:00Z");

    @BeforeEach
    void setUp() {
        fileManager = new FileManager(tempDir);
        repository = new EvaluationRepository(fileManager);
    }

    @Test
    void shouldSaveAndLoadPendingEvaluation()
            throws IOException {

        Evaluation original = pendingEvaluation(
                "EVAL001",
                "EMP001",
                WEEK_START);

        repository.saveAll(List.of(original));

        List<Evaluation> loaded = repository.findAll();

        assertEquals(1, loaded.size());
        assertEvaluationEquals(original, loaded.get(0));
    }

    @Test
    void shouldSaveAndLoadApprovedEvaluation()
            throws IOException {

        Evaluation original = pendingEvaluation(
                "EVAL002",
                "EMP002",
                WEEK_START).withReview(
                        EvaluationStatus.APPROVED,
                        "MGR001",
                        "Performance approved",
                        REVIEWED_AT);

        repository.saveAll(List.of(original));

        Evaluation loaded = repository.findAll().get(0);

        assertEvaluationEquals(original, loaded);
        assertEquals(EvaluationStatus.APPROVED, loaded.getStatus());
    }

    @Test
    void shouldSaveAndLoadRejectedEvaluation()
            throws IOException {

        Evaluation original = pendingEvaluation(
                "EVAL003",
                "EMP003",
                WEEK_START).withReview(
                        EvaluationStatus.REJECTED,
                        "MGR001",
                        "Insufficient supporting evidence",
                        REVIEWED_AT);

        repository.saveAll(List.of(original));

        Evaluation loaded = repository.findAll().get(0);

        assertEvaluationEquals(original, loaded);
        assertEquals(EvaluationStatus.REJECTED, loaded.getStatus());
    }

    @Test
    void shouldPreserveAllEvaluationProperties()
            throws IOException {

        Evaluation original = pendingEvaluation(
                "EVAL004",
                "EMP004",
                WEEK_START);

        repository.saveAll(List.of(original));

        assertEvaluationEquals(
                original,
                repository.findAll().get(0));
    }

    @Test
    void shouldPreserveExactBigDecimalValues()
            throws IOException {

        Evaluation original = new Evaluation(
                "EVAL005",
                "EMP005",
                WEEK_START,
                WEEK_START.plusDays(6),
                new BigDecimal("85.1234"),
                new BigDecimal("90.5678"),
                new BigDecimal("91.2500"),
                new BigDecimal("88.4200"),
                "MGR001",
                CREATED_AT,
                EvaluationStatus.PENDING_REVIEW,
                null,
                null,
                "");

        repository.saveAll(List.of(original));

        Evaluation loaded = repository.findAll().get(0);

        assertEquals(
                0,
                original.getPerformanceScore().compareTo(
                        loaded.getPerformanceScore()));

        assertEquals(
                0,
                original.getProductivityScore().compareTo(
                        loaded.getProductivityScore()));

        assertEquals(
                0,
                original.getAttendanceScore().compareTo(
                        loaded.getAttendanceScore()));

        assertEquals(
                0,
                original.getFinalScore().compareTo(
                        loaded.getFinalScore()));
    }

    @Test
    void shouldPreserveReviewCommentsWithCsvSpecialCharacters()
            throws IOException {

        String comment = """
                Manager said, "Good progress."
                However, further evidence is required.
                Review again next week.
                """.trim();

        Evaluation original = pendingEvaluation(
                "EVAL006",
                "EMP006",
                WEEK_START).withReview(
                        EvaluationStatus.REJECTED,
                        "MGR001",
                        comment,
                        REVIEWED_AT);

        repository.saveAll(List.of(original));

        Evaluation loaded = repository.findAll().get(0);

        assertEquals(comment, loaded.getReviewComment());
    }

    @Test
    void shouldPreserveNullReviewFieldsForPendingEvaluation()
            throws IOException {

        Evaluation original = pendingEvaluation(
                "EVAL007",
                "EMP007",
                WEEK_START);

        repository.saveAll(List.of(original));

        Evaluation loaded = repository.findAll().get(0);

        assertNull(loaded.getReviewedByUserId());
        assertNull(loaded.getReviewedAt());
        assertEquals("", loaded.getReviewComment());
    }

    @Test
    void shouldPreserveMultipleEmployeesAndWeeks()
            throws IOException {

        List<Evaluation> original = List.of(
                pendingEvaluation("EVAL008", "EMP008", WEEK_START),
                pendingEvaluation(
                        "EVAL009",
                        "EMP008",
                        WEEK_START.plusWeeks(1)),
                pendingEvaluation("EVAL010", "EMP009", WEEK_START));

        repository.saveAll(original);

        assertEquals(3, repository.findAll().size());
    }

    @Test
    void shouldReturnEmptyListWhenFileDoesNotExist()
            throws IOException {

        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void shouldSaveEmptyListAsHeaderOnlyFile()
            throws IOException {

        repository.saveAll(List.of());

        assertEquals(
                List.of(HEADER),
                fileManager.readCsv("evaluations.csv"));

        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void shouldRejectNullEvaluationList() {
        assertThrows(
                NullPointerException.class,
                () -> repository.saveAll(null));
    }

    @Test
    void shouldRejectDuplicateEvaluationIdsBeforeWriting()
            throws IOException {

        repository.saveAll(List.of(
                pendingEvaluation("EVAL011", "EMP011", WEEK_START)));

        List<List<String>> previousData = fileManager.readCsv("evaluations.csv");

        List<Evaluation> duplicates = List.of(
                pendingEvaluation("EVAL012", "EMP012", WEEK_START),
                pendingEvaluation("EVAL012", "EMP013", WEEK_START));

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveAll(duplicates));

        assertEquals(
                previousData,
                fileManager.readCsv("evaluations.csv"));
    }

    @Test
    void shouldRejectDuplicateEmployeeWeekBeforeWriting()
            throws IOException {

        repository.saveAll(List.of(
                pendingEvaluation("EVAL013", "EMP013", WEEK_START)));

        List<List<String>> previousData = fileManager.readCsv("evaluations.csv");

        List<Evaluation> duplicates = List.of(
                pendingEvaluation("EVAL014", "EMP014", WEEK_START),
                pendingEvaluation("EVAL015", "EMP014", WEEK_START));

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveAll(duplicates));

        assertEquals(
                previousData,
                fileManager.readCsv("evaluations.csv"));
    }

    @Test
    void shouldRejectInvalidHeader() throws IOException {
        fileManager.writeCsv(
                "evaluations.csv",
                List.of(
                        List.of("wrong", "header"),
                        List.of("EVAL016", "EMP016")));

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());
    }

    @Test
    void shouldRejectIncorrectColumnCount()
            throws IOException {

        fileManager.writeCsv(
                "evaluations.csv",
                List.of(
                        HEADER,
                        List.of("EVAL017", "EMP017")));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());

        assertTrue(exception.getMessage().contains("row 2"));
    }

    @Test
    void shouldRejectInvalidDate() throws IOException {
        List<String> row = validRow("EVAL018", "EMP018");
        row.set(2, "not-a-date");

        fileManager.writeCsv(
                "evaluations.csv",
                List.of(HEADER, row));

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());
    }

    @Test
    void shouldRejectInvalidTimestamp() throws IOException {
        List<String> row = validRow("EVAL019", "EMP019");
        row.set(9, "not-a-timestamp");

        fileManager.writeCsv(
                "evaluations.csv",
                List.of(HEADER, row));

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());
    }

    @Test
    void shouldRejectInvalidEvaluationStatus()
            throws IOException {

        List<String> row = validRow("EVAL020", "EMP020");
        row.set(10, "UNKNOWN");

        fileManager.writeCsv(
                "evaluations.csv",
                List.of(HEADER, row));

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());
    }

    @Test
    void shouldRejectInvalidScore() throws IOException {
        List<String> row = validRow("EVAL021", "EMP021");
        row.set(4, "150");

        fileManager.writeCsv(
                "evaluations.csv",
                List.of(HEADER, row));

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());
    }

    @Test
    void shouldRejectDuplicateEvaluationIdsWhenLoading()
            throws IOException {

        fileManager.writeCsv(
                "evaluations.csv",
                List.of(
                        HEADER,
                        validRow("EVAL022", "EMP022"),
                        validRow("EVAL022", "EMP023")));

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());
    }

    @Test
    void shouldRejectDuplicateEmployeeWeekWhenLoading()
            throws IOException {

        fileManager.writeCsv(
                "evaluations.csv",
                List.of(
                        HEADER,
                        validRow("EVAL024", "EMP024"),
                        validRow("EVAL025", "EMP024")));

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());
    }

    @Test
    void shouldRejectInvalidWeekRange() throws IOException {
        List<String> row = validRow("EVAL026", "EMP026");
        row.set(3, WEEK_START.minusDays(1).toString());

        fileManager.writeCsv(
                "evaluations.csv",
                List.of(HEADER, row));

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll());
    }

    private Evaluation pendingEvaluation(
            String evaluationId,
            String employeeId,
            LocalDate weekStart) {
        return new Evaluation(
                evaluationId,
                employeeId,
                weekStart,
                weekStart.plusDays(6),
                new BigDecimal("85.00"),
                new BigDecimal("90.00"),
                new BigDecimal("100.00"),
                new BigDecimal("90.00"),
                "MGR001",
                CREATED_AT,
                EvaluationStatus.PENDING_REVIEW,
                null,
                null,
                "");
    }

    private List<String> validRow(
            String evaluationId,
            String employeeId) {
        return new ArrayList<>(List.of(
                evaluationId,
                employeeId,
                WEEK_START.toString(),
                WEEK_START.plusDays(6).toString(),
                "85.00",
                "90.00",
                "100.00",
                "90.00",
                "MGR001",
                CREATED_AT.toString(),
                "PENDING_REVIEW",
                "",
                "",
                ""));
    }

    private void assertEvaluationEquals(
            Evaluation expected,
            Evaluation actual) {
        assertEquals(
                expected.getEvaluationId(),
                actual.getEvaluationId());
        assertEquals(expected.getEmployeeId(), actual.getEmployeeId());
        assertEquals(expected.getWeekStart(), actual.getWeekStart());
        assertEquals(expected.getWeekEnd(), actual.getWeekEnd());

        assertEquals(
                expected.getPerformanceScore(),
                actual.getPerformanceScore());
        assertEquals(
                expected.getProductivityScore(),
                actual.getProductivityScore());
        assertEquals(
                expected.getAttendanceScore(),
                actual.getAttendanceScore());
        assertEquals(expected.getFinalScore(), actual.getFinalScore());

        assertEquals(
                expected.getEvaluatedByUserId(),
                actual.getEvaluatedByUserId());
        assertEquals(expected.getCreatedAt(), actual.getCreatedAt());
        assertEquals(expected.getStatus(), actual.getStatus());
        assertEquals(
                expected.getReviewedByUserId(),
                actual.getReviewedByUserId());
        assertEquals(expected.getReviewedAt(), actual.getReviewedAt());
        assertEquals(expected.getReviewComment(),
                actual.getReviewComment());
    }
}
