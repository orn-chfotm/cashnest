package com.cashnest.category.domain;

import com.cashnest.global.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 사용자가 거래에 붙이는 카테고리. 가입 때 기본 카테고리에서 복사된 것도 같은 형태다. */
@Entity
@Table(name = "categories")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private CategoryType type;

    @Column(nullable = false, length = 20)
    private String name;

    @Column(nullable = false, length = 7)
    private String color;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategoryIcon icon;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    private Category(Long userId, CategoryType type, String name, String color, CategoryIcon icon,
                     int sortOrder) {
        this.userId = userId;
        this.type = type;
        this.name = name;
        this.color = color;
        this.icon = icon;
        this.sortOrder = sortOrder;
    }

    public static Category create(Long userId, CategoryType type, String name, String color,
                                  CategoryIcon icon, int sortOrder) {
        return new Category(userId, type, name, color, icon, sortOrder);
    }

    public void update(CategoryUpdate changes) {
        this.name = changes.name();
        this.color = changes.color();
        this.icon = changes.icon();
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public CategoryType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public String getColor() {
        return color;
    }

    public CategoryIcon getIcon() {
        return icon;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
