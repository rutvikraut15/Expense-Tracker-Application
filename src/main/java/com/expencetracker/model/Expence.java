package com.expencetracker.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Expence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private double amount;
    private String category;

    /**
     * Transaction type: "EXPENSE" (default) or "INCOME".
     * Existing rows with null type are treated as expenses.
     */
    @Builder.Default
    private String type = "EXPENSE";

    @Temporal(TemporalType.DATE)
    private java.sql.Date date;

    private String description;

    @ManyToOne
    @JoinColumn(name = "user_Id")
    private User user;

    @PrePersist
    @PreUpdate
    private void normalizeType() {
        if (type == null || type.isBlank()) {
            type = "EXPENSE";
        } else {
            type = "INCOME".equalsIgnoreCase(type.trim()) ? "INCOME" : "EXPENSE";
        }
    }

    public boolean isIncome() {
        return "INCOME".equalsIgnoreCase(type);
    }

    @Override
    public String toString() {
        return "Expence{" +
                "id=" + id +
                ", title='" + title + '\'' +
                ", amount=" + amount +
                ", category='" + category + '\'' +
                ", type='" + type + '\'' +
                ", date=" + date +
                ", description='" + description + '\'' +
                ", userId=" + (user != null ? user.getId() : null) +
                '}';
    }
}
