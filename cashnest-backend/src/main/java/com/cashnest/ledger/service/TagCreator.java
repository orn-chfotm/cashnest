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
 * 태그를 자체 트랜잭션으로 만든다. PostgreSQL은 같은 트랜잭션에서 유일 제약을 위반하면 이후 모든 문장을 거부하므로,
 * uk_tags_user_id_lower_name 경쟁에서 져도 요청 트랜잭션이 중단되면 안 된다. 호출한 쪽은 누가 만들었든
 * 이후에 그 태그를 다시 찾는다.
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
