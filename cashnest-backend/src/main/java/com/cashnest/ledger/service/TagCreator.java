package com.cashnest.ledger.service;

import com.cashnest.ledger.domain.Tag;
import com.cashnest.ledger.repository.TagRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Creates a tag in its own transaction. PostgreSQL refuses every statement after a unique violation in the same
 * transaction, so a lost race on uk_tags_user_id_lower_name must not abort the request transaction. The caller finds
 * the tag again afterwards, whoever created it.
 */
@Component
public class TagCreator {

    private static final String UNIQUE_NAME = "uk_tags_user_id_lower_name";

    private final TagRepository tagRepository;
    private final TransactionTemplate newTransaction;

    public TagCreator(TagRepository tagRepository, PlatformTransactionManager transactionManager) {
        this.tagRepository = tagRepository;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** 태그를 새 트랜잭션으로 만든다. 같은 이름(대소문자 무시)이 이미 있으면 만들지 않고 넘어간다. */
    public void createIfAbsent(Long userId, String name) {
        try {
            newTransaction.executeWithoutResult(status -> tagRepository.saveAndFlush(Tag.create(userId, name)));
        } catch (DataIntegrityViolationException e) {
            if (!isViolationOfUniqueName(e)) {
                throw e;
            }
        }
    }

    private boolean isViolationOfUniqueName(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && UNIQUE_NAME.equalsIgnoreCase(cve.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
