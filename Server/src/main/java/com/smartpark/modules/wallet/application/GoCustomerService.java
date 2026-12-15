package com.smartpark.modules.wallet.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.VehicleType;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.parking.application.ParkingOccupancyQueryPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Live SmartPark Go customer wallet, session payment, and capacity-hold reservation service (SRS BE-05, BE-06, BE-08).
 */
@Service
public class GoCustomerService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final ParkingOccupancyQueryPort occupancyQueryPort;
    private final AuditService auditService;
    private final Clock clock;

    public GoCustomerService(JdbcTemplate jdbcTemplate,
                             TenantAuthorizationService tenantAuthorizationService,
                             ParkingOccupancyQueryPort occupancyQueryPort,
                             AuditService auditService,
                             Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.occupancyQueryPort = occupancyQueryPort;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record WalletSummaryDto(
            UUID walletId,
            long mainBalance,
            long bonusBalance,
            boolean oneTapEnabled,
            boolean creditEnabled,
            long creditLimit,
            long creditUsed,
            String creditStatus
    ) {
    }

    public record VehicleItemDto(
            UUID id,
            String plate,
            String vehicleType,
            boolean verified,
            boolean theftLocked
    ) {
    }

    public record CustomerSessionDto(
            UUID id,
            UUID lotId,
            String lotName,
            String plate,
            String vehicleType,
            Instant entryAt,
            Instant paidAt,
            Instant exitAt,
            long totalFee,
            String status,
            String parkingNote
    ) {
    }

    public record WalletTxnDto(
            UUID id,
            Instant createdAt,
            String balanceType,
            String type,
            long delta,
            long balanceAfter
    ) {
    }

    public record ReservationDto(
            UUID id,
            UUID lotId,
            String lotName,
            String plate,
            String vehicleType,
            Instant arrivalAt,
            Instant holdUntil,
            String status
    ) {
    }

    public record GoDashboardResponse(
            UUID userId,
            String smartId,
            String fullName,
            String email,
            String phone,
            WalletSummaryDto wallet,
            List<VehicleItemDto> vehicles,
            List<CustomerSessionDto> sessions,
            List<ReservationDto> reservations,
            List<WalletTxnDto> transactions
    ) {
    }

    public record TopupRequest(long amount, String channel) {
    }

    public record CreateReservationRequest(UUID lotId, UUID vehicleId, Integer arrivalInMinutes) {
    }

    public record AddVehicleRequest(String plate, String vehicleType) {
    }

    public record ToggleTheftLockRequest(boolean theftLocked) {
    }

    @Transactional(readOnly = true)
    public GoDashboardResponse getDashboard() {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        UUID userId = principal.userId();

        Map<String, Object> user = jdbcTemplate.queryForMap(
                "SELECT id, smart_id, full_name, email, phone FROM users WHERE id = ?",
                userId
        );

        List<WalletSummaryDto> wallets = jdbcTemplate.query("""
                SELECT id, main_balance, bonus_balance, one_tap_enabled, credit_enabled, credit_limit, credit_used, credit_status
                FROM wallets WHERE user_id = ?
                """, (rs, rowNum) -> new WalletSummaryDto(
                UUID.fromString(rs.getString("id")),
                rs.getLong("main_balance"),
                rs.getLong("bonus_balance"),
                rs.getBoolean("one_tap_enabled"),
                rs.getBoolean("credit_enabled"),
                rs.getLong("credit_limit"),
                rs.getLong("credit_used"),
                rs.getString("credit_status")
        ), userId);

        WalletSummaryDto wallet = wallets.isEmpty()
                ? new WalletSummaryDto(null, 0, 0, false, false, 0, 0, "INACTIVE")
                : wallets.getFirst();

        List<VehicleItemDto> vehicles = jdbcTemplate.query("""
                SELECT id, plate_normalized, vehicle_type, is_verified, theft_locked
                FROM vehicles WHERE owner_user_id = ? AND deleted_at IS NULL
                ORDER BY created_at ASC
                """, (rs, rowNum) -> new VehicleItemDto(
                UUID.fromString(rs.getString("id")),
                rs.getString("plate_normalized"),
                rs.getString("vehicle_type"),
                rs.getBoolean("is_verified"),
                rs.getBoolean("theft_locked")
        ), userId);

        List<CustomerSessionDto> sessions = jdbcTemplate.query("""
                SELECT ps.id, ps.lot_id, l.name AS lot_name, ps.plate_normalized, ps.vehicle_type,
                       ps.entry_at, ps.paid_at, ps.exit_at, ps.total_fee, ps.status, ps.parking_note
                FROM parking_sessions ps
                JOIN lots l ON l.id = ps.lot_id
                WHERE ps.user_id = ?
                ORDER BY ps.entry_at DESC
                LIMIT 20
                """, (rs, rowNum) -> new CustomerSessionDto(
                UUID.fromString(rs.getString("id")),
                UUID.fromString(rs.getString("lot_id")),
                rs.getString("lot_name"),
                rs.getString("plate_normalized"),
                rs.getString("vehicle_type"),
                toInstant(rs.getTimestamp("entry_at")),
                toInstant(rs.getTimestamp("paid_at")),
                toInstant(rs.getTimestamp("exit_at")),
                rs.getLong("total_fee"),
                rs.getString("status"),
                rs.getString("parking_note")
        ), userId);

        List<ReservationDto> reservations = jdbcTemplate.query("""
                SELECT r.id, r.lot_id, l.name AS lot_name, v.plate_normalized, r.vehicle_type,
                       r.arrival_at, r.hold_until, r.status
                FROM reservations r
                JOIN lots l ON l.id = r.lot_id
                JOIN vehicles v ON v.id = r.vehicle_id
                WHERE r.user_id = ?
                ORDER BY r.created_at DESC
                LIMIT 10
                """, (rs, rowNum) -> new ReservationDto(
                UUID.fromString(rs.getString("id")),
                UUID.fromString(rs.getString("lot_id")),
                rs.getString("lot_name"),
                rs.getString("plate_normalized"),
                rs.getString("vehicle_type"),
                toInstant(rs.getTimestamp("arrival_at")),
                toInstant(rs.getTimestamp("hold_until")),
                rs.getString("status")
        ), userId);

        List<WalletTxnDto> transactions = wallet.walletId() == null ? List.of() : jdbcTemplate.query("""
                SELECT id, created_at, balance_type, type, delta, balance_after
                FROM wallet_transactions
                WHERE wallet_id = ?
                ORDER BY created_at DESC
                LIMIT 20
                """, (rs, rowNum) -> new WalletTxnDto(
                UUID.fromString(rs.getString("id")),
                toInstant(rs.getTimestamp("created_at")),
                rs.getString("balance_type"),
                rs.getString("type"),
                rs.getLong("delta"),
                rs.getLong("balance_after")
        ), wallet.walletId());

        return new GoDashboardResponse(
                userId,
                (String) user.get("smart_id"),
                (String) user.get("full_name"),
                (String) user.get("email"),
                (String) user.get("phone"),
                wallet,
                vehicles,
                sessions,
                reservations,
                transactions
        );
    }

    @Transactional
    public GoDashboardResponse topupWallet(TopupRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        if (request == null || request.amount() < 10_000L || request.amount() > 50_000_000L) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Số tiền nạp ví phải từ 10.000đ đến 50.000.000đ");
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, main_balance FROM wallets WHERE user_id = ? FOR UPDATE",
                principal.userId()
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví SmartPark của tài khoản");
        }
        UUID walletId = (UUID) rows.getFirst().get("id");
        long currentBalance = ((Number) rows.getFirst().get("main_balance")).longValue();
        long newBalance = currentBalance + request.amount();

        jdbcTemplate.update("UPDATE wallets SET main_balance = ? WHERE id = ?", newBalance, walletId);
        jdbcTemplate.update("""
                INSERT INTO wallet_transactions (wallet_id, balance_type, type, delta, balance_after, entry_key, created_at)
                VALUES (?, 'MAIN', 'TOPUP', ?, ?, ?, ?)
                """,
                walletId,
                request.amount(),
                newBalance,
                "topup-" + UUID.randomUUID(),
                Timestamp.from(clock.instant())
        );

        auditService.record(
                principal.userId(),
                null,
                "WALLET_TOPUP_COMPLETED",
                "WALLET",
                walletId,
                Map.of("mainBalance", currentBalance),
                Map.of("mainBalance", newBalance, "channel", request.channel() == null ? "VIETQR" : request.channel()),
                "Nạp tiền vào ví SmartPark +" + request.amount() + "đ"
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse payMySession(UUID sessionId) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        List<Map<String, Object>> sessions = jdbcTemplate.queryForList(
                "SELECT id, lot_id, plate_normalized, total_fee, status FROM parking_sessions WHERE id = ? AND user_id = ? FOR UPDATE",
                sessionId, principal.userId()
        );
        if (sessions.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên gửi xe thuộc tài khoản của bạn");
        }
        Map<String, Object> session = sessions.getFirst();
        String status = (String) session.get("status");
        long fee = ((Number) session.get("total_fee")).longValue();
        UUID lotId = (UUID) session.get("lot_id");
        String plate = (String) session.get("plate_normalized");

        if ("PAID".equals(status) || "COMPLETED".equals(status)) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Phiên gửi xe này đã được thanh toán trước đó");
        }

        List<Map<String, Object>> wallets = jdbcTemplate.queryForList(
                "SELECT id, main_balance FROM wallets WHERE user_id = ? FOR UPDATE",
                principal.userId()
        );
        if (wallets.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví SmartPark");
        }
        UUID walletId = (UUID) wallets.getFirst().get("id");
        long balance = ((Number) wallets.getFirst().get("main_balance")).longValue();
        if (balance < fee) {
            throw new ApiException(ErrorCode.INSUFFICIENT_FUNDS, "Số dư ví chính không đủ để thanh toán " + fee + "đ");
        }

        long nextBalance = balance - fee;
        Instant now = clock.instant();
        jdbcTemplate.update("UPDATE wallets SET main_balance = ? WHERE id = ?", nextBalance, walletId);
        jdbcTemplate.update("""
                INSERT INTO wallet_transactions (wallet_id, balance_type, type, delta, balance_after, entry_key, created_at)
                VALUES (?, 'MAIN', 'PARKING_FEE', ?, ?, ?, ?)
                """,
                walletId,
                -fee,
                nextBalance,
                "pay-session-" + sessionId + "-" + UUID.randomUUID(),
                Timestamp.from(now)
        );
        // PAID !== EXITED: transitions to PAID only; gate exit still required to release capacity
        jdbcTemplate.update(
                "UPDATE parking_sessions SET status = 'PAID', paid_at = ? WHERE id = ?",
                Timestamp.from(now), sessionId
        );

        auditService.record(
                principal.userId(),
                lotId,
                "GO_SESSION_WALLET_PAID",
                "PARKING_SESSION",
                sessionId,
                Map.of("status", status, "mainBalance", balance),
                Map.of("status", "PAID", "mainBalance", nextBalance),
                "Khách tự thanh toán phí gửi xe " + plate + " qua ví SmartPark"
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse createReservation(CreateReservationRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        if (request == null || request.lotId() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng chọn bãi xe cần đặt chỗ");
        }

        Integer cap = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(capacity), 0) FROM lot_capacities WHERE lot_id = ?",
                Integer.class, request.lotId()
        );
        int totalCap = cap == null ? 0 : cap;
        Map<VehicleType, ParkingOccupancyQueryPort.OccupancyCounts> occ = occupancyQueryPort.findOccupancyByLot(request.lotId());
        int present = occ.values().stream().mapToInt(ParkingOccupancyQueryPort.OccupancyCounts::present).sum();
        int held = occ.values().stream().mapToInt(ParkingOccupancyQueryPort.OccupancyCounts::held).sum();
        if (totalCap - present - held <= 0) {
            throw new ApiException(ErrorCode.CAPACITY_FULL, "Bãi xe đã hết suất đặt chỗ khả dụng");
        }

        List<Map<String, Object>> vehicleRows = request.vehicleId() != null
                ? jdbcTemplate.queryForList(
                        "SELECT id, vehicle_type FROM vehicles WHERE id = ? AND owner_user_id = ? AND deleted_at IS NULL",
                        request.vehicleId(), principal.userId())
                : jdbcTemplate.queryForList(
                        "SELECT id, vehicle_type FROM vehicles WHERE owner_user_id = ? AND deleted_at IS NULL ORDER BY created_at ASC LIMIT 1",
                        principal.userId());
        if (vehicleRows.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tài khoản chưa có phương tiện để đặt chỗ");
        }
        UUID vehicleId = (UUID) vehicleRows.getFirst().get("id");
        String vehicleType = (String) vehicleRows.getFirst().get("vehicle_type");

        int offsetMinutes = request.arrivalInMinutes() != null && request.arrivalInMinutes() >= 5 && request.arrivalInMinutes() <= 240
                ? request.arrivalInMinutes()
                : 30;
        Instant now = clock.instant();
        Instant arrivalAt = now.plus(offsetMinutes, ChronoUnit.MINUTES);
        Instant holdUntil = arrivalAt.plus(30, ChronoUnit.MINUTES);

        UUID reservationId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO reservations (id, lot_id, user_id, vehicle_id, arrival_at, hold_until, status, vehicle_type)
                VALUES (?, ?, ?, ?, ?, ?, 'CONFIRMED', ?)
                """,
                reservationId, request.lotId(), principal.userId(), vehicleId,
                Timestamp.from(arrivalAt), Timestamp.from(holdUntil), vehicleType
        );
        jdbcTemplate.update("""
                INSERT INTO capacity_holds (lot_id, vehicle_type, reservation_id, status, expires_at)
                VALUES (?, ?, ?, 'HELD', ?)
                """,
                request.lotId(), vehicleType, reservationId, Timestamp.from(holdUntil)
        );

        auditService.record(
                principal.userId(),
                request.lotId(),
                "RESERVATION_CREATED",
                "RESERVATION",
                reservationId,
                null,
                Map.of("vehicleType", vehicleType, "status", "CONFIRMED"),
                "Đặt chỗ trước theo sức chứa tổng (+1 held)"
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse addVehicle(AddVehicleRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        if (request == null || request.plate() == null || request.plate().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập biển số phương tiện");
        }
        String plate = request.plate().replaceAll("[^A-Za-z0-9]", "").toUpperCase(java.util.Locale.ROOT);
        if (plate.length() < 5 || plate.length() > 20) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Biển số phương tiện phải từ 5 đến 20 ký tự");
        }
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM vehicles WHERE plate_normalized = ?",
                Integer.class, plate
        );
        if (exists != null && exists > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Biển số " + plate + " đã được đăng ký trong hệ thống");
        }
        String vt = request.vehicleType() != null && request.vehicleType().toUpperCase(java.util.Locale.ROOT).contains("CAR")
                ? "CAR"
                : request.vehicleType() != null && request.vehicleType().toUpperCase(java.util.Locale.ROOT).contains("EBIKE")
                ? "EBIKE"
                : "MOTORBIKE";
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO vehicles (id, owner_user_id, plate_normalized, vehicle_type, is_verified, theft_locked) VALUES (?, ?, ?, ?, FALSE, FALSE)",
                id, principal.userId(), plate, vt
        );
        auditService.record(
                principal.userId(),
                null,
                "VEHICLE_REGISTERED",
                "VEHICLE",
                id,
                null,
                Map.of("plate", plate, "vehicleType", vt),
                "Khách hàng đăng ký phương tiện mới " + plate + " (chờ duyệt KYC)"
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse toggleTheftLock(UUID vehicleId, ToggleTheftLockRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT plate_normalized, theft_locked FROM vehicles WHERE id = ? AND owner_user_id = ? AND deleted_at IS NULL",
                vehicleId, principal.userId()
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phương tiện thuộc tài khoản của bạn");
        }
        boolean nextLock = request != null && request.theftLocked();
        jdbcTemplate.update("UPDATE vehicles SET theft_locked = ? WHERE id = ?", nextLock, vehicleId);
        auditService.record(
                principal.userId(),
                null,
                "VEHICLE_THEFT_LOCK_TOGGLED",
                "VEHICLE",
                vehicleId,
                Map.of("theftLocked", rows.getFirst().get("theft_locked")),
                Map.of("theftLocked", nextLock),
                (nextLock ? "Bật khóa chống trộm cho xe " : "Tắt khóa chống trộm cho xe ") + rows.getFirst().get("plate_normalized")
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse removeVehicle(UUID vehicleId) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT plate_normalized FROM vehicles WHERE id = ? AND owner_user_id = ? AND deleted_at IS NULL",
                vehicleId, principal.userId()
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phương tiện thuộc tài khoản của bạn");
        }
        Integer openSessions = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM parking_sessions
                WHERE vehicle_id = ? AND status IN ('ACTIVE', 'AWAITING_PAYMENT', 'PAID', 'EXCEPTION')
                """, Integer.class, vehicleId);
        if (openSessions != null && openSessions > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Xe đang có phiên gửi chưa kết thúc, không thể xóa");
        }
        jdbcTemplate.update("UPDATE vehicles SET deleted_at = ? WHERE id = ?", Timestamp.from(clock.instant()), vehicleId);
        auditService.record(
                principal.userId(),
                null,
                "VEHICLE_REMOVED",
                "VEHICLE",
                vehicleId,
                Map.of("plate", rows.getFirst().get("plate_normalized")),
                Map.of("deleted", true),
                "Khách hàng gỡ phương tiện " + rows.getFirst().get("plate_normalized")
        );
        return getDashboard();
    }

    private Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
