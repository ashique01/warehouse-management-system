
package com.wms.persistence;

import com.wms.model.points.Penalty;
import com.wms.model.points.PointsTransaction;
import com.wms.model.points.PointsTransactionStatus;
import com.wms.model.points.Reward;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PointsRepositoryTest {

    @TempDir
    Path tempDir;

    private FileManager fileManager;
    private PointsRepository repository;

    private static final List<String> HEADER = List.of(
            "transaction_id",
            "employee_id",
            "type",
            "points",
            "reason",
            "created_by_user_id",
            "created_at",
            "status",
            "reviewed_by_user_id",
            "reviewed_at",
            "review_comment"
    );

    private static final Instant CREATED_AT =
            Instant.parse("2026-12-27T10:30:00Z");

    private static final Instant REVIEWED_AT =
            Instant.parse("2026-12-27T11:45:00Z");

    @BeforeEach
    void setUp() {
        fileManager = new FileManager(tempDir);
        repository = new PointsRepository(fileManager);
    }

    @Test
    void shouldSaveAndLoadPendingReward() throws IOException {
        Reward original = pendingReward("PT001");

        repository.saveAll(List.of(original));

        List<PointsTransaction> loaded = repository.findAll();

        assertEquals(1, loaded.size());
        assertInstanceOf(Reward.class, loaded.get(0));
        assertTransactionEquals(original, loaded.get(0));
    }

    @Test
    void shouldSaveAndLoadPendingPenalty() throws IOException {
        Penalty original = pendingPenalty("PT002");

        repository.saveAll(List.of(original));

        List<PointsTransaction> loaded = repository.findAll();

        assertEquals(1, loaded.size());
        assertInstanceOf(Penalty.class, loaded.get(0));
        assertTransactionEquals(original, loaded.get(0));
    }

    @Test
    void shouldSaveAndLoadApprovedReward() throws IOException {
        Reward original = pendingReward("PT003").withReview(
                PointsTransactionStatus.APPROVED,
                "MGR001",
                "Excellent work",
                REVIEWED_AT
        );

        repository.saveAll(List.of(original));

        PointsTransaction loaded = repository.findAll().get(0);

        assertInstanceOf(Reward.class, loaded);
        assertTransactionEquals(original, loaded);
        assertEquals(
                PointsTransactionStatus.APPROVED,
                loaded.getStatus()
        );
    }

    @Test
    void shouldSaveAndLoadRejectedPenalty() throws IOException {
        Penalty original = pendingPenalty("PT004").withReview(
                PointsTransactionStatus.REJECTED,
                "MGR001",
                "Insufficient evidence",
                REVIEWED_AT
        );

        repository.saveAll(List.of(original));

        PointsTransaction loaded = repository.findAll().get(0);

        assertInstanceOf(Penalty.class, loaded);
        assertTransactionEquals(original, loaded);
        assertEquals(
                PointsTransactionStatus.REJECTED,
                loaded.getStatus()
        );
    }

    @Test
    void shouldPreserveAllTransactionProperties()
            throws IOException {

        Reward original = pendingReward("PT005");

        repository.saveAll(List.of(original));

        assertTransactionEquals(
                original,
                repository.findAll().get(0)
        );
    }

    @Test
    void shouldPreserveReasonWithCsvSpecialCharacters()
            throws IOException {

        String reason = """
                Excellent work, "Team A".
                Completed the stock audit.
                Exceeded the weekly target.
                """.trim();

        Reward original = new Reward(
                "PT006",
                "EMP001",
                25,
                reason,
                "MGR001",
                CREATED_AT,
                PointsTransactionStatus.PENDING_APPROVAL,
                null,
                null,
                ""
        );

        repository.saveAll(List.of(original));

        assertEquals(
                reason,
                repository.findAll().get(0).getReason()
        );
    }

    @Test
    void shouldPreserveReviewCommentWithCsvSpecialCharacters()
            throws IOException {

        String comment = """
                Manager said, "Well done."
                Approved after reviewing the evidence.
                """.trim();

        Reward original = pendingReward("PT007").withReview(
                PointsTransactionStatus.APPROVED,
                "MGR001",
                comment,
                REVIEWED_AT
        );

        repository.saveAll(List.of(original));

        assertEquals(
                comment,
                repository.findAll().get(0).getReviewComment()
        );
    }

    @Test
    void shouldPreserveNullReviewFieldsForPendingTransaction()
            throws IOException {

        Reward original = pendingReward("PT008");

        repository.saveAll(List.of(original));

        PointsTransaction loaded = repository.findAll().get(0);

        assertNull(loaded.getReviewedByUserId());
        assertNull(loaded.getReviewedAt());
        assertEquals("", loaded.getReviewComment());
    }

    @Test
    void shouldPreserveMultipleTransactionTypesAndStatuses()
            throws IOException {

        List<PointsTransaction> original = List.of(
                pendingReward("PT009"),
                pendingPenalty("PT010"),
                pendingReward("PT011").withReview(
                        PointsTransactionStatus.APPROVED,
                        "MGR001",
                        "Approved",
                        REVIEWED_AT
                ),
                pendingPenalty("PT012").withReview(
                        PointsTransactionStatus.REJECTED,
                        "MGR001",
                        "Rejected",
                        REVIEWED_AT
                )
        );

        repository.saveAll(original);

        List<PointsTransaction> loaded = repository.findAll();

        assertEquals(4, loaded.size());

        for (int i = 0; i < original.size(); i++) {
            assertTransactionEquals(original.get(i), loaded.get(i));
        }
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
                fileManager.readCsv("points_transactions.csv")
        );

        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void shouldRejectNullTransactionList() {
        assertThrows(
                NullPointerException.class,
                () -> repository.saveAll(null)
        );
    }

    @Test
    void shouldRejectNullTransactionInsideList() {
        List<PointsTransaction> transactions =
                new ArrayList<>();

        transactions.add(pendingReward("PT013"));
        transactions.add(null);

        assertThrows(
                NullPointerException.class,
                () -> repository.saveAll(transactions)
        );
    }

    @Test
    void shouldRejectDuplicateTransactionIdsBeforeWriting()
            throws IOException {

        repository.saveAll(List.of(pendingReward("PT014")));

        List<List<String>> previousData =
                fileManager.readCsv("points_transactions.csv");

        List<PointsTransaction> duplicates = List.of(
                pendingReward("PT015"),
                pendingPenalty("PT015")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveAll(duplicates)
        );

        assertEquals(
                previousData,
                fileManager.readCsv("points_transactions.csv")
        );
    }

    @Test
    void shouldRejectInvalidHeader() throws IOException {
        fileManager.writeCsv(
                "points_transactions.csv",
                List.of(
                        List.of("wrong", "header"),
                        List.of("PT016", "EMP001")
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectIncorrectColumnCount() throws IOException {
        fileManager.writeCsv(
                "points_transactions.csv",
                List.of(
                        HEADER,
                        List.of("PT017", "EMP001")
                )
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );

        assertTrue(exception.getMessage().contains("row 2"));
    }

    @Test
    void shouldRejectInvalidTransactionType() throws IOException {
        List<String> row = validRow("PT018");
        row.set(2, "UNKNOWN");

        writeSingleRow(row);

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidPointsValue() throws IOException {
        List<String> row = validRow("PT019");
        row.set(3, "not-a-number");

        writeSingleRow(row);

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectZeroPoints() throws IOException {
        List<String> row = validRow("PT020");
        row.set(3, "0");

        writeSingleRow(row);

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectNegativePoints() throws IOException {
        List<String> row = validRow("PT021");
        row.set(3, "-10");

        writeSingleRow(row);

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidTimestamp() throws IOException {
        List<String> row = validRow("PT022");
        row.set(6, "not-a-timestamp");

        writeSingleRow(row);

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidStatus() throws IOException {
        List<String> row = validRow("PT023");
        row.set(7, "UNKNOWN");

        writeSingleRow(row);

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectPendingTransactionWithReviewDetails()
            throws IOException {

        List<String> row = validRow("PT024");
        row.set(8, "MGR001");

        writeSingleRow(row);

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectApprovedTransactionWithoutReviewDetails()
            throws IOException {

        List<String> row = validRow("PT025");
        row.set(7, "APPROVED");

        writeSingleRow(row);

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectDuplicateTransactionIdsWhenLoading()
            throws IOException {

        fileManager.writeCsv(
                "points_transactions.csv",
                List.of(
                        HEADER,
                        validRow("PT026"),
                        validRow("PT026")
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    private Reward pendingReward(String transactionId) {
        return new Reward(
                transactionId,
                "EMP001",
                25,
                "Excellent performance",
                "MGR001",
                CREATED_AT,
                PointsTransactionStatus.PENDING_APPROVAL,
                null,
                null,
                ""
        );
    }

    private Penalty pendingPenalty(String transactionId) {
        return new Penalty(
                transactionId,
                "EMP002",
                10,
                "Repeated stock handling errors",
                "MGR001",
                CREATED_AT,
                PointsTransactionStatus.PENDING_APPROVAL,
                null,
                null,
                ""
        );
    }

    private List<String> validRow(String transactionId) {
        return new ArrayList<>(List.of(
                transactionId,
                "EMP001",
                "REWARD",
                "25",
                "Excellent performance",
                "MGR001",
                CREATED_AT.toString(),
                "PENDING_APPROVAL",
                "",
                "",
                ""
        ));
    }

    private void writeSingleRow(List<String> row)
            throws IOException {

        fileManager.writeCsv(
                "points_transactions.csv",
                List.of(HEADER, row)
        );
    }

    private void assertTransactionEquals(
            PointsTransaction expected,
            PointsTransaction actual
    ) {
        assertEquals(
                expected.getTransactionId(),
                actual.getTransactionId()
        );
        assertEquals(expected.getEmployeeId(), actual.getEmployeeId());
        assertEquals(expected.getType(), actual.getType());
        assertEquals(expected.getPoints(), actual.getPoints());
        assertEquals(expected.getReason(), actual.getReason());
        assertEquals(
                expected.getCreatedByUserId(),
                actual.getCreatedByUserId()
        );
        assertEquals(expected.getCreatedAt(), actual.getCreatedAt());
        assertEquals(expected.getStatus(), actual.getStatus());
        assertEquals(
                expected.getReviewedByUserId(),
                actual.getReviewedByUserId()
        );
        assertEquals(expected.getReviewedAt(), actual.getReviewedAt());
        assertEquals(
                expected.getReviewComment(),
                actual.getReviewComment()
        );
    }
}
