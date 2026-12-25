-- V5__add_postgresql_retention_function.sql
-- PostgreSQL-specific: retention cleanup function
-- This migration is only applied when using PostgreSQL (not H2 in tests)

-- Create function for soft deletion of old telemetry
CREATE OR REPLACE FUNCTION cleanup_old_telemetry(days_to_keep INTEGER DEFAULT 730)
RETURNS BIGINT AS $$
DECLARE
    deleted_count BIGINT;
BEGIN
    DELETE FROM telemetry_records
    WHERE created_at < NOW() - (days_to_keep || ' days')::INTERVAL;
    GET DIAGNOSTICS deleted_count = ROW_COUNT;
    RETURN deleted_count;
END;
$$ LANGUAGE plpgsql;
