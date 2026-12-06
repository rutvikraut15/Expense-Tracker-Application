package com.expencetracker.repository;

import java.sql.Date;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.expencetracker.model.Expence;
import com.expencetracker.model.User;

@Repository
public interface ExpenceRepository extends JpaRepository<Expence, Long> {

    List<Expence> findByUserId(Long userId);

    Optional<Expence> findByIdAndUser(Long id, User user);

    long countByUser(User user);

    @Query("SELECT DISTINCT e.category FROM Expence e WHERE e.user = :user AND e.category IS NOT NULL ORDER BY e.category ASC")
    List<String> findDistinctCategories(@Param("user") User user);

    @Query("""
            SELECT e.category, SUM(e.amount)
            FROM Expence e
            WHERE e.user = :user
              AND (e.type IS NULL OR UPPER(e.type) <> 'INCOME')
              AND (:fromDate IS NULL OR e.date >= :fromDate)
              AND (:toDate   IS NULL OR e.date <= :toDate)
              AND (:category IS NULL OR :category = '' OR e.category = :category)
              AND (:minAmt   IS NULL OR e.amount >= :minAmt)
              AND (:maxAmt   IS NULL OR e.amount <= :maxAmt)
            GROUP BY e.category
            ORDER BY SUM(e.amount) DESC
            """)
    List<Object[]> sumByCategory(@Param("user") User user,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("category") String category,
            @Param("minAmt") Double minAmt,
            @Param("maxAmt") Double maxAmt);

    @Query("""
            SELECT e.date, SUM(e.amount)
            FROM Expence e
            WHERE e.user = :user
              AND (e.type IS NULL OR UPPER(e.type) <> 'INCOME')
              AND (:fromDate IS NULL OR e.date >= :fromDate)
              AND (:toDate   IS NULL OR e.date <= :toDate)
              AND (:category IS NULL OR :category = '' OR e.category = :category)
              AND (:minAmt   IS NULL OR e.amount >= :minAmt)
              AND (:maxAmt   IS NULL OR e.amount <= :maxAmt)
            GROUP BY e.date
            ORDER BY e.date ASC
            """)
    List<Object[]> sumByDate(@Param("user") User user,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("category") String category,
            @Param("minAmt") Double minAmt,
            @Param("maxAmt") Double maxAmt);

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM Expence e
            WHERE e.user = :user
              AND (e.type IS NULL OR UPPER(e.type) <> 'INCOME')
              AND (:fromDate IS NULL OR e.date >= :fromDate)
              AND (:toDate   IS NULL OR e.date <= :toDate)
              AND (:category IS NULL OR :category = '' OR e.category = :category)
              AND (:minAmt   IS NULL OR e.amount >= :minAmt)
              AND (:maxAmt   IS NULL OR e.amount <= :maxAmt)
            """)
    Double sumTotal(@Param("user") User user,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("category") String category,
            @Param("minAmt") Double minAmt,
            @Param("maxAmt") Double maxAmt);

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM Expence e
            WHERE e.user = :user
              AND UPPER(e.type) = 'INCOME'
              AND (:fromDate IS NULL OR e.date >= :fromDate)
              AND (:toDate   IS NULL OR e.date <= :toDate)
              AND (:category IS NULL OR :category = '' OR e.category = :category)
              AND (:minAmt   IS NULL OR e.amount >= :minAmt)
              AND (:maxAmt   IS NULL OR e.amount <= :maxAmt)
            """)
    Double sumIncomeTotal(@Param("user") User user,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("category") String category,
            @Param("minAmt") Double minAmt,
            @Param("maxAmt") Double maxAmt);

    @Query("SELECT e.category, SUM(e.amount) " +
            "FROM Expence e " +
            "WHERE e.user = :user " +
            "AND (e.type IS NULL OR UPPER(e.type) <> 'INCOME') " +
            "GROUP BY e.category " +
            "ORDER BY SUM(e.amount) DESC")
    List<Object[]> findCategorySpending(@Param("user") User user);

    Expence findTopByUserOrderByIdDesc(User user);

    List<Expence> findTop5ByUserOrderByDateDescIdDesc(User user);

    @Query("SELECT e.category, SUM(e.amount) FROM Expence e WHERE e.user = :user AND (e.type IS NULL OR UPPER(e.type) <> 'INCOME') GROUP BY e.category")
    List<Object[]> getCategoryWiseSpending(@Param("user") User user);

    List<Expence> findByUser(User user);

    List<Expence> findByUserOrderByDateDesc(User user);

    List<Expence> findByUserOrderByDateDescIdDesc(User user);

    @Query("SELECT e.category, SUM(e.amount) " +
            "FROM Expence e " +
            "WHERE e.user = :user " +
            "AND (e.type IS NULL OR UPPER(e.type) <> 'INCOME') " +
            "GROUP BY e.category " +
            "ORDER BY SUM(e.amount) DESC")
    List<Object[]> sumByCategorySimple(@Param("user") User user);

    List<Expence> findByUserAndCategoryOrderByDateDesc(User user, String category);

    List<Expence> findByCategory(String category);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expence e " +
            "WHERE e.user.id = :userId " +
            "AND (e.type IS NULL OR UPPER(e.type) <> 'INCOME') " +
            "AND EXTRACT(MONTH FROM e.date) = :month " +
            "AND EXTRACT(YEAR FROM e.date) = :year")
    Double findMonthlyTotalByUser(@Param("userId") Long userId,
            @Param("month") int month,
            @Param("year") int year);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expence e " +
            "WHERE e.user.id = :userId " +
            "AND UPPER(e.type) = 'INCOME' " +
            "AND EXTRACT(MONTH FROM e.date) = :month " +
            "AND EXTRACT(YEAR FROM e.date) = :year")
    Double findMonthlyIncomeByUser(@Param("userId") Long userId,
            @Param("month") int month,
            @Param("year") int year);

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM Expence e
            WHERE e.user.id = :userId
              AND (e.type IS NULL OR UPPER(e.type) <> 'INCOME')
            """)
    Double totalExpence(@Param("userId") Long userId);

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM Expence e
            WHERE e.user.id = :userId
              AND UPPER(e.type) = 'INCOME'
            """)
    Double totalIncome(@Param("userId") Long userId);
}
