package com.smartpark.modules.partner.infrastructure;

import com.smartpark.modules.partner.domain.LotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface LotRepository extends JpaRepository<LotEntity, UUID> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE LotEntity l
            SET l.lotType = :lotType,
                l.operatingMode = :operatingMode,
                l.uiPreset = :uiPreset,
                l.configVersion = l.configVersion + 1
            WHERE l.id = :lotId AND l.configVersion = :expectedVersion
            """)
    int updateConfigAtomically(@Param("lotId") UUID lotId,
                               @Param("expectedVersion") long expectedVersion,
                               @Param("lotType") String lotType,
                               @Param("operatingMode") String operatingMode,
                               @Param("uiPreset") String uiPreset);
}
