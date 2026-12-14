package com.smartpark.modules.partner.infrastructure;

import com.smartpark.modules.partner.domain.LotCapabilityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LotCapabilityRepository extends JpaRepository<LotCapabilityEntity, UUID> {
    List<LotCapabilityEntity> findByLotIdOrderByCapabilityAsc(UUID lotId);
}
