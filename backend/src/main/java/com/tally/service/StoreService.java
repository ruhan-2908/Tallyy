package com.tally.service;

import com.tally.domain.StoreStatus;
import com.tally.exceptions.UserException;
import com.tally.model.User;
import com.tally.payload.dto.StoreDto;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public interface StoreService {
    StoreDto createStore(StoreDto storeDto, User user);
    StoreDto getStoreById(Long id) throws UserException;
    List<StoreDto> getAllStores() throws UserException;
    StoreDto getStoreByAdmin() throws UserException;
    StoreDto updateStore(Long id, StoreDto storeDto) throws UserException;
    void deleteStore(Long id) throws UserException;
    StoreDto getStoreByEmployee() throws UserException;
    StoreDto moderateStore(Long id, StoreStatus storeStatus) throws UserException;
}
