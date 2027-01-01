
package com.wms;

import com.wms.concurrent.ApplicationLock;

import com.wms.model.inventory.Product;
import com.wms.model.transaction.StockIssue;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.points.PointsTransaction;
import com.wms.model.transaction.StockTransaction;

import com.wms.persistence.AttendanceRepository;
import com.wms.persistence.EvaluationRepository;
import com.wms.persistence.FileManager;
import com.wms.persistence.PointsRepository;
import com.wms.persistence.ProductRepository;
import com.wms.persistence.StockTransactionRepository;
import com.wms.persistence.UserRepository;
import com.wms.persistence.SnapshotManager;

import com.wms.service.AttendanceService;
import com.wms.service.EvaluationService;
import com.wms.service.InventoryService;
import com.wms.service.PointsService;
import com.wms.service.UserService;
import com.wms.service.UserManagementService;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Creates the application services and restores persisted data.
 *
 * The context is only constructed successfully when the complete
 * persisted dataset has passed validation and restoration.
 */
public final class ApplicationContext {

        private final UserService userService;
        private final InventoryService inventoryService;
        private final AttendanceService attendanceService;
        private final EvaluationService evaluationService;
        private final PointsService pointsService;
        private final Path dataDirectory;
        private final ApplicationLock applicationLock;
        private final UserManagementService userManagementService;

        /**
         * Starts the application using the default ./data directory.
         */
        public ApplicationContext() throws IOException {
                this(Path.of("data"));
        }

        /**
         * Starts the application using the supplied data directory.
         */
        public ApplicationContext(Path dataDirectory) throws IOException {

                Path rootDirectory = Objects.requireNonNull(
                                dataDirectory,
                                "Data directory cannot be null.").toAbsolutePath().normalize();

                /*
                 * Prefer the published snapshot when CURRENT exists.
                 * Otherwise, support the legacy flat CSV structure.
                 */
                Path sourceDirectory = rootDirectory;
                Path currentManifest = rootDirectory.resolve("CURRENT");

                if (Files.exists(currentManifest)) {

                        SnapshotManager snapshotManager = new SnapshotManager(rootDirectory);

                        sourceDirectory = snapshotManager.getCurrentSnapshot();

                        if (sourceDirectory == null) {
                                throw new IllegalStateException(
                                                "CURRENT manifest exists but no snapshot is available.");
                        }
                }

                FileManager manager = new FileManager(sourceDirectory);

                UserRepository userRepository = new UserRepository(manager);

                ProductRepository productRepository = new ProductRepository(manager);

                StockTransactionRepository stockRepository = new StockTransactionRepository(manager);

                AttendanceRepository attendanceRepository = new AttendanceRepository(manager);

                EvaluationRepository evaluationRepository = new EvaluationRepository(manager);

                PointsRepository pointsRepository = new PointsRepository(manager);

                /*
                 * Phase 1: Load every dataset before changing service state.
                 */
                List<User> users = userRepository.findAll();

                List<Product> products = productRepository.findAll();

                List<StockTransaction> stockTransactions = stockRepository.findAll();

                List<AttendanceRecord> attendanceRecords = attendanceRepository.findAll();

                List<Evaluation> evaluations = evaluationRepository.findAll();

                List<PointsTransaction> pointsTransactions = pointsRepository.findAll();

                /*
                 * Phase 2: Validate references across all modules.
                 */
                Map<String, User> usersById = indexUsers(users);

                validateStockReferences(
                                stockTransactions,
                                products,
                                usersById);

                validateAttendanceReferences(
                                attendanceRecords,
                                usersById);

                validateEvaluationReferences(
                                evaluations,
                                usersById);

                validatePointsReferences(
                                pointsTransactions,
                                usersById);

                /*
                 * Phase 3: Restore into newly created services.
                 *
                 * All services share one application-wide synchronization lock.
                 */
                ApplicationLock sharedLock = new ApplicationLock();

                UserService restoredUserService = new UserService(sharedLock);

                InventoryService restoredInventoryService = new InventoryService(restoredUserService, sharedLock);

                AttendanceService restoredAttendanceService = new AttendanceService(sharedLock);

                EvaluationService restoredEvaluationService = new EvaluationService(
                                restoredAttendanceService,
                                sharedLock);

                PointsService restoredPointsService = new PointsService(
                                restoredUserService,
                                sharedLock);
                UserManagementService restoredUserManagementService = new UserManagementService(
                                restoredUserService,
                                restoredInventoryService,
                                restoredAttendanceService,
                                restoredEvaluationService,
                                restoredPointsService,
                                sharedLock);

                restoredUserService.restoreUsers(users);

                restoredInventoryService.restoreInventory(
                                products,
                                stockTransactions);

                restoredAttendanceService.restoreAttendance(
                                attendanceRecords);

                restoredEvaluationService.restoreEvaluations(
                                evaluations);

                restoredPointsService.restoreTransactions(
                                pointsTransactions);

                /*
                 * Phase 4: Publish initialized application state.
                 * No context is available to callers before this point.
                 */
                this.dataDirectory = rootDirectory;
                this.applicationLock = sharedLock;

                this.userService = restoredUserService;
                this.inventoryService = restoredInventoryService;
                this.attendanceService = restoredAttendanceService;
                this.evaluationService = restoredEvaluationService;
                this.pointsService = restoredPointsService;
                this.userManagementService = restoredUserManagementService;
        }

        private Map<String, User> indexUsers(List<User> users) {

                Map<String, User> indexedUsers = new HashMap<>();

                for (User user : users) {
                        if (user == null) {
                                throw new IllegalStateException(
                                                "User dataset contains a null record.");
                        }

                        if (indexedUsers.putIfAbsent(user.getId(), user) != null) {
                                throw new IllegalStateException(
                                                "Duplicate user ID: " + user.getId());
                        }
                }

                return indexedUsers;
        }

