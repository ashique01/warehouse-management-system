#!/usr/bin/env bash
set -Eeuo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DATA_DIR="$PROJECT_DIR/data"
SNAPSHOTS_DIR="$DATA_DIR/snapshots"
CURRENT_FILE="$DATA_DIR/CURRENT"
BACKUP_DIR="$DATA_DIR/backups"

TIMESTAMP="$(date +%Y%m%d-%H%M%S)"
ACTIVE_NAME=""
ACTIVE_SNAPSHOT=""
SNAPSHOT_DIR=""
BACKUP_PATH=""
TMP_DIR=""
PUBLISHED=0

cleanup() {
    local exit_code=$?

    if [[ -n "$TMP_DIR" && -d "$TMP_DIR" ]]; then
        rm -rf "$TMP_DIR"
    fi

    if [[ "$PUBLISHED" -eq 0 && -n "$SNAPSHOT_DIR" && -d "$SNAPSHOT_DIR" ]]; then
        echo "Removing unpublished staging snapshot..."
        rm -rf "$SNAPSHOT_DIR"
    fi

    if [[ "$exit_code" -ne 0 ]]; then
        echo
        echo "Seed operation failed."
        echo "The previous CURRENT pointer has not been replaced."
        [[ -n "$BACKUP_PATH" ]] && echo "Backup: $BACKUP_PATH"
    fi

    exit "$exit_code"
}

trap cleanup EXIT

echo "========================================"
echo " WMS SAMPLE DATA SEED"
echo "========================================"

cd "$PROJECT_DIR"

if [[ ! -f "$CURRENT_FILE" ]]; then
    echo "ERROR: data/CURRENT does not exist."
    exit 1
fi

ACTIVE_NAME="$(tr -d '\r\n' < "$CURRENT_FILE")"

if [[ ! "$ACTIVE_NAME" =~ ^snapshot-[a-f0-9-]{36}$ ]]; then
    echo "ERROR: Invalid snapshot name in data/CURRENT."
    exit 1
fi

ACTIVE_SNAPSHOT="$SNAPSHOTS_DIR/$ACTIVE_NAME"

if [[ ! -d "$ACTIVE_SNAPSHOT" ]]; then
    echo "ERROR: Active snapshot directory is missing."
    exit 1
fi

echo
echo "Current active snapshot: $ACTIVE_NAME"
echo "Project: $PROJECT_DIR"

echo
echo "This operation will:"
echo "  - Back up the current active snapshot."
echo "  - Create 12 sample users."
echo "  - Create 8 products."
echo "  - Create 16 stock transactions."
echo "  - Create 35 attendance records."
echo "  - Create 7 weekly evaluations."
echo "  - Create 9 points transactions."
echo "  - Validate the new snapshot using the Java application."
echo "  - Activate it only after successful validation."
echo
echo "Older snapshots will NOT be deleted."

read -r -p "Type SEED to continue: " CONFIRM

if [[ "$CONFIRM" != "SEED" ]]; then
    echo "Cancelled. No data has been changed."
    exit 0
fi

mkdir -p "$BACKUP_DIR" "$SNAPSHOTS_DIR"

BACKUP_PATH="$BACKUP_DIR/${ACTIVE_NAME}-${TIMESTAMP}"
mkdir -p "$BACKUP_PATH"

echo
echo "[1/6] Backing up active snapshot..."

cp -a "$ACTIVE_SNAPSHOT/." "$BACKUP_PATH/"

echo "Backup created: $BACKUP_PATH"

echo
echo "[2/6] Compiling the application..."

mvn -q -DskipTests compile

echo "Compilation successful."

echo
echo "[3/6] Creating new snapshot..."

SNAPSHOT_NAME="snapshot-$(cat /proc/sys/kernel/random/uuid)"
SNAPSHOT_DIR="$SNAPSHOTS_DIR/$SNAPSHOT_NAME"

