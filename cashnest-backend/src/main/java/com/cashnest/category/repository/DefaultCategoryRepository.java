package com.cashnest.category.repository;

import com.cashnest.category.domain.DefaultCategory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DefaultCategoryRepository extends JpaRepository<DefaultCategory, Long> {

    List<DefaultCategory> findAllByOrderByTypeAscSortOrderAsc();
}
