package com.cashnest.ai.repository;

import com.cashnest.ai.domain.AiUsage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiUsageRepository extends JpaRepository<AiUsage, Long> {
}