mkdir "$SNAPSHOT_DIR"

# --------------------------------------------------
# USERS
# --------------------------------------------------

cat > "$SNAPSHOT_DIR/users.csv" <<'CSV'
id,name,email,role,active
ADM001,Ashique Murad,ashique.murad@example.test,ADMIN,true
MGR001,Bimohit Shrestha,bimohit.shrestha@example.test,MANAGER,true
MGR002,Pemba Waiba,pemba.waiba@example.test,MANAGER,true
MGR003,Dipesh Prasad Jaiswal,dipesh.jaiswal@example.test,MANAGER,true
MGR004,Ashok Poudel,ashok.poudel@example.test,MANAGER,true
STF001,Rahim Uddin,rahim.uddin@example.test,STAFF,true
STF002,Nusrat Jahan,nusrat.jahan@example.test,STAFF,true
STF003,Sagar Thapa,sagar.thapa@example.test,STAFF,true
STF004,Anisha Gurung,anisha.gurung@example.test,STAFF,true
STF005,Arjun Sharma,arjun.sharma@example.test,STAFF,true
STF006,Priya Nair,priya.nair@example.test,STAFF,true
STF007,Tanvir Hasan,tanvir.hasan@example.test,STAFF,true
CSV

# --------------------------------------------------
# PRODUCTS
# --------------------------------------------------

cat > "$SNAPSHOT_DIR/products.csv" <<'CSV'
id,name,category,unit_price,quantity,reorder_level,active
PRD001,Wireless Barcode Scanner,Electronics,85.00,120,20,true
PRD002,USB Keyboard,Accessories,22.50,80,15,true
PRD003,Wireless Mouse,Accessories,18.75,45,10,true
PRD004,Shipping Carton Large,Packaging,3.50,200,25,true
PRD005,Shipping Carton Small,Packaging,2.25,60,10,true
PRD006,Label Printer,Electronics,145.00,4,5,true
PRD007,Network Switch,Networking,110.00,3,5,true
PRD008,Barcode Label Roll,Consumables,8.50,90,15,true
CSV

# --------------------------------------------------
# STOCK TRANSACTIONS
# RECEIPT and ISSUE records reference valid users.
# --------------------------------------------------

cat > "$SNAPSHOT_DIR/stock_transactions.csv" <<'CSV'
transaction_id,product_id,type,quantity,timestamp,performed_by_user_id,reference
STX001,PRD001,RECEIPT,100,2026-12-15T09:00:00Z,MGR001,PO-2026-001
STX002,PRD001,ISSUE,30,2026-12-16T10:00:00Z,STF001,ORDER-2026-001
STX003,PRD002,RECEIPT,50,2026-12-15T09:30:00Z,MGR001,PO-2026-002
STX004,PRD002,ISSUE,20,2026-12-16T11:00:00Z,STF002,ORDER-2026-002
STX005,PRD003,RECEIPT,30,2026-12-17T09:00:00Z,MGR002,PO-2026-003
STX006,PRD003,ISSUE,15,2026-12-18T10:00:00Z,STF003,ORDER-2026-003
STX007,PRD004,RECEIPT,150,2026-12-17T10:00:00Z,MGR002,PO-2026-004
STX008,PRD004,ISSUE,50,2026-12-18T11:00:00Z,STF004,ORDER-2026-004
STX009,PRD005,RECEIPT,40,2026-12-19T09:00:00Z,MGR003,PO-2026-005
STX010,PRD005,ISSUE,20,2026-12-19T11:00:00Z,STF005,ORDER-2026-005
STX011,PRD006,RECEIPT,20,2026-12-20T09:00:00Z,MGR003,PO-2026-006
STX012,PRD006,ISSUE,26,2026-12-22T10:00:00Z,STF006,ORDER-2026-006
STX013,PRD007,RECEIPT,10,2026-12-20T10:00:00Z,MGR004,PO-2026-007
STX014,PRD007,ISSUE,12,2026-12-23T10:00:00Z,STF007,ORDER-2026-007
STX015,PRD008,RECEIPT,60,2026-12-21T09:00:00Z,MGR004,PO-2026-008
STX016,PRD008,ISSUE,30,2026-12-24T10:00:00Z,STF001,ORDER-2026-008
CSV

