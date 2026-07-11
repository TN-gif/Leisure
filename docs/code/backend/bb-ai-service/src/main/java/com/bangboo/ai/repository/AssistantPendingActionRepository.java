package com.bangboo.ai.repository;

import com.bangboo.ai.entity.AssistantPendingAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AssistantPendingActionRepository extends JpaRepository<AssistantPendingAction, String> {
    Optional<AssistantPendingAction> findByIdAndUserId(String id, Long userId);
}
