package com.smartpark.modules.wallet.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.VehicleType;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.common.security.TokenHasher;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.parking.application.ParkingOccupancyQueryPort;
import com.smartpark.modules.wallet.dto.request.AddVehicleRequest;
import com.smartpark.modules.wallet.dto.request.CreateReservationRequest;
import com.smartpark.modules.wallet.dto.request.ToggleAutoPayRequest;
import com.smartpark.modules.wallet.dto.request.ToggleTheftLockRequest;
import com.smartpark.modules.wallet.dto.request.TopupWalletRequest;
import com.smartpark.modules.wallet.dto.request.UpdateParkingNoteRequest;
import com.smartpark.modules.wallet.dto.response.CustomerSessionDto;
import com.smartpark.modules.wallet.dto.response.GoDashboardResponse;
import com.smartpark.modules.wallet.dto.response.ReservationDto;
import com.smartpark.modules.wallet.dto.response.SmartPassQrResponse;
import com.smartpark.modules.wallet.dto.response.VehicleItemDto;
import com.smartpark.modules.wallet.dto.response.WalletSummaryDto;
import com.smartpark.modules.wallet.dto.response.WalletTxnDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Live SmartPark Go customer wallet, session payment, SmartPass QR, and capacity-hold reservation service
 * (SRS BE-05, BE-06, BE-08, FR-M1-08, FR-M3-04).
 */
@Service
public class GoCustomerService {