# --------------------------------------------------
# ATTENDANCE
# Evaluation period: Monday 21 December to Friday 25 December.
#
# PRESENT = 100
# LATE = 50
# ABSENT = 0
# APPROVED_LEAVE is excluded from the score.
# --------------------------------------------------

cat > "$SNAPSHOT_DIR/attendance.csv" <<'CSV'
record_id,employee_id,attendance_date,status,recorded_by_user_id,notes
ATT001,STF001,2026-12-21,PRESENT,MGR001,Regular attendance
ATT002,STF001,2026-12-22,PRESENT,MGR001,Regular attendance
ATT003,STF001,2026-12-23,PRESENT,MGR001,Regular attendance
ATT004,STF001,2026-12-24,LATE,MGR001,Late arrival
ATT005,STF001,2026-12-25,PRESENT,MGR001,Regular attendance
ATT006,STF002,2026-12-21,PRESENT,MGR001,Regular attendance
ATT007,STF002,2026-12-22,PRESENT,MGR001,Regular attendance
ATT008,STF002,2026-12-23,ABSENT,MGR001,Unapproved absence
ATT009,STF002,2026-12-24,PRESENT,MGR001,Regular attendance
ATT010,STF002,2026-12-25,PRESENT,MGR001,Regular attendance
ATT011,STF003,2026-12-21,PRESENT,MGR002,Regular attendance
ATT012,STF003,2026-12-22,LATE,MGR002,Late arrival
ATT013,STF003,2026-12-23,PRESENT,MGR002,Regular attendance
ATT014,STF003,2026-12-24,PRESENT,MGR002,Regular attendance
ATT015,STF003,2026-12-25,PRESENT,MGR002,Regular attendance
ATT016,STF004,2026-12-21,PRESENT,MGR002,Regular attendance
ATT017,STF004,2026-12-22,PRESENT,MGR002,Regular attendance
ATT018,STF004,2026-12-23,PRESENT,MGR002,Regular attendance
ATT019,STF004,2026-12-24,PRESENT,MGR002,Regular attendance
ATT020,STF004,2026-12-25,APPROVED_LEAVE,MGR002,Approved leave
ATT021,STF005,2026-12-21,LATE,MGR003,Late arrival
ATT022,STF005,2026-12-22,PRESENT,MGR003,Regular attendance
ATT023,STF005,2026-12-23,PRESENT,MGR003,Regular attendance
ATT024,STF005,2026-12-24,ABSENT,MGR003,Unapproved absence
ATT025,STF005,2026-12-25,PRESENT,MGR003,Regular attendance
ATT026,STF006,2026-12-21,PRESENT,MGR003,Regular attendance
ATT027,STF006,2026-12-22,PRESENT,MGR003,Regular attendance
ATT028,STF006,2026-12-23,LATE,MGR003,Late arrival
ATT029,STF006,2026-12-24,PRESENT,MGR003,Regular attendance
ATT030,STF006,2026-12-25,PRESENT,MGR003,Regular attendance
ATT031,STF007,2026-12-21,PRESENT,MGR004,Regular attendance
ATT032,STF007,2026-12-22,ABSENT,MGR004,Unapproved absence
ATT033,STF007,2026-12-23,PRESENT,MGR004,Regular attendance
ATT034,STF007,2026-12-24,LATE,MGR004,Late arrival
ATT035,STF007,2026-12-25,PRESENT,MGR004,Regular attendance
CSV

# --------------------------------------------------
# EVALUATIONS
# Formula:
# performance * 0.40
# + productivity * 0.35
# + attendance * 0.25
#
# Attendance scores are calculated from the records above.
# --------------------------------------------------

