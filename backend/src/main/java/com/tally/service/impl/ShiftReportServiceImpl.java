package com.tally.service.impl;

import com.tally.domain.PaymentType;
import com.tally.domain.UserRole;
import com.tally.mapper.ShiftReportMapper;
import com.tally.model.*;
import com.tally.payload.dto.ShiftReportDto;
import com.tally.repository.OrderRepository;
import com.tally.repository.BranchRepository;
import com.tally.repository.RefundRepository;
import com.tally.repository.ShiftReportRepository;
import com.tally.repository.UserRepository;
import com.tally.service.ShiftReportService;
import com.tally.service.AccessGuard;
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
    private final AccessGuard accessGuard;

    @Override
    @Transactional
    public ShiftReportDto startShift() throws Exception {
        User currentUser = userService.getCurrentUser();
        requireCashier(currentUser);
        Branch branch = currentUser.getBranch();
        if (branch == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The cashier is not assigned to a branch.");
        }
        accessGuard.requireBranchAccess(currentUser, branch);
        LocalDateTime shiftStart = LocalDateTime.now();

        LocalDateTime startOfDay = shiftStart.withHour(0).withMinute(0).withSecond(0);
        LocalDateTime endOfDay = shiftStart.withHour(23).withMinute(59).withSecond(59);
        Optional<ShiftReport> existing = shiftReportRepository.findByCashierAndShiftStartBetween(currentUser,startOfDay, endOfDay);
        if(existing.isPresent())
        {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Shift has already started today.");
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
        populateReport(shiftReport);
        shiftReport.getRefunds().forEach(refund -> refund.setShiftReport(shiftReport));
        refundRepository.saveAll(shiftReport.getRefunds());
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
                .limit(5)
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
        requireShiftReportAccess(userService.getCurrentUser(), report);
        populateReport(report);
        return ShiftReportMapper.toDTO(report);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDto> getAllShiftReports() throws Exception {
        User actor = userService.getCurrentUser();
        return shiftReportRepository.findAll().stream()
                .filter(report -> canReadShiftReport(actor, report))
                .map(this::populateReport)
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDto> getShiftReportsByBranchId(Long branchId) throws Exception {
        Branch branch = branchRepository.findById(branchId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
        );
        User actor = userService.getCurrentUser();
        accessGuard.requireBranchAccess(actor, branch);
        return shiftReportRepository.findByBranchId(branchId).stream()
                .filter(report -> canReadShiftReport(actor, report))
                .map(this::populateReport)
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDto> getShiftReportsByCashierId(Long cashierId) throws Exception {
        User cashier = userRepository.findById(cashierId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cashier not found.")
        );
        User actor = userService.getCurrentUser();
        requireCashierOwnReport(actor, cashierId);
        if (cashier.getBranch() == null) {
            throw new AccessDeniedException("You do not have access to this cashier's shift reports.");
        }
        accessGuard.requireBranchAccess(actor, cashier.getBranch());
        return shiftReportRepository.findByCashierId(cashierId).stream()
                .map(this::populateReport)
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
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
            populateReport(closedShift);
            return ShiftReportMapper.toDTO(closedShift);
        }
        ShiftReport shiftReport = activeShift.get();
        populateReport(shiftReport);
        return ShiftReportMapper.toDTO(shiftReport);
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftReportDto getShiftByCashierAndDate(Long cashierId
            , LocalDateTime date) throws Exception {
        User cashier = userRepository.findById(cashierId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cashier not found.")
        );
        User actor = userService.getCurrentUser();
        requireCashierOwnReport(actor, cashierId);
        if (cashier.getBranch() == null) {
            throw new AccessDeniedException("You do not have access to this cashier's shift report.");
        }
        accessGuard.requireBranchAccess(actor, cashier.getBranch());
        LocalDateTime start = date.withHour(0).withMinute(0).withSecond(0);
        LocalDateTime end = date.withHour(23).withMinute(59).withSecond(59);

        ShiftReport shiftReport = shiftReportRepository.findByCashierAndShiftStartBetween(cashier,start,end).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shift report not found for this date.")
        );
        populateReport(shiftReport);
        return ShiftReportMapper.toDTO(shiftReport);
    }

    private ShiftReport populateReport(ShiftReport report) {
        LocalDateTime windowEnd = report.getShiftEnd() == null ? LocalDateTime.now() : report.getShiftEnd();
        List<Order> orders = orderRepository.findByCashierAndCreatedAtBetween(
                report.getCashier(), report.getShiftStart(), windowEnd);
        List<Refund> refunds = refundRepository.findByCashierIdAndCreatedAtBetween(
                report.getCashier().getId(), report.getShiftStart(), windowEnd);
        double totalSales = orders.stream().mapToDouble(order -> order.getTotalAmount() == null ? 0 : order.getTotalAmount()).sum();
        double totalRefunds = refunds.stream().mapToDouble(refund -> refund.getAmount() == null ? 0 : refund.getAmount()).sum();
        report.setTotalSales(totalSales);
        report.setTotalRefunds(totalRefunds);
        report.setNetSale(totalSales - totalRefunds);
        report.setTotalOrders(orders.size());
        report.setPaymentSummaries(getPaymentSummaries(orders, totalSales));
        report.setRecentOrders(getRecentOrders(orders));
        report.setTopSellingProducts(getTopSellingProducts(orders));
        report.setRefunds(refunds);
        return report;
    }

    private void requireCashier(User user) {
        if (user.getRole() != com.tally.domain.UserRole.ROLE_BRANCH_CASHIER) {
            throw new AccessDeniedException("Only a branch cashier can manage a shift.");
        }
    }

    private void requireShiftReportAccess(User actor, ShiftReport report) {
        if (!canReadShiftReport(actor, report)) {
            throw new AccessDeniedException("You do not have access to this shift report.");
        }
    }

    private boolean canReadShiftReport(User actor, ShiftReport report) {
        boolean isOwnCashierReport = actor.getRole() != UserRole.ROLE_BRANCH_CASHIER
                || report.getCashier() != null
                && Objects.equals(actor.getId(), report.getCashier().getId());
        return isOwnCashierReport && StoreAccess.canAccessBranch(actor, report.getBranch());
    }

    private void requireCashierOwnReport(User actor, Long cashierId) {
        if (actor.getRole() == UserRole.ROLE_BRANCH_CASHIER
                && !Objects.equals(actor.getId(), cashierId)) {
            throw new AccessDeniedException("Cashiers can only view their own shift reports.");
        }
    }
}
