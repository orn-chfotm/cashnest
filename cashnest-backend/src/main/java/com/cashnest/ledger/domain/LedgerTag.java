package com.cashnest.ledger.domain;

import com.cashnest.global.domain.BaseTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 거래와 태그의 연결. created_at이 태그를 그 거래에 마지막으로 붙인 시각이다. */
@Entity
@Table(name = "ledger_tags")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LedgerTag extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ledger_id", nullable = false, updatable = false)
    private Ledger ledger;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tag_id", nullable = false, updatable = false)
    private Tag tag;

    private LedgerTag(Ledger ledger, Tag tag) {
        this.ledger = ledger;
        this.tag = tag;
    }

    static LedgerTag create(Ledger ledger, Tag tag) {
        return new LedgerTag(ledger, tag);
    }

    public Long getId() {
        return id;
    }

    public Ledger getLedger() {
        return ledger;
    }

    public Tag getTag() {
        return tag;
    }
}
