package com.cashnest.ledger.repository;

import com.cashnest.ledger.domain.Tag;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, Long> {

    // 태그 이름은 한글 음절, ASCII 문자, 숫자만 쓰므로 upper()와 lower()의 비교 결과가 같다.
    Optional<Tag> findByUserIdAndNameIgnoreCase(Long userId, String name);
}
