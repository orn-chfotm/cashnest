package com.cashnest.category.service;

import com.cashnest.category.domain.Category;
import com.cashnest.category.repository.CategoryRepository;
import com.cashnest.category.repository.DefaultCategoryRepository;
import com.cashnest.user.domain.UserRegisteredEvent;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// Must stay a synchronous @EventListener: it runs in the signup transaction, so a failed copy rolls the signup back.
@Component
@RequiredArgsConstructor
public class DefaultCategoryCopyListener {

    private final DefaultCategoryRepository defaultCategoryRepository;
    private final CategoryRepository categoryRepository;

    @EventListener
    public void on(UserRegisteredEvent event) {
        List<Category> copies = defaultCategoryRepository.findAllByOrderByTypeAscSortOrderAsc().stream()
                .map(d -> Category.create(event.userId(), d.getType(), d.getName(), d.getColor(), d.getIcon(),
                        d.getSortOrder()))
                .toList();
        categoryRepository.saveAllAndFlush(copies);
    }
}
