# Warehouse Management System

A Java-based Warehouse Management System developed for **ICT711 Assessment 3**.

The application provides inventory management, employee management, attendance tracking, weekly performance evaluations, points and rewards, and reporting through both a graphical user interface (Swing) and a command-line interface (CLI).

## Features

- **Inventory Management:** Product management, stock receiving, stock issuing, stock history and low-stock monitoring.
- **User Management:** Support for administrators, warehouse managers and warehouse staff.
- **Attendance Management:** Record attendance, including present, late, absent and approved leave statuses.
- **Performance Evaluation:** Weekly employee evaluations using performance, productivity and attendance components.
- **Points and Rewards:** Create and review employee reward and penalty transactions with manager approval.
- **Reporting:** Generate CSV reports for inventory, stock transactions, employees, attendance, evaluations and points.
- **Data Persistence:** Store application data locally using CSV-based storage and validated snapshots.
- **Concurrency Protection:** Shared application locking to coordinate access to application data.

## Technology Stack

- Java 17+
- Java Swing
- Maven
- JUnit 5
- CSV-based file persistence

## Requirements

Install the following before running the application:

- JDK 17 or later
- Apache Maven 3.8 or later

Verify your installation:

```bash
java -version
mvn -version
```

## Getting Started

Clone the repository:

```bash
git clone https://github.com/ashique01/warehouse-management-system.git
cd warehouse-management-system
```

Build and verify the project:

```bash
mvn clean verify
```

## Running the Application

### Graphical User Interface (Swing)

Launch the desktop application:

```bash
mvn exec:java
```

### Command-Line Interface (CLI)

Launch the console application:

```bash
mvn exec:java -Dexec.args="--cli"
```

The application provides an initial administrator setup when no administrator has been configured.

## Project Structure

```text
src/
├── main/
│   └── java/com/wms/
│       ├── concurrent/       # Concurrency management
│       ├── exception/        # Application exceptions
│       ├── model/            # Domain models
│       │   ├── attendance/
│       │   ├── evaluation/
│       │   ├── inventory/
│       │   ├── points/
│       │   ├── transaction/
│       │   └── user/
│       ├── persistence/      # Persistence coordination
│       ├── service/          # Business logic and reporting
│       ├── storage/          # Data storage
│       └── ui/
│           ├── console/      # CLI interface
│           └── swing/        # Desktop GUI
└── test/
    └── java/com/wms/         # Automated tests
```

## Running Tests

Execute the complete test suite:

```bash
mvn clean verify
```

This compiles the application, executes the automated tests and packages the project.

## Runtime Data

Application data is stored locally in the `data/` directory.

Generated CSV reports are stored in:

```text
data/reports/
```

Runtime data and Maven build output are excluded from Git through `.gitignore`.

## Project Information

**Project:** Warehouse Management System  
**Course:** ICT711  
**Assessment:** Assessment 3  
**Language:** Java  
**Build Tool:** Maven
