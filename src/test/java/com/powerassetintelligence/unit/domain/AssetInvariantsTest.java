package com.powerassetintelligence.unit.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.powerassetintelligence.domain.model.Asset;
import com.powerassetintelligence.domain.model.AssetCriticality;
import com.powerassetintelligence.domain.model.AssetStatus;
import com.powerassetintelligence.domain.model.AssetType;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class AssetInvariantsTest {

    private static final UUID ASSET_ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
    private static final LocalDate INSTALLATION_DATE = LocalDate.of(2020, 1, 1);

    private Asset createAsset(
            UUID id,
            AssetType type,
            String name,
            LocalDate installationDate,
            AssetStatus status,
            String location,
            String manufacturer,
            AssetCriticality criticality,
            Integer expectedServiceLifeYears,
            Map<String, String> technicalParameters
    ) {
        return new Asset(
                id,
                type,
                name,
                installationDate,
                status,
                location,
                manufacturer,
                criticality,
                expectedServiceLifeYears,
                technicalParameters
        );
    }

    private Asset validAsset() {
        return createAsset(
                ASSET_ID,
                AssetType.TRANSFORMER,
                "TX-001",
                INSTALLATION_DATE,
                AssetStatus.ACTIVE,
                "Substation-North",
                "ABB",
                AssetCriticality.HIGH,
                30,
                Map.of("kv", "110")
        );
    }

    @Nested
    @DisplayName("Конструктор: обязательные поля и инварианты")
    class ConstructorInvariantTests {

        @Test
        @DisplayName("id не может быть null")
        void constructor_withNullId_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    null,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("type не может быть null")
        void constructor_withNullType_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    null,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("name не может быть null или пустым")
        void constructor_withBlankName_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    null,
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "   ",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("installationDate не может быть null")
        void constructor_withNullInstallationDate_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    null,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("installationDate не может быть в будущем")
        void constructor_withFutureInstallationDate_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    LocalDate.now().plusDays(1),
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("status не может быть null")
        void constructor_withNullStatus_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    null,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("location и manufacturer не могут быть null или пустыми")
        void constructor_withBlankLocationOrManufacturer_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    null,
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "   ",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    null,
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "   ",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("criticality не может быть null")
        void constructor_withNullCriticality_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    null,
                    30,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("expectedServiceLifeYears должен быть > 0 и не null")
        void constructor_withInvalidServiceLife_throws() {
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    null,
                    Map.of()
            ));
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    0,
                    Map.of()
            ));
            assertThrows(IllegalArgumentException.class, () -> createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    -5,
                    Map.of()
            ));
        }

        @Test
        @DisplayName("валидный конструктор обрезает пробелы у name/location/manufacturer")
        void constructor_withValidFields_trimsTextFields() {
            Asset asset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "  TX-001  ",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "  Substation-North  ",
                    "  ABB  ",
                    AssetCriticality.HIGH,
                    30,
                    Map.of("kv", "110")
            );

            assertEquals("TX-001", asset.getName());
            assertEquals("Substation-North", asset.getLocation());
            assertEquals("ABB", asset.getManufacturer());
        }

        @Test
        @DisplayName("null technicalParameters допустим и превращается в пустую неизменяемую map")
        void constructor_withNullTechnicalParameters_createsEmptyImmutableMap() {
            Asset asset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    null
            );

            assertTrue(asset.getTechnicalParameters().isEmpty());
            assertThrows(UnsupportedOperationException.class,
                    () -> asset.getTechnicalParameters().put("kv", "220"));
        }
    }

    @Nested
    @DisplayName("technicalParameters: неизменяемость и защитная копия")
    class TechnicalParametersTests {

        @Test
        @DisplayName("getTechnicalParameters() возвращает неизменяемую map")
        void getTechnicalParameters_isUnmodifiable() {
            Asset asset = validAsset();
            Map<String, String> parameters = asset.getTechnicalParameters();

            assertThrows(UnsupportedOperationException.class, () -> parameters.put("phase", "3"));
            assertThrows(UnsupportedOperationException.class, () -> parameters.remove("kv"));
            assertThrows(UnsupportedOperationException.class, parameters::clear);
            assertEquals("110", asset.getTechnicalParameters().get("kv"));
        }

        @Test
        @DisplayName("изменение исходной map после конструктора не влияет на Asset")
        void constructor_copiesTechnicalParameters() {
            Map<String, String> source = new HashMap<>();
            source.put("kv", "110");

            Asset asset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.ACTIVE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    source
            );
            source.put("kv", "220");

            assertEquals("110", asset.getTechnicalParameters().get("kv"));
        }

        @Test
        @DisplayName("updateFields копирует и делает неизменяемыми technicalParameters")
        void updateFields_copiesTechnicalParameters() {
            Asset asset = validAsset();
            Map<String, String> source = new HashMap<>();
            source.put("kv", "220");

            asset.updateFields(null, null, null, null, null, null, null, source);
            source.put("kv", "330");

            assertEquals("220", asset.getTechnicalParameters().get("kv"));
            assertThrows(UnsupportedOperationException.class,
                    () -> asset.getTechnicalParameters().put("phase", "3"));
        }
    }

    @Nested
    @DisplayName("updateFields: валидация инвариантов")
    class UpdateFieldsInvariantTests {

        @Test
        @DisplayName("installationDate в будущем отклоняется")
        void updateFields_withFutureInstallationDate_throws() {
            Asset asset = validAsset();
            LocalDate originalDate = asset.getInstallationDate();

            assertThrows(IllegalArgumentException.class,
                    () -> asset.updateFields(null, LocalDate.now().plusDays(1), null, null, null, null, null, null));
            assertEquals(originalDate, asset.getInstallationDate());
        }

        @Test
        @DisplayName("пустая location/manufacturer отклоняется")
        void updateFields_withBlankRequiredText_throws() {
            Asset asset = validAsset();

            assertThrows(IllegalArgumentException.class,
                    () -> asset.updateFields(null, null, null, "   ", null, null, null, null));
            assertThrows(IllegalArgumentException.class,
                    () -> asset.updateFields(null, null, null, null, "   ", null, null, null));
        }

        @Test
        @DisplayName("при невалидном статусе остальные поля не меняются")
        void updateFields_withInvalidStatus_doesNotMutateOtherFields() {
            Asset asset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.DECOMMISSIONED,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            );

            assertThrows(IllegalStateException.class, () -> asset.updateFields(
                    "TX-Updated",
                    null,
                    AssetStatus.ACTIVE,
                    "Substation-South",
                    null,
                    null,
                    null,
                    null
            ));
            assertEquals("TX-001", asset.getName());
            assertEquals("Substation-North", asset.getLocation());
            assertEquals(AssetStatus.DECOMMISSIONED, asset.getStatus());
        }
    }

    @Nested
    @DisplayName("Единые переходы статусов")
    class StatusTransitionConsistencyTests {

        @Test
        @DisplayName("decommission() из WARNING запрещён (как и через updateFields)")
        void decommission_fromWarning_throws() {
            Asset asset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.WARNING,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            );

            assertThrows(IllegalStateException.class, asset::decommission);
            assertEquals(AssetStatus.WARNING, asset.getStatus());
        }

        @Test
        @DisplayName("decommission() из CRITICAL запрещён (как и через updateFields)")
        void decommission_fromCritical_throws() {
            Asset asset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.CRITICAL,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            );

            assertThrows(IllegalStateException.class, asset::decommission);
            assertEquals(AssetStatus.CRITICAL, asset.getStatus());
        }

        @Test
        @DisplayName("startMaintenance() разрешён из WARNING и CRITICAL")
        void startMaintenance_fromWarningAndCritical_succeeds() {
            Asset warningAsset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.WARNING,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            );
            warningAsset.startMaintenance();
            assertEquals(AssetStatus.UNDER_MAINTENANCE, warningAsset.getStatus());

            Asset criticalAsset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.CRITICAL,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            );
            criticalAsset.startMaintenance();
            assertEquals(AssetStatus.UNDER_MAINTENANCE, criticalAsset.getStatus());
        }

        @Test
        @DisplayName("startMaintenance() из UNDER_MAINTENANCE — no-op")
        void startMaintenance_alreadyUnderMaintenance_isNoOp() {
            Asset asset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.UNDER_MAINTENANCE,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            );

            asset.startMaintenance();
            assertEquals(AssetStatus.UNDER_MAINTENANCE, asset.getStatus());
        }

        @Test
        @DisplayName("decommission() из DECOMMISSIONED — no-op")
        void decommission_alreadyDecommissioned_isNoOp() {
            Asset asset = createAsset(
                    ASSET_ID,
                    AssetType.TRANSFORMER,
                    "TX-001",
                    INSTALLATION_DATE,
                    AssetStatus.DECOMMISSIONED,
                    "Substation-North",
                    "ABB",
                    AssetCriticality.HIGH,
                    30,
                    Map.of()
            );

            asset.decommission();
            assertEquals(AssetStatus.DECOMMISSIONED, asset.getStatus());
        }
    }
}
