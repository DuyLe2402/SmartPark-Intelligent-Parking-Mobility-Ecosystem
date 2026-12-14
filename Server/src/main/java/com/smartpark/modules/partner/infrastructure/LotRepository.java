package com.smartpark.modules.partner.infrastructure;

import com.smartpark.modules.partner.domain.LotEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface LotRepository extends JpaRepository<LotEntity, UUID> {
}
