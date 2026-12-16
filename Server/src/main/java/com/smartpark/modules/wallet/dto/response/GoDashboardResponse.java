package com.smartpark.modules.wallet.dto.response;

import java.util.List;
import java.util.UUID;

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
