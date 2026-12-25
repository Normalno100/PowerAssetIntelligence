package com.powerassetintelligence.infrastructure.persistence.adapter;

import com.powerassetintelligence.application.port.out.MaintenanceRepositoryPort;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;
import com.powerassetintelligence.domain.model.MaintenanceRecord;
import com.powerassetintelligence.infrastructure.persistence.entity.AssetEntity;
import com.powerassetintelligence.infrastructure.persistence.mapper.PersistenceMapper;
import com.powerassetintelligence.infrastructure.persistence.repository.AssetRepository;
import com.powerassetintelligence.infrastructure.persistence.repository.MaintenanceRecordRepository;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class MaintenancePersistenceAdapter implements MaintenanceRepositoryPort {
    private final MaintenanceRecordRepository repository;
    private final AssetRepository assetRepository;

    public MaintenancePersistenceAdapter(
            MaintenanceRecordRepository repository,
            AssetRepository assetRepository
    ) {
        this.repository = repository;
        this.assetRepository = assetRepository;
    }

    @Override public MaintenanceRecord save(MaintenanceRecord record) {
        AssetEntity asset = assetRepository.findById(record.assetId())
                .orElseThrow(() -> new IllegalStateException(
                        "Asset not found: " + record.assetId()));
        var entity = new com.powerassetintelligence.infrastructure.persistence.entity.MaintenanceRecord(
                record.id(), asset,
                record.repairDate(), record.maintenanceType(), record.description(), record.repairCost(), record.failureCode(),
                record.performedBy(), record.replacedComponents());
        return PersistenceMapper.toDomain(repository.save(entity));
    }
    @Override public PageResult<MaintenanceRecord> findByAssetId(UUID assetId, PageRequest pageRequest) {
        var springPageable = PersistenceMapper.toSpringPageable(pageRequest);
        var result = repository.findByAssetId(assetId, springPageable);
        return new PageResult<>(result.getContent().stream().map(PersistenceMapper::toDomain).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }
    @Override public long countByAssetIdAndRepairDateGreaterThanEqual(UUID assetId, LocalDate repairDate) { return repository.countByAssetIdAndRepairDateGreaterThanEqual(assetId, repairDate); }
}
