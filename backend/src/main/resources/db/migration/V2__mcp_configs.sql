-- V2__mcp_configs.sql
-- Table for dynamic MCP connector configurations

CREATE TABLE IF NOT EXISTS mcp_connector_configs (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    name        VARCHAR(100) NOT NULL UNIQUE,
    type        VARCHAR(50)  NOT NULL, -- SPLUNK, DATABASE, REST_API
    description TEXT,
    config_json TEXT         NOT NULL, -- JSON object with specific settings
    enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TRIGGER update_mcp_configs_updated_at
    BEFORE UPDATE ON mcp_connector_configs
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
