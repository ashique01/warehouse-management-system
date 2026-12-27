
package com.wms.persistence;

import com.wms.model.evaluation.Evaluation;
import com.wms.model.evaluation.EvaluationStatus;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class EvaluationRepository {

    private static final String FILE_NAME = "evaluations.csv";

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
            "review_comment"
    );

    private final FileManager fileManager;

    public EvaluationRepository(FileManager fileManager) {
        this.fileManager = Objects.requireNonNull(
                fileManager,
                "FileManager cannot be null."
        );
    }

    /**
     * Identifies one employee's evaluation for a particular week.
     */
    private record EvaluationKey(
            String employeeId,
            LocalDate weekStart
    ) {
    }

    /**
     * Saves all evaluations, replacing the existing CSV contents.
     */
    public void saveAll(List<Evaluation> evaluations)
            throws IOException {

        Objects.requireNonNull(
                evaluations,
                "Evaluations cannot be null."
        );

        List<List<String>> records = new ArrayList<>();
        records.add(HEADER);

        Set<String> evaluationIds = new HashSet<>();
        Set<EvaluationKey> employeeWeeks = new HashSet<>();

        for (Evaluation evaluation : evaluations) {
            Objects.requireNonNull(
                    evaluation,
                    "Evaluation list cannot contain null."
            );

            if (!evaluationIds.add(evaluation.getEvaluationId())) {
                throw new IllegalArgumentException(
                        "Duplicate evaluation ID: "
                                + evaluation.getEvaluationId()
                );
            }

            EvaluationKey key = new EvaluationKey(
                    evaluation.getEmployeeId(),
                    evaluation.getWeekStart()
            );

            if (!employeeWeeks.add(key)) {
                throw new IllegalArgumentException(
                        "Duplicate evaluation for employee "
                                + evaluation.getEmployeeId()
                                + " and week "
                                + evaluation.getWeekStart()
                );
            }

            records.add(List.of(
                    evaluation.getEvaluationId(),
                    evaluation.getEmployeeId(),
                    evaluation.getWeekStart().toString(),
                    evaluation.getWeekEnd().toString(),
                    evaluation.getPerformanceScore().toPlainString(),
                    evaluation.getProductivityScore().toPlainString(),
                    evaluation.getAttendanceScore().toPlainString(),
                    evaluation.getFinalScore().toPlainString(),
                    evaluation.getEvaluatedByUserId(),
                    evaluation.getCreatedAt().toString(),
                    evaluation.getStatus().name(),
                    nullToEmpty(evaluation.getReviewedByUserId()),
                    evaluation.getReviewedAt() == null
                            ? ""
                            : evaluation.getReviewedAt().toString(),
                    evaluation.getReviewComment()
            ));
        }

        fileManager.writeCsv(FILE_NAME, records);
    }

    /**
     * Loads and validates all evaluations.
     */
    public List<Evaluation> findAll() throws IOException {

        List<List<String>> records =
                fileManager.readCsv(FILE_NAME);

        if (records.isEmpty()) {
            return List.of();
        }

        if (!records.get(0).equals(HEADER)) {
            throw new IllegalStateException(
                    "Invalid evaluations.csv header. Expected: "
                            + HEADER
            );
        }

        List<Evaluation> evaluations = new ArrayList<>();

        Set<String> evaluationIds = new HashSet<>();
        Set<EvaluationKey> employeeWeeks = new HashSet<>();

        for (int i = 1; i < records.size(); i++) {
            List<String> row = records.get(i);
            int rowNumber = i + 1;

            if (row.size() != HEADER.size()) {
                throw invalidRow(
                        rowNumber,
                        "Expected " + HEADER.size()
                                + " columns but found " + row.size()
                );
            }

            try {
                String evaluationId = row.get(0);
                String employeeId = row.get(1);

                LocalDate weekStart = LocalDate.parse(row.get(2));
                LocalDate weekEnd = LocalDate.parse(row.get(3));

                BigDecimal performanceScore =
                        new BigDecimal(row.get(4));

                BigDecimal productivityScore =
                        new BigDecimal(row.get(5));

                BigDecimal attendanceScore =
                        new BigDecimal(row.get(6));

                BigDecimal finalScore =
                        new BigDecimal(row.get(7));

                String evaluatedByUserId = row.get(8);
                Instant createdAt = Instant.parse(row.get(9));

                EvaluationStatus status =
                        EvaluationStatus.valueOf(row.get(10));

                String reviewedByUserId =
                        emptyToNull(row.get(11));

                Instant reviewedAt = row.get(12).isBlank()
                        ? null
                        : Instant.parse(row.get(12));

                String reviewComment = row.get(13);

                if (!evaluationIds.add(evaluationId)) {
                    throw new IllegalArgumentException(
                            "Duplicate evaluation ID: " + evaluationId
                    );
                }

                EvaluationKey key = new EvaluationKey(
                        employeeId.trim(),
                        weekStart
                );

                if (!employeeWeeks.add(key)) {
                    throw new IllegalArgumentException(
                            "Duplicate evaluation for employee "
                                    + employeeId
                                    + " and week " + weekStart
                    );
                }

                Evaluation evaluation = new Evaluation(
                        evaluationId,
                        employeeId,
                        weekStart,
                        weekEnd,
                        performanceScore,
                        productivityScore,
                        attendanceScore,
                        finalScore,
                        evaluatedByUserId,
                        createdAt,
                        status,
                        reviewedByUserId,
                        reviewedAt,
                        reviewComment
                );

                evaluations.add(evaluation);

            } catch (RuntimeException exception) {
                throw invalidRow(
                        rowNumber,
                        exception.getMessage()
                );
            }
        }

        return List.copyOf(evaluations);
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private IllegalStateException invalidRow(
            int rowNumber,
            String reason
    ) {
        return new IllegalStateException(
                "Invalid evaluations.csv record at row "
                        + rowNumber + ": " + reason
        );
    }
}
