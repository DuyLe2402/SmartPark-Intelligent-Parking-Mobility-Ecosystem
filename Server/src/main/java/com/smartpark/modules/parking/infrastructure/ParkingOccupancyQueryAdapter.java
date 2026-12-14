package com.smartpark.modules.parking.infrastructure;

import com.smartpark.common.domain.VehicleType;
import com.smartpark.modules.parking.application.ParkingOccupancyQueryPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * Real PostgreSQL occupancy query implementation (SRS BR-V3-01, BE-05).
 * present = active/awaiting_payment/paid/exception sessions; held = non-expired HELD capacity_holds.
 */
@Component
public class ParkingOccupancyQueryAdapter implements ParkingOccupancyQueryPort {

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public ParkingOccupancyQueryAdapter(JdbcTemplate jdbcTemplate, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    @Override
    public Map<VehicleType, OccupancyCounts> findOccupancyByLot(UUID lotId) {
        Map<VehicleType, Integer> presentMap = new EnumMap<>(VehicleType.class);
        Map<VehicleType, Integer> heldMap = new EnumMap<>(VehicleType.class);

        jdbcTemplate.query(
                """
                SELECT vehicle_type, COUNT(*) AS cnt
                FROM parking_sessions
                WHERE lot_id = ?
                  AND status IN ('ACTIVE', 'AWAITING_PAYMENT', 'PAID', 'EXCEPTION')
                GROUP BY vehicle_type
                """,
                rs -> {
                    VehicleType type = VehicleType.valueOf(rs.getString("vehicle_type"));
                    presentMap.put(type, rs.getInt("cnt"));
                },
                lotId
        );

        Timestamp now = Timestamp.from(clock.instant());
        jdbcTemplate.query(
                """
                SELECT vehicle_type, COUNT(*) AS cnt
                FROM capacity_holds
                WHERE lot_id = ?
                  AND status = 'HELD'
                  AND expires_at > ?
                GROUP BY vehicle_type
                """,
                rs -> {
                    VehicleType type = VehicleType.valueOf(rs.getString("vehicle_type"));
                    heldMap.put(type, rs.getInt("cnt"));
                },
                lotId,
                now
        );

        Map<VehicleType, OccupancyCounts> result = new EnumMap<>(VehicleType.class);
        for (VehicleType vt : VehicleType.values()) {
            int present = presentMap.getOrDefault(vt, 0);
            int held = heldMap.getOrDefault(vt, 0);
            if (present > 0 || held > 0) {
                result.put(vt, new OccupancyCounts(present, held));
            }
        }
        return result;
    }
}
