package com.cashnest.ledger.repository;

import com.cashnest.ledger.domain.Tag;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, Long> {

    // Tag names are Hangul syllables, ASCII letters and digits only, so upper() and lower() compare the same way.
    Optional<Tag> findByUserIdAndNameIgnoreCase(Long userId, String name);
}
