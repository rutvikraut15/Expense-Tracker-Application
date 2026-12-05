# FinTrack — Personal Finance Tracking System

A full-stack **Personal Finance Tracking System** built with **Java 21, Spring Boot, Spring Security, Spring Data JPA, MySQL, and Thymeleaf**. Track income and expenses, visualize spending trends and category breakdowns with Chart.js, filter transaction history, and export PDF & Excel reports.

---

## Key Features

- **Authentication & Security**
  - Email & Password registration and login with **BCrypt** password hashing
  - **Google & Apple OAuth2** sign-in support (configurable via environment variables)
  - **CSRF protection** enabled across forms and logout, plus per-user data isolation
- **Dashboard**
  - Total Balance, Total Income, Total Expenses, and Monthly Savings KPIs
  - Monthly Income vs. Expenses comparison chart (last 6 months)
  - Expense Category Breakdown doughnut chart & 14-day Spending Trends line chart
  - Recent Transactions summary
- **Transaction Management**
  - Add, edit, and delete **Income** and **Expense** transactions
  - Search and filter by keyword, transaction type, category, and date range
- **Categories**
  - Visual category cards with transaction counts, spending share progress bars, and latest transaction info
- **Reports & Exports**
  - Date range, granularity (`daily`, `monthly`, `yearly`), category, and amount range filters
  - Period summary cards (Income, Expenses, Net Savings, Average Spend/Day, Peak Spending Day)
  - Export filtered or full statements as **PDF (OpenPDF)** or **Excel (Apache POI)**
- **Profile**
  - View account details and lifetime/monthly summaries, and edit display name or avatar URL
- **Responsive UI**
  - Clean fintech design built with Bootstrap 5, Bootstrap Icons, custom CSS, and a collapsible sidebar drawer for desktop, tablet, and mobile

---

## Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring MVC, Spring Data JPA, Hibernate |
| Security | Spring Security, OAuth2 Client, BCrypt, CSRF |
| Database | MySQL 8 (H2 in-memory for automated tests) |
| Frontend | Thymeleaf, HTML5, CSS3, Bootstrap 5, Chart.js |
| Exports | OpenPDF, Apache POI (`.xlsx`) |
| Build & Test | Maven Wrapper (`mvnw`), JUnit 5, Spring MockMvc |

---

## Getting Started

### 1. Prerequisites
- **Java 21+**
- **MySQL 8+** running locally

### 2. Configure Environment Variables
Copy `.env.example` to `.env` in the project root (never commit `.env`):

```properties
DB_URL=jdbc:mysql://localhost:3306/expensedb?createDatabaseIfNotExist=true
DB_USERNAME=root
DB_PASSWORD=your_mysql_password_here

# Optional OAuth2 providers
GOOGLE_CLIENT_ID=your_google_client_id
GOOGLE_CLIENT_SECRET=your_google_client_secret
APPLE_CLIENT_ID=your_apple_client_id
APPLE_CLIENT_SECRET=your_apple_client_secret
```

### 3. Run the Application
```bash
./mvnw spring-boot:run
```
On Windows PowerShell:
```powershell
.\mvnw.cmd spring-boot:run
```
Then open **http://localhost:8080**.

### 4. Run Tests
```powershell
.\mvnw.cmd test
```
Tests run against an in-memory H2 database configured in `src/test/resources/application.properties`.
