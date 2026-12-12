package com.tally.mapper;

import com.tally.model.Order;
import com.tally.payload.dto.OrderDto;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class OrderMapper {
    public static OrderDto toDTO(Order order)
    {
        return OrderDto.builder()
                .id(order.getId())
                .totalAmount(order.getTotalAmount())
                .subtotalAmount(order.getSubtotalAmount() == null ? order.getTotalAmount() : order.getSubtotalAmount())
                .discountType(order.getDiscountType())
                .discountValue(order.getDiscountValue() == null ? 0.0 : order.getDiscountValue())
                .discountAmount(order.getDiscountAmount() == null ? 0.0 : order.getDiscountAmount())
                .note(order.getNote())
                .createdAt(order.getCreatedAt())
                .branchId(order.getBranch() == null ? null : order.getBranch().getId())
                .cashier(UserMapper.toDTO(order.getCashier()))
                .customer(CustomerMapper.toDTO(order.getCustomer()))
                .paymentType(order.getPaymentType())
                .status(order.getStatus())
                .items(order.getItems() == null ? List.of()
                        : new ArrayList<>(order.getItems().stream().map(OrderItemMapper::toDTO).collect(Collectors.toList())))
                .build();
    }
}
