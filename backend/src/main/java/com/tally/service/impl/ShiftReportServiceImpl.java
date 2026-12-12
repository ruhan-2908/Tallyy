package com.tally.service.impl;

import com.tally.domain.PaymentType;
import com.tally.mapper.ShiftReportMapper;
import com.tally.model.*;
import com.tally.payload.dto.ShiftReportDto;
import com.tally.repository.OrderRepository;
import com.tally.repository.BranchRepository;
import com.tally.repository.RefundRepository;
import com.tally.repository.ShiftReportRepository;
import com.tally.repository.UserRepository;
import com.tally.service.ShiftReportService;
import com.tally.service.StoreAccess;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShiftReportServiceImpl implements ShiftReportService {

    private final ShiftReportRepository shiftReportRepository;
    private final UserService userService;
    private final RefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final BranchRepository branchRepository;

    @Override
    @Transactional
    public ShiftReportDto startShift() throws Exception {
        User currentUser = userService.getCurrentUser();
        requireCashier(currentUser);
        LocalDateTime shiftStart = LocalDateTime.now();

        LocalDateTime startOfDay = shiftStart.withHour(0).withMinute(0).withSecond(0);
        LocalDateTime endOfDay = shiftStart.withHour(23).withMinute(59).withSecond(59);
        Optional<ShiftReport> existing = shiftReportRepository.findByCashierAndShiftStartBetween(currentUser,startOfDay, endOfDay);
        if(existing.isPresent())
        {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Shift has already started today.");
        }
        Branch branch = currentUser.getBranch();
        if (branch == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The cashier is not assigned to a branch.");
        }
        ShiftReport shiftReport = ShiftReport.builder()
                .cashier(currentUser)
                .shiftStart(shiftStart)
                .branch(branch)
                .build();
        ShiftReport savedReport = shiftReportRepository.save(shiftReport);
        return ShiftReportMapper.toDTO(savedReport);
    }

    @Override
    @Transactional
    public ShiftReportDto endShift() throws Exception {
        User currentUser = userService.getCurrentUser();
        requireCashier(currentUser);
        ShiftReport shiftReport = shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No active shift was found."));
        shiftReport.setShiftEnd(LocalDateTime.now());
        List<Refund> refunds = refundRepository.findByCashierIdAndCreatedAtBetween(currentUser.getId(),shiftReport.getShiftStart(),shiftReport.getShiftEnd());
        double totalRefunds = refunds.stream().mapToDouble(refund -> refund.getAmount()!=null ?refund.getAmount():0.0).sum();
        List<Order> orders = orderRepository.findByCashierAndCreatedAtBetween(currentUser,shiftReport.getShiftStart(),shiftReport.getShiftEnd());
        double totalSales = orders.stream().mapToDouble(Order::getTotalAmount).sum();

        int totalOrders = orders.size();
        double netSales = totalSales - totalRefunds;
        shiftReport.setTotalRefunds(totalRefunds);
        shiftReport.setTotalSales(totalSales);
        shiftReport.setTotalOrders(totalOrders);
        shiftReport.setNetSale(netSales);
        shiftReport.setRecentOrders(getRecentOrders(orders));
        shiftReport.setTopSellingProducts(getTopSellingProducts(orders));
        shiftReport.setPaymentSummaries(getPaymentSummaries(orders,totalSales));
        shiftReport.setRefunds(refunds);

        ShiftReport savedReport = shiftReportRepository.save(shiftReport);
        return ShiftReportMapper.toDTO(savedReport);
    }

    private List<PaymentSummary> getPaymentSummaries(List<Order> orders, double totalSales) {
        Map<PaymentType,List<Order>> grouped = orders.stream().collect(Collectors.groupingBy(order -> order.getPaymentType()!=null?
                order.getPaymentType():PaymentType.CASH));
        List<PaymentSummary> summaries = new ArrayList<>();
        for(Map.Entry<PaymentType,List<Order>> entry : grouped.entrySet())
        {
            double amount = entry.getValue().stream().mapToDouble(Order::getTotalAmount).sum();
            int transactions = entry.getValue().size();
            double percentage = totalSales == 0 ? 0 : (amount/totalSales) * 100;

            PaymentSummary ps = new PaymentSummary();
            ps.setType(entry.getKey());
            ps.setTotalAmount(amount);
            ps.setTransactionCount(transactions);
            ps.setPercentage(percentage);

            summaries.add(ps);
        }
        return summaries;
    }

    private List<Product> getTopSellingProducts(List<Order> orders) {
        Map<Product,Integer> productSalesMap = new HashMap<>();
        for(Order order : orders)
        {
            for(OrderItem orderItem : order.getItems())
            {
                Product product = orderItem.getProduct();
                productSalesMap.put(product,productSalesMap.getOrDefault(product,0)+orderItem.getQuantity());
            }
        }
        return productSalesMap.entrySet().stream()
                .sorted((a,b) -> b.getValue().compareTo(a.getValue()))
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    private List<Order> getRecentOrders(List<Order> orders) {
        return orders.stream()
                .sorted(Comparator.comparing(Order::getCreatedAt).reversed())
                .limit(5)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftReportDto getShiftReportById(Long id) throws Exception {
        ShiftReport report = shiftReportRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shift report not found.")
        );
        requireBranchAccess(report.getBranch());
        return ShiftReportMapper.toDTO(report);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDto> getAllShiftReports() throws Exception {
        User actor = userService.getCurrentUser();
        return shiftReportRepository.findAll().stream()
                .filter(report -> StoreAccess.canAccessBranch(actor, report.getBranch()))
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDto> getShiftReportsByBranchId(Long branchId) throws Exception {
        Branch branch = branchRepository.findById(branchId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
        );
        requireBranchAccess(branch);
        return shiftReportRepository.findByBranchId(branchId).stream()
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDto> getShiftReportsByCashierId(Long cashierId) throws Exception {
        User cashier = userRepository.findById(cashierId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cashier not found.")
        );
        if (cashier.getBranch() == null || !StoreAccess.canAccessBranch(userService.getCurrentUser(), cashier.getBranch())) {
            throw new AccessDeniedException("You do not have access to this cashier's shift reports.");
        }
        return shiftReportRepository.findByCashierId(cashierId).stream()
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ShiftReportDto getCurrentShiftProgress(Long cashierId) throws Exception {

        User currentUser = userService.getCurrentUser();
        requireCashier(currentUser);

        Optional<ShiftReport> activeShift = shiftReportRepository
                .findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(currentUser);
        if (activeShift.isEmpty()) {
            LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
            LocalDateTime endOfDay = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59);
            ShiftReport closedShift = shiftReportRepository
                    .findByCashierAndShiftStartBetween(currentUser, startOfDay, endOfDay)
                    .filter(report -> report.getShiftEnd() != null)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No shift was found for today."));
            return ShiftReportMapper.toDTO(closedShift);
        }
        ShiftReport shiftReport = activeShift.get();
        LocalDateTime now = LocalDateTime.now();
        List<Order> orders = orderRepository.findByCashierAndCreatedAtBetween(currentUser, shiftReport.getShiftStart(),now);
        List<Refund> refunds = refundRepository.findByCashierIdAndCreatedAtBetween(currentUser.getId(),shiftReport.getShiftStart(),now);
        double totalRefunds = refunds.stream().mapToDouble(refund -> refund.getAmount()!=null ?refund.getAmount():0.0).sum();
        double totalSales = orders.stream().mapToDouble(Order::getTotalAmount).sum();

        int totalOrders = orders.size();
        double netSales = totalSales - totalRefunds;
        shiftReport.setTotalRefunds(totalRefunds);
        shiftReport.setTotalSales(totalSales);
        shiftReport.setTotalOrders(totalOrders);
        shiftReport.setNetSale(netSales);
        shiftReport.setRecentOrders(getRecentOrders(orders));
        shiftReport.setTopSellingProducts(getTopSellingProducts(orders));
        shiftReport.setPaymentSummaries(getPaymentSummaries(orders,totalSales));
        shiftReport.setRefunds(refunds);

        ShiftReport savedReport = shiftReportRepository.save(shiftReport);
        return ShiftReportMapper.toDTO(savedReport);
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftReportDto getShiftByCashierAndDate(Long cashierId
            , LocalDateTime date) throws Exception {
        User cashier = userRepository.findById(cashierId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cashier not found.")
        );
        if (cashier.getBranch() == null || !StoreAccess.canAccessBranch(userService.getCurrentUser(), cashier.getBranch())) {
            throw new AccessDeniedException("You do not have access to this cashier's shift report.");
        }
        LocalDateTime start = date.withHour(0).withMinute(0).withSecond(0);
        LocalDateTime end = date.withHour(23).withMinute(59).withSecond(59);

        ShiftReport shiftReport = shiftReportRepository.findByCashierAndShiftStartBetween(cashier,start,end).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shift report not found for this date.")
        );
        return ShiftReportMapper.toDTO(shiftReport);
    }

    private void requireCashier(User user) {
        if (user.getRole() != com.tally.domain.UserRole.ROLE_BRANCH_CASHIER) {
            throw new AccessDeniedException("Only a branch cashier can manage a shift.");
        }
    }

    private void requireBranchAccess(Branch branch) throws Exception {
        if (!StoreAccess.canAccessBranch(userService.getCurrentUser(), branch)) {
            throw new AccessDeniedException("You do not have access to this branch.");
        }
    }
}
