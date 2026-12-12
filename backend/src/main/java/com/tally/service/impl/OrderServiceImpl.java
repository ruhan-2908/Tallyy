package com.tally.service.impl;

import com.tally.domain.OrderStatus;
import com.tally.domain.PaymentType;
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
import com.tally.service.OrderService;
import com.tally.service.StoreAccess;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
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

    private final UserService userService;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final InventoryRepository inventoryRepository;
    private final CustomerRepository customerRepository;
    private final BranchRepository branchRepository;

    @Override
    @Transactional
    public OrderDto createOrder(OrderDto orderDto) throws Exception {
        User cashier = userService.getCurrentUser();
        Branch branch = cashier.getBranch();
        if (branch == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The cashier is not assigned to a branch.");
        }
        if (orderDto.getPaymentType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A payment type is required.");
        }
        List<OrderItemDto> requestedItems = orderDto.getItems();
        if (requestedItems == null || requestedItems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An order must contain at least one product.");
        }

        Customer customer = null;
        Long customerId = orderDto.getCustomerId();
        if (customerId == null && orderDto.getCustomer() != null) {
            customerId = orderDto.getCustomer().getId();
        }
        if (customerId != null) {
            customer = customerRepository.findById(customerId).orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found.")
            );
        }

        Order order = Order.builder()
                .branch(branch)
                .cashier(cashier)
                .customer(customer)
                .paymentType(orderDto.getPaymentType())
                .status(OrderStatus.COMPLETED)
                .build();

        Set<Long> productIds = new HashSet<>();
        List<OrderItem> orderItems = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        Store store = branch.getStore();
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

            Inventory inventory = inventoryRepository.findByProductIdAndBranchId(product.getId(), branch.getId());
            if (inventory == null || inventory.getQuantity() < requestedItem.getQuantity()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "There is not enough stock for " + product.getName() + ".");
            }

            inventory.setQuantity(inventory.getQuantity() - requestedItem.getQuantity());
            inventoryRepository.save(inventory);

            BigDecimal lineTotal = BigDecimal.valueOf(product.getSellingPrice())
                    .multiply(BigDecimal.valueOf(requestedItem.getQuantity()));
            total = total.add(lineTotal);
            orderItems.add(OrderItem.builder()
                    .product(product)
                    .quantity(requestedItem.getQuantity())
                    .price(lineTotal.doubleValue())
                    .order(order)
                    .build());
        }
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
        requireBranchAccess(order.getBranch());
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
        requireBranchAccess(branch);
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
    @Transactional
    public void deleteOrder(Long id) throws Exception {
        Order order = orderRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found.")
        );
        requireBranchAccess(order.getBranch());
        User actor = userService.getCurrentUser();
        if (!StoreAccess.canManageStore(actor, order.getBranch().getStore())) {
            throw new AccessDeniedException("Only a store administrator can delete an order.");
        }
        orderRepository.delete(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderDto> getTodayOrdersByBranch(Long branchId) throws Exception {
        Branch branch = getBranch(branchId);
        requireBranchAccess(branch);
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
        requireBranchAccess(branch);
        return orderRepository.findTop5ByBranchIdOrderByCreatedAtDesc(branchId)
                .stream().map(OrderMapper::toDTO).toList();
    }

    private Branch getBranch(Long branchId) {
        return branchRepository.findById(branchId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
        );
    }

    private void requireBranchAccess(Branch branch) throws Exception {
        if (!StoreAccess.canAccessBranch(userService.getCurrentUser(), branch)) {
            throw new AccessDeniedException("You do not have access to this branch.");
        }
    }
}