cat > "$SNAPSHOT_DIR/evaluations.csv" <<'CSV'
evaluation_id,employee_id,week_start,week_end,performance_score,productivity_score,attendance_score,final_score,evaluated_by_user_id,created_at,status,reviewed_by_user_id,reviewed_at,review_comment
EVAL001,STF001,2026-12-21,2026-12-27,90,85,90,88.25,MGR001,2026-12-28T09:00:00Z,APPROVED,MGR002,2026-12-28T10:00:00Z,Strong weekly performance
EVAL002,STF002,2026-12-21,2026-12-27,80,90,80,83.50,MGR001,2026-12-28T09:10:00Z,PENDING_REVIEW,,, 
EVAL003,STF003,2026-12-21,2026-12-27,85,80,90,84.50,MGR001,2026-12-28T09:20:00Z,APPROVED,MGR003,2026-12-28T10:20:00Z,Good productivity
EVAL004,STF004,2026-12-21,2026-12-27,95,90,100,94.50,MGR002,2026-12-28T09:30:00Z,APPROVED,MGR003,2026-12-28T10:30:00Z,Excellent attendance and performance
EVAL005,STF005,2026-12-21,2026-12-27,70,75,70,71.75,MGR002,2026-12-28T09:40:00Z,REJECTED,MGR004,2026-12-28T10:40:00Z,Review requested for improvement plan
EVAL006,STF006,2026-12-21,2026-12-27,88,92,90,89.90,MGR003,2026-12-28T09:50:00Z,PENDING_REVIEW,,,
EVAL007,STF007,2026-12-21,2026-12-27,75,70,70,72.00,MGR004,2026-12-28T10:00:00Z,APPROVED,MGR001,2026-12-28T11:00:00Z,Improvement expected next week
CSV

# --------------------------------------------------
# POINTS TRANSACTIONS
#
# Approved balances:
# STF001: +100 -20 = 80
# STF002: +80 = 80
# STF004: +120 = 120
# STF005: +50 -10 = 40
#
# Pending and rejected transactions do not affect balances.
# --------------------------------------------------

cat > "$SNAPSHOT_DIR/points_transactions.csv" <<'CSV'
transaction_id,employee_id,type,points,reason,created_by_user_id,created_at,status,reviewed_by_user_id,reviewed_at,review_comment
PTS001,STF001,REWARD,100,Excellent stock accuracy,MGR001,2026-12-22T09:00:00Z,APPROVED,MGR002,2026-12-22T10:00:00Z,Approved for excellent work
PTS002,STF001,PENALTY,20,Repeated picking errors,MGR001,2026-12-24T09:00:00Z,APPROVED,MGR002,2026-12-24T10:00:00Z,Penalty approved after review
PTS003,STF002,REWARD,80,Consistent order processing,MGR001,2026-12-22T09:10:00Z,APPROVED,MGR003,2026-12-22T10:10:00Z,Approved for consistency
PTS004,STF003,REWARD,60,Teamwork and cooperation,MGR002,2026-12-23T09:00:00Z,PENDING_APPROVAL,,, 
PTS005,STF004,REWARD,120,Outstanding weekly performance,MGR002,2026-12-23T09:10:00Z,APPROVED,MGR004,2026-12-23T10:10:00Z,Approved for outstanding work
PTS006,STF005,REWARD,50,Successful stock organisation,MGR003,2026-12-23T09:20:00Z,APPROVED,MGR004,2026-12-23T10:20:00Z,Approved for contribution
PTS007,STF005,PENALTY,10,Incorrect stock handling,MGR003,2026-12-24T09:20:00Z,APPROVED,MGR004,2026-12-24T10:20:00Z,Penalty approved after review
PTS008,STF006,PENALTY,15,Proposed attendance penalty,MGR003,2026-12-24T09:30:00Z,REJECTED,MGR001,2026-12-24T10:30:00Z,Insufficient evidence
PTS009,STF007,REWARD,40,Positive customer feedback,MGR004,2026-12-24T09:40:00Z,PENDING_APPROVAL,,,
CSV

