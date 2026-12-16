package com.cashnest.category.repository;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndType(Long userId, CategoryType type);
}
