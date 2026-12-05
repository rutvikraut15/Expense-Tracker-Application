package com.expencetracker.App.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.expencetracker.model.Expence;
import com.expencetracker.model.User;

public interface ExpenceService {

   Optional<Expence> findById(Long id);

   Optional<Expence> findByIdAndUser(Long id, User user);

   double totalMonthlyExpense(Long userId);

   double totalMonthlyIncome(Long userId);

   double totalExpence(Long userId);

   double totalIncome(Long userId);

   void saveNewExpence(Expence expence);

   boolean deleteTransactionForUser(Long id, User user);

   List<Expence> viewTransactions();

   long numberOfTransaction(User user);

   String topSpendingCategory(User user);

   double lastTransaction(User user);

   Expence lastTransactionDetails(User user);

   List<Expence> getRecentTransactions(User user);

   Map<String, Double> getCategoryWiseSpending(User user);

   Map<String, Object> getMonthlyIncomeVsExpense(User user, int months);

   Map<String, Object> getSpendingTrend(User user, int days);

   List<Expence> getExpensesByUser(User user);

   List<Expence> viewTransactionsByUser(Long userId);

   List<Expence> searchTransactions(User user, String keyword, String type, String category, LocalDate from, LocalDate to);

   List<String> getDistinctCategories(User user);
}