    private static final SecureRandom QR_RANDOM = new SecureRandom();
    private static final int SMARTPASS_QR_TTL_SECONDS = 60;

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
    public GoDashboardResponse topupWallet(TopupWalletRequest request, String idempotencyKey) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        if (request == null || request.amount() < 10_000L || request.amount() > 50_000_000L) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Số tiền nạp ví phải từ 10.000đ đến 50.000.000đ");
        }

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, main_balance, bonus_balance FROM wallets WHERE user_id = ? FOR UPDATE",
                principal.userId()
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví SmartPark của tài khoản");
        }

        UUID walletId = (UUID) rows.getFirst().get("id");
        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);
        String mainEntryKey = normalizedKey != null
                ? "go-topup-" + principal.userId() + "-" + normalizedKey
                : "topup-" + UUID.randomUUID();
        if (normalizedKey != null && entryKeyExists(mainEntryKey)) {
            return getDashboard();
        }

        long currentBalance = ((Number) rows.getFirst().get("main_balance")).longValue();
        long currentBonus = ((Number) rows.getFirst().get("bonus_balance")).longValue();
        long bonusAmount = resolveTopupBonus(request.amount());
        long newBalance = currentBalance + request.amount();
        long newBonus = currentBonus + bonusAmount;
        Instant now = clock.instant();

        jdbcTemplate.update(
                "UPDATE wallets SET main_balance = ?, bonus_balance = ? WHERE id = ?",
                newBalance, newBonus, walletId
        );
        jdbcTemplate.update("""
                INSERT INTO wallet_transactions (wallet_id, balance_type, type, delta, balance_after, entry_key, created_at)
                VALUES (?, 'MAIN', 'TOPUP', ?, ?, ?, ?)
                """,
                walletId,
                request.amount(),
                newBalance,
                mainEntryKey,
                Timestamp.from(now)
        );
        if (bonusAmount > 0) {
            String bonusEntryKey = normalizedKey != null
                    ? "go-topup-bonus-" + principal.userId() + "-" + normalizedKey
                    : "topup-bonus-" + UUID.randomUUID();
            jdbcTemplate.update("""
                    INSERT INTO wallet_transactions (wallet_id, balance_type, type, delta, balance_after, entry_key, created_at)
                    VALUES (?, 'BONUS', 'TOPUP_BONUS', ?, ?, ?, ?)
                    """,
                    walletId,
                    bonusAmount,
                    newBonus,
                    bonusEntryKey,
                    Timestamp.from(now)
            );
        }

        auditService.record(
                principal.userId(),
                null,
                "WALLET_TOPUP_COMPLETED",
                "WALLET",
                walletId,
                Map.of("mainBalance", currentBalance, "bonusBalance", currentBonus),
                Map.of(
                        "mainBalance", newBalance,
                        "bonusBalance", newBonus,
                        "bonusAwarded", bonusAmount,
                        "channel", request.channel() == null || request.channel().isBlank() ? "VIETQR" : request.channel().trim()
                ),
                "Nạp tiền vào ví SmartPark +" + request.amount() + "đ"
                        + (bonusAmount > 0 ? " (thưởng +" + bonusAmount + "đ)" : "")
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse toggleAutoPay(ToggleAutoPayRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, one_tap_enabled FROM wallets WHERE user_id = ? FOR UPDATE",
                principal.userId()
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví SmartPark của tài khoản");
        }
        UUID walletId = (UUID) rows.getFirst().get("id");
        boolean previous = Boolean.TRUE.equals(rows.getFirst().get("one_tap_enabled"));
        boolean next = request != null && request.enabled();

        jdbcTemplate.update("UPDATE wallets SET one_tap_enabled = ? WHERE id = ?", next, walletId);
        auditService.record(
                principal.userId(),
                null,
                "WALLET_AUTOPAY_UPDATED",
                "WALLET",
                walletId,
                Map.of("oneTapEnabled", previous),
                Map.of("oneTapEnabled", next),
                next ? "Bật tự động trừ ví khi ra cổng (Auto-Pay)" : "Tắt tự động trừ ví khi ra cổng (Auto-Pay)"
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse payMySession(UUID sessionId, String idempotencyKey) {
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

        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);
        String payEntryKey = normalizedKey != null
                ? "go-pay-" + sessionId + "-" + normalizedKey
                : "pay-session-" + sessionId + "-" + UUID.randomUUID();
        if (normalizedKey != null && entryKeyExists(payEntryKey)) {
            return getDashboard();
        }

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
                payEntryKey,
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
    public GoDashboardResponse updateParkingNote(UUID sessionId, UpdateParkingNoteRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        List<Map<String, Object>> sessions = jdbcTemplate.queryForList(
                "SELECT id, lot_id, parking_note FROM parking_sessions WHERE id = ? AND user_id = ? FOR UPDATE",
                sessionId, principal.userId()
        );
        if (sessions.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên gửi xe thuộc tài khoản của bạn");
        }
        String note = request == null || request.note() == null ? "" : request.note().trim();
        if (note.length() > 200) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Ghi chú vị trí đỗ tối đa 200 ký tự");
        }
        jdbcTemplate.update("UPDATE parking_sessions SET parking_note = ? WHERE id = ?", note.isEmpty() ? null : note, sessionId);
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse createReservation(CreateReservationRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        if (request == null || request.lotId() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng chọn bãi xe cần đặt chỗ");
        }

        List<Map<String, Object>> lotRows = jdbcTemplate.queryForList(
                "SELECT id, status FROM lots WHERE id = ?",
                request.lotId()
        );
        if (lotRows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe đã chọn");
        }
        if (!"ACTIVE".equals(lotRows.getFirst().get("status"))) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Bãi xe hiện không hoạt động để nhận đặt chỗ");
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
        String vehicleTypeStr = (String) vehicleRows.getFirst().get("vehicle_type");
        VehicleType vehicleType = VehicleType.valueOf(vehicleTypeStr);

        Integer existingConfirmed = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM reservations
                WHERE vehicle_id = ? AND status = 'CONFIRMED' AND hold_until > ?
                """, Integer.class, vehicleId, Timestamp.from(clock.instant()));
        if (existingConfirmed != null && existingConfirmed > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Phương tiện này đã có một suất đặt chỗ đang hiệu lực");
        }

        List<Map<String, Object>> capRows = jdbcTemplate.queryForList(
                "SELECT capacity FROM lot_capacities WHERE lot_id = ? AND vehicle_type = ? FOR UPDATE",
                request.lotId(), vehicleTypeStr
        );
        int typeCap = capRows.isEmpty() ? 0 : ((Number) capRows.getFirst().get("capacity")).intValue();
        Map<VehicleType, ParkingOccupancyQueryPort.OccupancyCounts> occ = occupancyQueryPort.findOccupancyByLot(request.lotId());
        ParkingOccupancyQueryPort.OccupancyCounts typeOcc = occ.getOrDefault(
                vehicleType,
                new ParkingOccupancyQueryPort.OccupancyCounts(0, 0)
        );
        if (typeCap - typeOcc.present() - typeOcc.held() <= 0) {
            throw new ApiException(ErrorCode.CAPACITY_FULL, "Bãi xe đã hết suất đặt chỗ khả dụng cho loại phương tiện này");
        }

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
                Timestamp.from(arrivalAt), Timestamp.from(holdUntil), vehicleTypeStr
        );
        jdbcTemplate.update("""
                INSERT INTO capacity_holds (lot_id, vehicle_type, reservation_id, status, expires_at)
                VALUES (?, ?, ?, 'HELD', ?)
                """,
                request.lotId(), vehicleTypeStr, reservationId, Timestamp.from(holdUntil)
        );

        auditService.record(
                principal.userId(),
                request.lotId(),
                "RESERVATION_CREATED",
                "RESERVATION",
                reservationId,
                null,
                Map.of("vehicleType", vehicleTypeStr, "status", "CONFIRMED"),
                "Đặt chỗ trước theo sức chứa tổng (+1 held)"
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse cancelReservation(UUID reservationId) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, lot_id, status FROM reservations WHERE id = ? AND user_id = ? FOR UPDATE",
                reservationId, principal.userId()
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy đặt chỗ thuộc tài khoản của bạn");
        }
        String status = (String) rows.getFirst().get("status");
        UUID lotId = (UUID) rows.getFirst().get("lot_id");
        if (!"CONFIRMED".equals(status) && !"PENDING".equals(status)) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Chỉ có thể hủy đặt chỗ đang ở trạng thái chờ/đã xác nhận");
        }

        jdbcTemplate.update(
                "UPDATE reservations SET status = 'CANCELLED', cancel_reason = ? WHERE id = ?",
                "Khách hàng hủy đặt chỗ trên SmartPark Go", reservationId
        );
        jdbcTemplate.update(
                "UPDATE capacity_holds SET status = 'RELEASED' WHERE reservation_id = ? AND status = 'HELD'",
                reservationId
        );
        auditService.record(
                principal.userId(),
                lotId,
                "RESERVATION_CANCELLED",
                "RESERVATION",
                reservationId,
                Map.of("status", status),
                Map.of("status", "CANCELLED"),
                "Khách hàng hủy đặt chỗ và giải phóng suất giữ (-1 held)"
        );
        return getDashboard();
    }

    @Transactional
    public GoDashboardResponse addVehicle(AddVehicleRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        if (request == null || request.plate() == null || request.plate().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập biển số phương tiện");
        }
        String plate = request.plate().replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (plate.length() < 5 || plate.length() > 20) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Biển số phương tiện phải từ 5 đến 20 ký tự");
        }
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM vehicles WHERE plate_normalized = ? AND deleted_at IS NULL",
                Integer.class, plate
        );
        if (exists != null && exists > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Biển số " + plate + " đã được đăng ký trong hệ thống");
        }
        String vt = request.vehicleType() != null && request.vehicleType().toUpperCase(Locale.ROOT).contains("CAR")
                ? "CAR"
                : request.vehicleType() != null && request.vehicleType().toUpperCase(Locale.ROOT).contains("EBIKE")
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

    @Transactional
    public SmartPassQrResponse issueSmartPassQr() {
        SmartParkPrincipal principal = tenantAuthorizationService.requireGoUser();
        Instant now = clock.instant();
        Instant expiresAt = now.plusSeconds(SMARTPASS_QR_TTL_SECONDS);
        String rawToken = "SP-QR-" + (10000000 + QR_RANDOM.nextInt(90000000));
        String tokenHash = TokenHasher.sha256Hex(rawToken);

        jdbcTemplate.update("""
                INSERT INTO smartpass_qr_tokens (user_id, token_hash, expires_at)
                VALUES (?, ?, ?)
                """, principal.userId(), tokenHash, Timestamp.from(expiresAt));

        return new SmartPassQrResponse(
                rawToken,
                principal.smartId(),
                now,
                expiresAt,
                SMARTPASS_QR_TTL_SECONDS
        );
    }

    private long resolveTopupBonus(long amount) {
        if (amount >= 500_000L) return 15_000L;
        if (amount >= 200_000L) return 5_000L;
        if (amount >= 100_000L) return 2_000L;
        return 0L;
    }

    private String normalizeIdempotencyKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String cleaned = key.trim().replaceAll("[^A-Za-z0-9._:-]", "");
        if (cleaned.isEmpty()) {
            return null;
        }
        return cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
    }

    private boolean entryKeyExists(String entryKey) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wallet_transactions WHERE entry_key = ?",
                Integer.class, entryKey
        );
        return count != null && count > 0;
    }

    private Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
