package com.tally.service.impl;

import com.tally.domain.OrderStatus;
import com.tally.domain.PaymentType;
import com.tally.domain.DiscountType;
import com.tally.domain.UserRole;
import com.tally.mapper.OrderMapper;
import com.tally.model.Branch;
import com.tally.model.Customer;
import com.tally.model.Inventory;
import com.tally.model.Order;
import com.tally.model.OrderItem;
import com.tally.model.Product;
import com.tally.model.Store;
import com.tally.model.User;
import com.tally.payload.dto.OrderDto;
import com.tally.payload.dto.OrderItemDto;
import com.tally.repository.BranchRepository;
import com.tally.repository.CustomerRepository;
import com.tally.repository.InventoryRepository;
import com.tally.repository.OrderRepository;
import com.tally.repository.ProductRepository;
import com.tally.repository.ShiftReportRepository;
import com.tally.service.OrderService;
import com.tally.service.AccessGuard;
import com.tally.service.StoreAccess;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final BigDecimal CASHIER_MAX_DISCOUNT_PERCENT = BigDecimal.TEN;

    private final UserService userService;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final InventoryRepository inventoryRepository;
    private final CustomerRepository customerRepository;
    private final BranchRepository branchRepository;
    private final ShiftReportRepository shiftReportRepository;
    private final AccessGuard accessGuard;

    @Override
    @Transactional
    public OrderDto createOrder(OrderDto orderDto) throws Exception {
        User cashier = userService.getCurrentUser();
        Branch branch = cashier.getBranch();
        if (branch != null) {
            if (orderDto.getBranchId() != null && !Objects.equals(branch.getId(), orderDto.getBranchId())) {
                throw new AccessDeniedException("You can only create sales for your assigned branch.");
            }
        } else {
            if (orderDto.getBranchId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A branch ID is required.");
            }
            branch = branchRepository.findById(orderDto.getBranchId()).orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
            );
        }
        if (!StoreAccess.canAccessBranch(cashier, branch)) {
            throw new AccessDeniedException("You do not have access to this branch or its store is not active.");
        }
        if (cashier.getRole() == UserRole.ROLE_BRANCH_CASHIER
                && shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashier).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Start your shift before making sales or refunds."
            );
        }
        if (orderDto.getPaymentType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A payment type is required.");
        }
        List<OrderItemDto> requestedItems = orderDto.getItems();
        if (requestedItems == null || requestedItems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An order must contain at least one product.");
        }

        Store store = branch.getStore();
        Customer customer = null;
        Long customerId = orderDto.getCustomerId();
        if (customerId == null && orderDto.getCustomer() != null) {
            customerId = orderDto.getCustomer().getId();
        }
        if (customerId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Select a registered customer before placing the order."
            );
        }
        customer = customerRepository.findById(customerId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found.")
        );
        if (store == null || customer.getStore() == null
                || !Objects.equals(store.getId(), customer.getStore().getId())) {
            throw new AccessDeniedException("The selected customer does not belong to this store.");
        }

        String note = orderDto.getNote() == null ? null : orderDto.getNote().trim();
        if (note != null && note.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order notes must be 500 characters or fewer.");
        }
        Order order = Order.builder()
                .branch(branch)
                .cashier(cashier)
                .customer(customer)
                .paymentType(orderDto.getPaymentType())
                .note(note == null || note.isBlank() ? null : note)
                .status(OrderStatus.COMPLETED)
                .build();

        Set<Long> productIds = new HashSet<>();
        List<OrderItem> orderItems = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (OrderItemDto requestedItem : requestedItems) {
            if (requestedItem.getProductId() == null
                    || requestedItem.getQuantity() == null
                    || requestedItem.getQuantity() < 1) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each order item needs a product and a positive quantity.");
            }
            if (!productIds.add(requestedItem.getProductId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An order cannot contain the same product more than once.");
            }
            Product product = productRepository.findById(requestedItem.getProductId()).orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.")
            );
            if (store == null || product.getStore() == null
                    || !Objects.equals(store.getId(), product.getStore().getId())) {
                throw new AccessDeniedException("The selected product does not belong to this branch's store.");
            }
            if (Boolean.FALSE.equals(product.getActive())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.");
            }

            Inventory inventory = inventoryRepository.findByProductAndBranchForUpdate(product.getId(), branch.getId())
                    .orElse(null);
            if (inventory == null || inventory.getQuantity() < requestedItem.getQuantity()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "There is not enough stock for " + product.getName() + ".");
            }

            inventory.setQuantity(inventory.getQuantity() - requestedItem.getQuantity());
            inventoryRepository.save(inventory);

            BigDecimal lineTotal = BigDecimal.valueOf(product.getSellingPrice())
                    .multiply(BigDecimal.valueOf(requestedItem.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal);
            orderItems.add(OrderItem.builder()
                    .product(product)
                    .quantity(requestedItem.getQuantity())
                    .price(lineTotal.doubleValue())
                    .order(order)
                    .build());
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        DiscountType discountType = orderDto.getDiscountType();
        double requestedDiscountValue = orderDto.getDiscountValue() == null ? 0.0 : orderDto.getDiscountValue();
        if (!Double.isFinite(requestedDiscountValue) || requestedDiscountValue < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Discount must be a non-negative number.");
        }
        BigDecimal discountValue = BigDecimal.valueOf(requestedDiscountValue);
        if (requestedDiscountValue > 0 && discountType == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose whether the discount is a percentage or rupees.");
        }
        if (cashier.getRole() == com.tally.domain.UserRole.ROLE_BRANCH_CASHIER
                && discountType == DiscountType.PERCENTAGE
                && discountValue.compareTo(CASHIER_MAX_DISCOUNT_PERCENT) > 0) {
            throw new AccessDeniedException("Cashiers may give discounts up to 10% of the order subtotal.");
        }
        if (cashier.getRole() == com.tally.domain.UserRole.ROLE_BRANCH_CASHIER
                && discountType == DiscountType.RUPEES
                && discountValue.setScale(2, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        .compareTo(subtotal.multiply(CASHIER_MAX_DISCOUNT_PERCENT)) > 0) {
            throw new AccessDeniedException("Cashiers may give discounts up to 10% of the order subtotal.");
        }
        BigDecimal discountAmount = BigDecimal.ZERO;
        if (discountType == DiscountType.PERCENTAGE) {
            if (discountValue.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Percentage discounts cannot exceed 100%.");
            }
            discountAmount = subtotal.multiply(discountValue)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        } else if (discountType == DiscountType.RUPEES) {
            discountAmount = discountValue.setScale(2, RoundingMode.HALF_UP);
            if (discountAmount.compareTo(subtotal) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Discount cannot exceed the order subtotal.");
            }
        } else if (discountValue.signum() > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported discount type.");
        }
        BigDecimal total = subtotal.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);
        order.setSubtotalAmount(subtotal.doubleValue());
        order.setDiscountType(discountType);
        order.setDiscountValue(discountValue.doubleValue());
        order.setDiscountAmount(discountAmount.doubleValue());
        order.setTotalAmount(total.doubleValue());
        order.setItems(orderItems);
        return OrderMapper.toDTO(orderRepository.save(order));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDto getOrderById(Long orderId) throws Exception {
        Order order = orderRepository.findById(orderId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found.")
        );
        accessGuard.requireBranchAccess(userService.getCurrentUser(), order.getBranch());
        return OrderMapper.toDTO(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderDto> getOrdersByBranch(Long branchId,
                                            Long customerId,
                                            Long cashierId,
                                            PaymentType paymentType,
                                            OrderStatus orderStatus) throws Exception {
        Branch branch = getBranch(branchId);
        accessGuard.requireBranchAccess(userService.getCurrentUser(), branch);
        return orderRepository.findByBranchId(branchId).stream()
                .filter(order -> customerId == null || order.getCustomer() != null
                        && order.getCustomer().getId().equals(customerId))
                .filter(order -> cashierId == null || order.getCashier() != null
                        && order.getCashier().getId().equals(cashierId))
                .filter(order -> paymentType == null || order.getPaymentType() == paymentType)
                .filter(order -> orderStatus == null || order.getStatus() == orderStatus)
                .map(OrderMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderDto> getOrderByCashier(Long cashierId) throws Exception {
        User actor = userService.getCurrentUser();
        List<Order> cashierOrders = orderRepository.findByCashierId(cashierId);
        if (!Objects.equals(actor.getId(), cashierId)
                && cashierOrders.stream().anyMatch(order -> !StoreAccess.canAccessBranch(actor, order.getBranch()))) {
            throw new AccessDeniedException("You can only view your own orders.");
        }
        return cashierOrders.stream()
                .filter(order -> StoreAccess.canAccessBranch(actor, order.getBranch()))
                .map(OrderMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderDto> getTodayOrdersByBranch(Long branchId) throws Exception {
        Branch branch = getBranch(branchId);
        accessGuard.requireBranchAccess(userService.getCurrentUser(), branch);
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        return orderRepository.findByBranchIdAndCreatedAtBetween(branchId, start, end)
                .stream().map(OrderMapper::toDTO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderDto> getOrdersByCustomerId(Long customerId) throws Exception {
        User actor = userService.getCurrentUser();
        return orderRepository.findByCustomerId(customerId).stream()
                .filter(order -> StoreAccess.canAccessBranch(actor, order.getBranch()))
                .map(OrderMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderDto> getTop5RecentOrdersByBranchId(Long branchId) throws Exception {
        Branch branch = getBranch(branchId);
        accessGuard.requireBranchAccess(userService.getCurrentUser(), branch);
        return orderRepository.findTop5ByBranchIdOrderByCreatedAtDesc(branchId)
                .stream().map(OrderMapper::toDTO).toList();
    }

    private Branch getBranch(Long branchId) {
        return branchRepository.findById(branchId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
        );
    }

}
