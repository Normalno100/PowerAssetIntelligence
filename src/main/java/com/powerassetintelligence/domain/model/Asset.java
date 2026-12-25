package com.powerassetintelligence.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Asset {
    private final UUID id;
    private AssetType type;
    private String name;
    private LocalDate installationDate;
    private AssetStatus status;
    private String location;
    private String manufacturer;
    private AssetCriticality criticality;
    private Integer expectedServiceLifeYears;
    private Map<String, String> technicalParameters;
    private final long version;
    private final Instant createdAt;
    private final Instant updatedAt;

    public Asset(UUID id, AssetType type, String name, LocalDate installationDate, AssetStatus status, String location,
            String manufacturer, AssetCriticality criticality, Integer expectedServiceLifeYears,
            Map<String, String> technicalParameters) {
        this(id, type, name, installationDate, status, location, manufacturer, criticality, expectedServiceLifeYears,
                technicalParameters, 0, null, null);
    }

    public Asset(UUID id, AssetType type, String name, LocalDate installationDate, AssetStatus status, String location,
            String manufacturer, AssetCriticality criticality, Integer expectedServiceLifeYears,
            Map<String, String> technicalParameters, long version, Instant createdAt, Instant updatedAt) {
        if (id == null) {
            throw new IllegalArgumentException("Asset id must not be null");
        }
        if (type == null) {
            throw new IllegalArgumentException("Asset type must not be null");
        }
        validateName(name);
        validateInstallationDate(installationDate);
        if (status == null) {
            throw new IllegalArgumentException("Status must not be null");
        }
        validateRequiredText(location, "Location");
        validateRequiredText(manufacturer, "Manufacturer");
        if (criticality == null) {
            throw new IllegalArgumentException("Criticality must not be null");
        }
        validateServiceLifeYears(expectedServiceLifeYears);

        this.id = id;
        this.type = type;
        this.name = name.trim();
        this.installationDate = installationDate;
        this.status = status;
        this.location = location.trim();
        this.manufacturer = manufacturer.trim();
        this.criticality = criticality;
        this.expectedServiceLifeYears = expectedServiceLifeYears;
        this.technicalParameters = technicalParameters == null ? Map.of() : Map.copyOf(technicalParameters);
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public AssetType getType() { return type; }
    public String getName() { return name; }
    public LocalDate getInstallationDate() { return installationDate; }
    public AssetStatus getStatus() { return status; }

    /**
     * Transitions the asset to UNDER_MAINTENANCE status.
     * No-op if the asset is already UNDER_MAINTENANCE or DECOMMISSIONED.
     */
    public void startMaintenance() {
        if (this.status == AssetStatus.UNDER_MAINTENANCE || this.status == AssetStatus.DECOMMISSIONED) {
            return;
        }
        transitionTo(AssetStatus.UNDER_MAINTENANCE);
    }

    /**
     * Transitions the asset to DECOMMISSIONED status.
     * No-op if the asset is already DECOMMISSIONED.
     */
    public void decommission() {
        if (this.status == AssetStatus.DECOMMISSIONED) {
            return;
        }
        transitionTo(AssetStatus.DECOMMISSIONED);
    }

    /**
     * Partial update of mutable fields. Type is immutable after creation.
     * Null values are skipped (partial update). Validates domain invariants:
     * name not blank, installation date not in the future, serviceLife > 0,
     * and valid status transitions.
     */
    public void updateFields(String name,
                             LocalDate installationDate,
                             AssetStatus status,
                             String location,
                             String manufacturer,
                             AssetCriticality criticality,
                             Integer expectedServiceLifeYears,
                             Map<String, String> technicalParameters) {
        if (name != null) {
            validateName(name);
        }
        if (installationDate != null) {
            validateInstallationDate(installationDate);
        }
        if (status != null) {
            validateStatusTransition(this.status, status);
        }
        if (location != null) {
            validateRequiredText(location, "Location");
        }
        if (manufacturer != null) {
            validateRequiredText(manufacturer, "Manufacturer");
        }
        if (expectedServiceLifeYears != null) {
            validateServiceLifeYears(expectedServiceLifeYears);
        }

        if (name != null) {
            this.name = name.trim();
        }
        if (installationDate != null) {
            this.installationDate = installationDate;
        }
        if (status != null) {
            transitionTo(status);
        }
        if (location != null) {
            this.location = location.trim();
        }
        if (manufacturer != null) {
            this.manufacturer = manufacturer.trim();
        }
        if (criticality != null) {
            this.criticality = criticality;
        }
        if (expectedServiceLifeYears != null) {
            this.expectedServiceLifeYears = expectedServiceLifeYears;
        }
        if (technicalParameters != null) {
            this.technicalParameters = Map.copyOf(technicalParameters);
        }
    }

    public String getLocation() { return location; }
    public String getManufacturer() { return manufacturer; }
    public AssetCriticality getCriticality() { return criticality; }
    public Integer getExpectedServiceLifeYears() { return expectedServiceLifeYears; }
    public Map<String, String> getTechnicalParameters() { return technicalParameters; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    // ---- Private helpers for domain invariants ----

    private void transitionTo(AssetStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Status must not be null");
        }
        validateStatusTransition(this.status, newStatus);
        this.status = newStatus;
    }

    private static void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Asset name must not be blank");
        }
    }

    private static void validateRequiredText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
    }

    private static void validateInstallationDate(LocalDate installationDate) {
        if (installationDate == null) {
            throw new IllegalArgumentException("Installation date must not be null");
        }
        if (installationDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Installation date must not be in the future");
        }
    }

    private static void validateServiceLifeYears(Integer expectedServiceLifeYears) {
        if (expectedServiceLifeYears == null || expectedServiceLifeYears <= 0) {
            throw new IllegalArgumentException("expectedServiceLifeYears must be greater than 0");
        }
    }

    private void validateStatusTransition(AssetStatus from, AssetStatus to) {
        Set<AssetStatus> allowed = switch (from) {
            case ACTIVE -> Set.of(
                    AssetStatus.WARNING,
                    AssetStatus.CRITICAL,
                    AssetStatus.UNDER_MAINTENANCE,
                    AssetStatus.DECOMMISSIONED
            );
            case WARNING -> Set.of(
                    AssetStatus.CRITICAL,
                    AssetStatus.UNDER_MAINTENANCE,
                    AssetStatus.ACTIVE
            );
            case CRITICAL -> Set.of(
                    AssetStatus.UNDER_MAINTENANCE,
                    AssetStatus.ACTIVE
            );
            case UNDER_MAINTENANCE -> Set.of(
                    AssetStatus.ACTIVE,
                    AssetStatus.DECOMMISSIONED
            );
            case DECOMMISSIONED -> Set.of(); // terminal state
        };
        if (!allowed.contains(to)) {
            throw new IllegalStateException(
                    "Invalid status transition: " + from + " -> " + to);
        }
    }
}
