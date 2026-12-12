package com.tally.payload.dto;



import com.tally.domain.PaymentType;

import lombok.*;

import java.time.LocalDateTime;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundDto {

    private Long id;

    private OrderDto orderDto;
    private Long orderId;

    private Long productId;

    private Integer quantity;

    private Boolean returnToStock;

    private String reason;

    private Double amount;


//    private ShiftReport shiftReport;
    private Long shiftReportId;


    private String cashierName;

    private BranchDto branchDto;
    private Long branchId;

    private LocalDateTime createdAt;

    private PaymentType paymentType;
}

