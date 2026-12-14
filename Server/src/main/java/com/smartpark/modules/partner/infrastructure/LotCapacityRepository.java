package com.smartpark.modules.partner.infrastructure;

import com.smartpark.modules.partner.domain.LotCapacityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LotCapacityRepository extends JpaRepository<LotCapacityEntity, UUID> {
    List<LotCapacityEntity> findByLotIdOrderByVehicleTypeAsc(UUID lotId);
}
