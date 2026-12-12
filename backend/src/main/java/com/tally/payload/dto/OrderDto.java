package com.tally.payload.dto;


import com.tally.domain.PaymentType;
import com.tally.domain.OrderStatus;
import com.tally.domain.DiscountType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDto {
    private Long id;

    private Double totalAmount;

    private Double subtotalAmount;

    private DiscountType discountType;

    private Double discountValue;

    private Double discountAmount;

    private String note;

    private LocalDateTime createdAt;

    private Long branchId;

    private BranchDto branch;


    private UserDto cashier;

//    private PaymentType paymentType;
    private Long customerId;

    private CustomerDto customer;

    private PaymentType paymentType;

    private OrderStatus status;

    private List<OrderItemDto> items;

}