        private void validateStockReferences(
                        List<StockTransaction> transactions,
                        List<Product> products,
                        Map<String, User> usersById) {

                Map<String, Product> productsById = new HashMap<>();

                for (Product product : products) {
                        productsById.put(product.getId(), product);
                }

                for (StockTransaction transaction : transactions) {

                        if (!productsById.containsKey(transaction.getProductId())) {
                                throw new IllegalStateException(
                                                "Stock transaction "
                                                                + transaction.getTransactionId()
                                                                + " references unknown product: "
                                                                + transaction.getProductId());
                        }

                        User performer = usersById.get(transaction.getPerformedByUserId());

                        if (performer == null) {
                                throw new IllegalStateException(
                                                "Stock transaction "
                                                                + transaction.getTransactionId()
                                                                + " references unknown performer: "
                                                                + transaction.getPerformedByUserId());
                        }

                        boolean authorized;

                        if (transaction instanceof StockReceipt) {
                                authorized = performer instanceof Admin
                                                || performer instanceof WarehouseManager;

                        } else if (transaction instanceof StockIssue) {
                                authorized = performer instanceof Admin
                                                || performer instanceof WarehouseManager
                                                || performer instanceof WarehouseStaff;

                        } else {
                                throw new IllegalStateException(
                                                "Unsupported stock transaction type: "
                                                                + transaction.getTransactionType());
                        }

                        if (!authorized) {
                                throw new IllegalStateException(
                                                "Stock transaction "
                                                                + transaction.getTransactionId()
                                                                + " has an unauthorized performer role.");
                        }
                }
        }

        private void validateAttendanceReferences(
                        List<AttendanceRecord> records,
                        Map<String, User> usersById) {

                for (AttendanceRecord record : records) {

                        requireStaff(
                                        usersById,
                                        record.getEmployeeId(),
                                        "Attendance record " + record.getRecordId());

                        requireAttendanceRecorder(
                                        usersById,
                                        record.getRecordedByUserId(),
                                        "Attendance record " + record.getRecordId()
                                                        + " recorder");
                }
        }

        private void validateEvaluationReferences(
                        List<Evaluation> evaluations,
                        Map<String, User> usersById) {

                for (Evaluation evaluation : evaluations) {

                        String context = "Evaluation " + evaluation.getEvaluationId();

                        requireStaff(
                                        usersById,
                                        evaluation.getEmployeeId(),
                                        context + " employee");

                        requireManager(
                                        usersById,
                                        evaluation.getEvaluatedByUserId(),
                                        context + " evaluator");

                        requireOptionalManager(
                                        usersById,
                                        evaluation.getReviewedByUserId(),
                                        context + " reviewer");
                }
        }

        private void validatePointsReferences(
                        List<PointsTransaction> transactions,
                        Map<String, User> usersById) {

                for (PointsTransaction transaction : transactions) {

                        String context = "Points transaction "
                                        + transaction.getTransactionId();

                        requireStaff(
                                        usersById,
                                        transaction.getEmployeeId(),
                                        context + " employee");

                        requireManager(
                                        usersById,
                                        transaction.getCreatedByUserId(),
                                        context + " creator");

                        requireOptionalManager(
                                        usersById,
                                        transaction.getReviewedByUserId(),
                                        context + " reviewer");
                }
        }

        private User requireUser(
                        Map<String, User> usersById,
                        String userId,
                        String context) {

                if (userId == null || userId.isBlank()) {
                        throw new IllegalStateException(
                                        context + " has no user ID.");
                }

                User user = usersById.get(userId);

                if (user == null) {
                        throw new IllegalStateException(
                                        context + " references unknown user: " + userId);
                }

                return user;
        }

        private WarehouseStaff requireStaff(
                        Map<String, User> usersById,
                        String userId,
                        String context) {

                User user = requireUser(usersById, userId, context);

                if (!(user instanceof WarehouseStaff staff)) {
                        throw new IllegalStateException(
                                        context + " must reference a warehouse staff member: "
                                                        + userId);
                }

                return staff;
        }

        private WarehouseManager requireManager(
                        Map<String, User> usersById,
                        String userId,
                        String context) {

                User user = requireUser(usersById, userId, context);

                if (!(user instanceof WarehouseManager manager)) {
                        throw new IllegalStateException(
                                        context + " must reference a warehouse manager: "
                                                        + userId);
                }

                return manager;
        }

        private User requireAttendanceRecorder(
                        Map<String, User> usersById,
                        String userId,
                        String context) {

                User user = requireUser(usersById, userId, context);

                if (!(user instanceof Admin || user instanceof WarehouseManager)) {
                        throw new IllegalStateException(
                                        context + " must reference an administrator "
                                                        + "or warehouse manager: " + userId);
                }

                return user;
        }

        private void requireOptionalManager(
                        Map<String, User> usersById,
                        String userId,
                        String context) {

                if (userId == null || userId.isBlank()) {
                        return;
                }

                requireManager(usersById, userId, context);
        }

        public Path getDataDirectory() {
                return dataDirectory;
        }

        public UserService getUserService() {
                return userService;
        }

        public InventoryService getInventoryService() {
                return inventoryService;
        }

        public AttendanceService getAttendanceService() {
                return attendanceService;
        }

        public EvaluationService getEvaluationService() {
                return evaluationService;
        }

        public PointsService getPointsService() {
                return pointsService;
        }

        public ApplicationLock getApplicationLock() {
                return applicationLock;
        }

        public UserManagementService getUserManagementService() {
                return userManagementService;
        }
}
