package com.cashnest.ledger.domain;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.global.domain.BaseTimeEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "ledgers")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ledger extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CategoryType type;

    @Column(nullable = false)
    private long amount;

    @Column(name = "ledger_date", nullable = false)
    private LocalDate ledgerDate;

    @Column(length = 200)
    private String memo;

    @Column(name = "payment_method", length = 30)
    private String paymentMethod;

    @OneToMany(mappedBy = "ledger", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LedgerTag> tagLinks = new ArrayList<>();

    private Ledger(Long userId, LedgerUpdate values) {
        this.userId = userId;
        update(values);
    }

    public static Ledger create(Long userId, LedgerUpdate values) {
        return new Ledger(userId, values);
    }

    public void update(LedgerUpdate values) {
        this.category = values.category();
        this.type = values.type();
        this.amount = values.amount();
        this.ledgerDate = values.ledgerDate();
        this.memo = values.memo();
        this.paymentMethod = values.paymentMethod();
    }

    /** Keeps the link rows of tags that stay (their created_at is kept), removes the others, adds the new ones. */
    public void replaceTags(List<Tag> newTags) {
        Set<Long> wanted = new HashSet<>();
        newTags.forEach(tag -> wanted.add(tag.getId()));
        tagLinks.removeIf(link -> !wanted.contains(link.getTag().getId()));
        Set<Long> linked = new HashSet<>();
        tagLinks.forEach(link -> linked.add(link.getTag().getId()));
        for (Tag tag : newTags) {
            if (linked.add(tag.getId())) {
                tagLinks.add(LedgerTag.create(this, tag));
            }
        }
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Category getCategory() {
        return category;
    }

    public CategoryType getType() {
        return type;
    }

    public long getAmount() {
        return amount;
    }

    public LocalDate getLedgerDate() {
        return ledgerDate;
    }

    public String getMemo() {
        return memo;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public List<LedgerTag> getTagLinks() {
        return Collections.unmodifiableList(tagLinks);
    }
}
