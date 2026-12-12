package com.tally.service;


import com.tally.payload.dto.ShiftReportDto;


import java.time.LocalDateTime;
import java.util.List;

public interface ShiftReportService {
    ShiftReportDto startShift() throws Exception;
    ShiftReportDto endShift() throws Exception;
    ShiftReportDto getShiftReportById(Long id) throws Exception;
    List<ShiftReportDto> getAllShiftReports() throws Exception;
    List<ShiftReportDto> getShiftReportsByBranchId(Long branchId) throws Exception;
    List<ShiftReportDto> getShiftReportsByCashierId(Long cashierId) throws Exception;
    ShiftReportDto getCurrentShiftProgress(Long cashierId) throws Exception;
    ShiftReportDto getShiftByCashierAndDate(Long cashierId, LocalDateTime date) throws Exception;
}
