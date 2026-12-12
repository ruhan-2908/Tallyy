package com.tally.mapper;

import com.tally.model.Refund;
import com.tally.payload.dto.RefundDto;

public class RefundMapper {
    public static RefundDto toDTO(Refund refund)
    {
        return RefundDto.builder()
                .id(refund.getId())
                .orderId(refund.getOrder() == null ? null : refund.getOrder().getId())
                .productId(refund.getProduct() == null ? null : refund.getProduct().getId())
                .quantity(refund.getQuantity())
                .returnToStock(refund.getReturnToStock())
                .reason(refund.getReason())
                .amount(refund.getAmount())
                .cashierName(refund.getCashier() == null ? null : refund.getCashier().getFullName())
                .branchId(refund.getBranch() == null ? null : refund.getBranch().getId())
                .shiftReportId(refund.getShiftReport()!=null ? refund.getShiftReport().getId():null)
                .createdAt(refund.getCreatedAt())
                .paymentType(refund.getPaymentType())
                .build();
    }
}
