package com.cashnest.category.service;

import com.cashnest.user.domain.UserRegisteredEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// Test-phase skeleton: copies nothing yet. Must stay a synchronous @EventListener (same transaction as the signup).
@Component
public class DefaultCategoryCopyListener {

    @EventListener
    public void on(UserRegisteredEvent event) {
    }
}
