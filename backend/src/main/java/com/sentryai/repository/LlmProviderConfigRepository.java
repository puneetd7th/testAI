package com.sentryai.repository;

import com.sentryai.model.LlmProviderConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface LlmProviderConfigRepository extends JpaRepository<LlmProviderConfig, UUID> {

    Optional<LlmProviderConfig> findByProviderName(String providerName);

    /** Returns the currently active provider config. */
    @Query("SELECT c FROM LlmProviderConfig c WHERE c.active = true AND c.enabled = true")
    Optional<LlmProviderConfig> findActiveProvider();

    /** Deactivate all providers before setting a new active one. */
    @Modifying
    @Transactional
    @Query("UPDATE LlmProviderConfig c SET c.active = false")
    void deactivateAll();
}
