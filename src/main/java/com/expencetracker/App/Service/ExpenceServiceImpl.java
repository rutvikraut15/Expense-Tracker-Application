package com.expencetracker.App.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.expencetracker.model.Expence;
import com.expencetracker.model.User;
import com.expencetracker.repository.ExpenceRepository;
import com.expencetracker.repository.UserRepository;

@Service
public class ExpenceServiceImpl implements ExpenceService {

    @Autowired
    ExpenceRepository repo;

    @Autowired
    UserRepository userRepo;

    @Override
    public Optional<Expence> findById(Long id) {
        return repo.findById(id);
    }

    @Override
    public Optional<Expence> findByIdAndUser(Long id, User user) {
        return repo.findByIdAndUser(id, user);
    }

    @Override
    public double totalMonthlyExpense(Long userId) {
        LocalDate today = LocalDate.now();
        Double total = repo.findMonthlyTotalByUser(userId, today.getMonthValue(), today.getYear());
        return total != null ? total : 0.0;
    }

    @Override
    public double totalMonthlyIncome(Long userId) {
        LocalDate today = LocalDate.now();
        Double total = repo.findMonthlyIncomeByUser(userId, today.getMonthValue(), today.getYear());
        return total != null ? total : 0.0;
    }

    @Override
    public void saveNewExpence(Expence expence) {
        repo.save(expence);
    }

    @Override
    public boolean deleteTransactionForUser(Long id, User user) {
        Optional<Expence> existing = repo.findByIdAndUser(id, user);
        if (existing.isPresent()) {
            repo.delete(existing.get());
            return true;
        }
        return false;
    }

    @Override
    public List<Expence> viewTransactions() {
        return repo.findAll();
    }

    @Override
    public long numberOfTransaction(User loggedInUser) {
        return repo.countByUser(loggedInUser);
    }

    @Override
    public String topSpendingCategory(User user) {
        List<Object[]> result = repo.findCategorySpending(user);
        if (!result.isEmpty() && result.get(0)[0] != null) {
            return result.get(0)[0].toString();
        }
        return "No Expense Yet";
    }

    @Override
    public double lastTransaction(User user) {
        Expence lastExp = repo.findTopByUserOrderByIdDesc(user);
        return lastExp != null ? lastExp.getAmount() : 0.0;
    }

    @Override
    public Expence lastTransactionDetails(User user) {
        return repo.findTopByUserOrderByIdDesc(user);
    }

    @Override
    public List<Expence> getRecentTransactions(User user) {
        return repo.findTop5ByUserOrderByDateDescIdDesc(user);
    }

    @Override
    public Map<String, Double> getCategoryWiseSpending(User user) {
        List<Object[]> data = repo.getCategoryWiseSpending(user);
        Map<String, Double> result = new LinkedHashMap<>();

        for (Object[] row : data) {
            String category = row[0] != null ? row[0].toString() : "Uncategorized";
            Double total = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
            result.put(category, total);
        }
        return result;
    }

    @Override
    public Map<String, Object> getMonthlyIncomeVsExpense(User user, int months) {
        int count = Math.max(1, months);
        YearMonth current = YearMonth.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

        List<String> labels = new ArrayList<>();
        List<Double> incomeValues = new ArrayList<>();
        List<Double> expenseValues = new ArrayList<>();

        for (int i = count - 1; i >= 0; i--) {
            YearMonth ym = current.minusMonths(i);
            labels.add(ym.format(fmt));

            Double inc = repo.findMonthlyIncomeByUser(user.getId(), ym.getMonthValue(), ym.getYear());
            Double exp = repo.findMonthlyTotalByUser(user.getId(), ym.getMonthValue(), ym.getYear());

            incomeValues.add(inc != null ? inc : 0.0);
            expenseValues.add(exp != null ? exp : 0.0);
        }

        Map<String, Object> chart = new HashMap<>();
        chart.put("labels", labels);
        chart.put("income", incomeValues);
        chart.put("expense", expenseValues);
        return chart;
    }

    @Override
    public Map<String, Object> getSpendingTrend(User user, int days) {
        int totalDays = Math.max(1, days);
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(totalDays - 1L);

        List<Object[]> rows = repo.sumByDate(
                user,
                java.sql.Date.valueOf(start),
                java.sql.Date.valueOf(end),
                null,
                null,
                null);

        Map<LocalDate, Double> byDate = new HashMap<>();
        for (Object[] row : rows) {
            if (row[0] instanceof java.sql.Date sqlDate && row[1] != null) {
                byDate.put(sqlDate.toLocalDate(), ((Number) row[1]).doubleValue());
            }
        }

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
        List<String> labels = new ArrayList<>();
        List<Double> values = new ArrayList<>();

        for (int i = 0; i < totalDays; i++) {
            LocalDate day = start.plusDays(i);
            labels.add(day.format(fmt));
            values.add(byDate.getOrDefault(day, 0.0));
        }

        Map<String, Object> trend = new HashMap<>();
        trend.put("labels", labels);
        trend.put("values", values);
        return trend;
    }

    @Override
    public List<Expence> getExpensesByUser(User user) {
        return repo.findByUserOrderByDateDescIdDesc(user);
    }

    @Override
    public List<Expence> viewTransactionsByUser(Long userId) {
        Optional<User> userOpt = userRepo.findById(userId);
        if (userOpt.isPresent()) {
            return repo.findByUserOrderByDateDescIdDesc(userOpt.get());
        }
        return repo.findByUserId(userId);
    }

    @Override
    public List<Expence> searchTransactions(User user, String keyword, String type, String category, LocalDate from, LocalDate to) {
        List<Expence> all = repo.findByUserOrderByDateDescIdDesc(user);
        String kw = keyword != null ? keyword.trim().toLowerCase(Locale.ENGLISH) : "";
        String typeFilter = type != null ? type.trim().toUpperCase(Locale.ENGLISH) : "";
        String catFilter = category != null ? category.trim() : "";

        List<Expence> filtered = new ArrayList<>();
        for (Expence tx : all) {
            if (!kw.isEmpty()) {
                String title = tx.getTitle() != null ? tx.getTitle().toLowerCase(Locale.ENGLISH) : "";
                String desc = tx.getDescription() != null ? tx.getDescription().toLowerCase(Locale.ENGLISH) : "";
                String cat = tx.getCategory() != null ? tx.getCategory().toLowerCase(Locale.ENGLISH) : "";
                if (!title.contains(kw) && !desc.contains(kw) && !cat.contains(kw)) {
                    continue;
                }
            }
            if (!typeFilter.isEmpty()) {
                String txType = tx.isIncome() ? "INCOME" : "EXPENSE";
                if (!txType.equals(typeFilter)) {
                    continue;
                }
            }
            if (!catFilter.isEmpty()) {
                if (tx.getCategory() == null || !tx.getCategory().equalsIgnoreCase(catFilter)) {
                    continue;
                }
            }
            if (from != null && tx.getDate() != null && tx.getDate().toLocalDate().isBefore(from)) {
                continue;
            }
            if (to != null && tx.getDate() != null && tx.getDate().toLocalDate().isAfter(to)) {
                continue;
            }
            filtered.add(tx);
        }
        return filtered;
    }

    @Override
    public List<String> getDistinctCategories(User user) {
        return repo.findDistinctCategories(user);
    }

    @Override
    public double totalExpence(Long userId) {
        Double total = repo.totalExpence(userId);
        return total != null ? total : 0.0;
    }

    @Override
    public double totalIncome(Long userId) {
        Double total = repo.totalIncome(userId);
        return total != null ? total : 0.0;
    }
}
