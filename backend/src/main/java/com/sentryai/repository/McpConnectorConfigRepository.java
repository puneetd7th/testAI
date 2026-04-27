package com.sentryai.repository;

import com.sentryai.model.McpConnectorConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface McpConnectorConfigRepository extends JpaRepository<McpConnectorConfig, UUID> {
    Optional<McpConnectorConfig> findByName(String name);
}
