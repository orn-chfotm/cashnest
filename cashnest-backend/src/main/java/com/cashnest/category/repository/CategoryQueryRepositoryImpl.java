package com.cashnest.category.repository;

import static com.cashnest.category.domain.QCategory.category;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class CategoryQueryRepositoryImpl implements CategoryQueryRepository {

    private final JPAQueryFactory queryFactory;

    public CategoryQueryRepositoryImpl(JPAQueryFactory queryFactory) {
        this.queryFactory = queryFactory;
    }

    @Override
    public List<Category> findAllOrdered(Long userId, CategoryType type) {
        return queryFactory
                .selectFrom(category)
                .where(category.userId.eq(userId), typeEq(type))
                // type is stored as an enum string, so 'EXPENSE' < 'INCOME' puts EXPENSE first when no type filter is given.
                .orderBy(category.type.asc(), category.sortOrder.asc(), category.id.asc())
                .fetch();
    }

    @Override
    public Optional<Integer> findMaxSortOrder(Long userId, CategoryType type) {
        return Optional.ofNullable(queryFactory
                .select(category.sortOrder.max())
                .from(category)
                .where(category.userId.eq(userId), category.type.eq(type))
                .fetchOne());
    }

    private BooleanExpression typeEq(CategoryType type) {
        return type == null ? null : category.type.eq(type);
    }
}
