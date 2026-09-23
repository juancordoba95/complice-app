package com.juancordoba.complice_app.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "preferences", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_category", columnNames = {"userId", "category"})
})
public class Preference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PreferenceCategory category;

    @Column(nullable = false)
    private String value;

    // Getters y setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public PreferenceCategory getCategory() { return category; }
    public void setCategory(PreferenceCategory category) { this.category = category; }

    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
}
