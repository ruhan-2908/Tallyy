package com.tally.service.impl;

import com.tally.domain.OrderStatus;
import com.tally.domain.UserRole;
import com.tally.mapper.RefundMapper;
import com.tally.model.Branch;
import com.tally.model.Inventory;
import com.tally.model.Order;
import com.tally.model.OrderItem;
import com.tally.model.Refund;
import com.tally.model.User;
import com.tally.payload.dto.RefundDto;
import com.tally.repository.InventoryRepository;
import com.tally.repository.OrderRepository;
import com.tally.repository.RefundRepository;
import com.tally.repository.ShiftReportRepository;
import com.tally.service.RefundService;
import com.tally.service.AccessGuard;
import com.tally.service.StoreAccess;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class RefundServiceImpl implements RefundService {

    private final UserService userService;
    private final OrderRepository orderRepository;
    private final RefundRepository refundRepository;
    private final InventoryRepository inventoryRepository;
    private final ShiftReportRepository shiftReportRepository;
    private final AccessGuard accessGuard;

    @Override
    @Transactional
    public RefundDto createRefund(RefundDto refundDto) throws Exception {
        User cashier = userService.getCurrentUser();
        if (cashier.getRole() == UserRole.ROLE_BRANCH_CASHIER
                && shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashier).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Start your shift before making sales or refunds."
            );
        }
        if (refundDto.getOrderId() == null || refundDto.getProductId() == null
                || refundDto.getQuantity() == null || refundDto.getQuantity() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An order, product, and positive refund quantity are required.");
        }

        Order order = orderRepository.findByIdForUpdate(refundDto.getOrderId()).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found.")
        );
        Branch branch = order.getBranch();
        accessGuard.requireBranchAccess(cashier, branch);
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only completed orders can be refunded.");
        }

        OrderItem orderItem = order.getItems().stream()
                .filter(item -> item.getProduct() != null
                        && Objects.equals(item.getProduct().getId(), refundDto.getProductId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "The selected product is not part of this order."
                ));

        List<Refund> orderRefunds = refundRepository.findByOrderId(order.getId());
        if (orderRefunds.stream().anyMatch(refund -> refund.getProduct() == null || refund.getQuantity() == null)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This order has an older refund record without item quantities; review it before issuing another refund."
            );
        }

        int refundedQuantity = orderRefunds.stream()
                .filter(refund -> refund.getProduct() != null
                        && Objects.equals(refund.getProduct().getId(), refundDto.getProductId()))
                .mapToInt(Refund::getQuantity)
                .sum();
        int refundableQuantity = orderItem.getQuantity() - refundedQuantity;
        if (refundDto.getQuantity() > refundableQuantity) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Refund quantity exceeds the quantity remaining on this order."
            );
        }

        BigDecimal subtotal = BigDecimal.valueOf(
                order.getSubtotalAmount() == null ? order.getTotalAmount() : order.getSubtotalAmount()
        );
        BigDecimal totalAmount = BigDecimal.valueOf(order.getTotalAmount());
        if (subtotal.signum() <= 0 || orderItem.getPrice() == null || orderItem.getQuantity() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order cannot be refunded because its item totals are invalid.");
        }
        BigDecimal itemSubtotal = BigDecimal.valueOf(orderItem.getPrice());
        BigDecimal grossRefund = itemSubtotal
                .multiply(BigDecimal.valueOf(refundDto.getQuantity()))
                .divide(BigDecimal.valueOf(orderItem.getQuantity()), 2, RoundingMode.HALF_UP);
        BigDecimal refundAmount = grossRefund
                .multiply(totalAmount)
                .divide(subtotal, 2, RoundingMode.HALF_UP);
        BigDecimal alreadyRefunded = orderRefunds.stream()
                .map(Refund::getAmount)
                .filter(Objects::nonNull)
                .map(BigDecimal::valueOf)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remainingOrderAmount = totalAmount.subtract(alreadyRefunded);
        int totalOrderQuantity = order.getItems().stream()
                .mapToInt(item -> item.getQuantity() == null ? 0 : item.getQuantity())
                .sum();
        int alreadyRefundedQuantity = orderRefunds.stream()
                .mapToInt(refund -> refund.getQuantity() == null ? 0 : refund.getQuantity())
                .sum();
        boolean refundCompletesOrder = alreadyRefundedQuantity + refundDto.getQuantity() >= totalOrderQuantity;
        if (refundCompletesOrder) {
            refundAmount = remainingOrderAmount;
        } else if (refundAmount.compareTo(remainingOrderAmount) > 0) {
            refundAmount = remainingOrderAmount;
        }
        if (refundAmount.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No refundable amount remains on this order.");
        }

        boolean returnToStock = Boolean.TRUE.equals(refundDto.getReturnToStock());
        if (returnToStock) {
            Inventory inventory = inventoryRepository.findByProductAndBranchForUpdate(
                    refundDto.getProductId(), branch.getId()
            ).orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.CONFLICT, "Inventory for the returned product was not found at this branch."
            ));
            inventory.setQuantity(inventory.getQuantity() + refundDto.getQuantity());
            inventoryRepository.save(inventory);
        }

        Refund refund = Refund.builder()
                .order(order)
                .product(orderItem.getProduct())
                .quantity(refundDto.getQuantity())
                .returnToStock(returnToStock)
                .cashier(cashier)
                .branch(branch)
                .reason(refundDto.getReason())
                .amount(refundAmount.doubleValue())
                .paymentType(order.getPaymentType())
                .createdAt(LocalDateTime.now())
                .build();
        return RefundMapper.toDTO(refundRepository.save(refund));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundDto> getRefundsByOrder(Long orderId) throws Exception {
        Order order = orderRepository.findById(orderId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found.")
        );
        accessGuard.requireBranchAccess(userService.getCurrentUser(), order.getBranch());
        return refundRepository.findByOrderId(orderId).stream()
                .map(RefundMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundDto> getAllRefunds() throws Exception {
        User actor = userService.getCurrentUser();
        return refundRepository.findAll().stream()
                .filter(refund -> StoreAccess.canAccessBranch(actor, refund.getBranch()))
                .map(RefundMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundDto> getRefundByCashier(Long cashierId) throws Exception {
        User actor = userService.getCurrentUser();
        return refundRepository.findByCashierId(cashierId).stream()
                .filter(refund -> StoreAccess.canAccessBranch(actor, refund.getBranch()))
                .map(RefundMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundDto> getRefundByShiftReport(Long shiftReportId) throws Exception {
        User actor = userService.getCurrentUser();
        return refundRepository.findByShiftReportId(shiftReportId).stream()
                .filter(refund -> StoreAccess.canAccessBranch(actor, refund.getBranch()))
                .map(RefundMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundDto> getRefundByCashierAndDateRange(
            Long cashierId,
            LocalDateTime startDate,
            LocalDateTime endDate
    ) throws Exception {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid refund date range.");
        }
        User actor = userService.getCurrentUser();
        return refundRepository.findByCashierIdAndCreatedAtBetween(cashierId, startDate, endDate).stream()
                .filter(refund -> StoreAccess.canAccessBranch(actor, refund.getBranch()))
                .map(RefundMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundDto> getRefundByBranch(Long branchId) throws Exception {
        User actor = userService.getCurrentUser();
        return refundRepository.findByBranchId(branchId).stream()
                .filter(refund -> StoreAccess.canAccessBranch(actor, refund.getBranch()))
                .map(RefundMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RefundDto getRefundById(Long refundId) throws Exception {
        Refund refund = refundRepository.findById(refundId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Refund not found.")
        );
        accessGuard.requireBranchAccess(userService.getCurrentUser(), refund.getBranch());
        return RefundMapper.toDTO(refund);
    }
}