echo "Snapshot files created:"
find "$SNAPSHOT_DIR" -maxdepth 1 -type f -printf '  %f\n' | sort

# --------------------------------------------------
# BASIC FILE CHECKS
# --------------------------------------------------

echo
echo "[4/6] Checking CSV record counts..."

EXPECTED_FILES=(
    users.csv
    products.csv
    stock_transactions.csv
    attendance.csv
    evaluations.csv
    points_transactions.csv
)

for file in "${EXPECTED_FILES[@]}"; do
    if [[ ! -s "$SNAPSHOT_DIR/$file" ]]; then
        echo "ERROR: Missing or empty file: $file"
        exit 1
    fi
done

printf 'Users:              '
tail -n +2 "$SNAPSHOT_DIR/users.csv" | wc -l

printf 'Products:           '
tail -n +2 "$SNAPSHOT_DIR/products.csv" | wc -l

printf 'Stock transactions: '
tail -n +2 "$SNAPSHOT_DIR/stock_transactions.csv" | wc -l

printf 'Attendance:         '
tail -n +2 "$SNAPSHOT_DIR/attendance.csv" | wc -l

printf 'Evaluations:        '
tail -n +2 "$SNAPSHOT_DIR/evaluations.csv" | wc -l

printf 'Points transactions:'
tail -n +2 "$SNAPSHOT_DIR/points_transactions.csv" | wc -l

# --------------------------------------------------
# VALIDATE USING THE REAL JAVA APPLICATION
# --------------------------------------------------

echo
echo "[5/6] Validating snapshot with ApplicationContext..."

TMP_DIR="$(mktemp -d)"

cat > "$TMP_DIR/ValidateAndPublish.java" <<'JAVA'
import com.wms.ApplicationContext;
import com.wms.persistence.SnapshotManager;

import java.nio.file.Path;

public class ValidateAndPublish {

    public static void main(String[] args) throws Exception {
        Path dataDirectory = Path.of(args[0]);
        Path snapshotDirectory = Path.of(args[1]);

        // Load every CSV and execute application restoration validation.
        new ApplicationContext(snapshotDirectory);

        System.out.println("ApplicationContext validation successful.");

        // Publish only after successful validation.
        new SnapshotManager(dataDirectory)
                .publishSnapshot(snapshotDirectory);

        System.out.println("Snapshot published successfully.");
    }
}
JAVA

javac \
    -cp "$PROJECT_DIR/target/classes" \
    -d "$TMP_DIR" \
    "$TMP_DIR/ValidateAndPublish.java"

# This Java process validates first, then atomically updates CURRENT.
java \
    -cp "$PROJECT_DIR/target/classes:$TMP_DIR" \
    ValidateAndPublish \
    "$DATA_DIR" \
    "$SNAPSHOT_DIR"

PUBLISHED=1

echo
echo "[6/6] Confirming active snapshot..."

NEW_ACTIVE="$(tr -d '\r\n' < "$CURRENT_FILE")"

if [[ "$NEW_ACTIVE" != "$SNAPSHOT_NAME" ]]; then
    echo "ERROR: Active snapshot does not match the new snapshot."
    exit 1
fi

echo
echo "========================================"
echo " WMS SEED COMPLETED SUCCESSFULLY"
echo "========================================"
echo "Previous snapshot: $ACTIVE_NAME"
echo "New active snapshot: $NEW_ACTIVE"
echo "Backup location: $BACKUP_PATH"
echo
echo "All six CSV files passed Java restoration."
echo "Previous snapshots have been preserved."
echo
echo "You can now launch the application with:"
echo "  mvn exec:java"
echo
