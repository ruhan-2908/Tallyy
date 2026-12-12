package com.tally.mapper;

import com.tally.model.Order;
import com.tally.payload.dto.OrderDto;

import java.util.List;
import java.util.stream.Collectors;

public class OrderMapper {
    public static OrderDto toDTO(Order order)
    {
        return OrderDto.builder()
                .id(order.getId())
                .totalAmount(order.getTotalAmount())
                .createdAt(order.getCreatedAt())
                .branchId(order.getBranch() == null ? null : order.getBranch().getId())
                .cashier(UserMapper.toDTO(order.getCashier()))
                .customer(CustomerMapper.toDTO(order.getCustomer()))
                .paymentType(order.getPaymentType())
                .status(order.getStatus())
                .items(order.getItems() == null ? List.of()
                        : order.getItems().stream().map(OrderItemMapper::toDTO).collect(Collectors.toList()))
                .build();
    }
}
