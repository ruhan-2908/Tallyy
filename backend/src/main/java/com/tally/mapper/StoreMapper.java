package com.tally.mapper;

import com.tally.domain.StoreStatus;
import com.tally.model.User;
import com.tally.payload.dto.StoreDto;
import com.tally.model.Store;

public class StoreMapper {
    public static StoreDto toDTO(Store store)
    {
        if (store == null) return null;
        StoreDto storeDto = new StoreDto();
        storeDto.setId(store.getId());
        storeDto.setBrand(store.getBrand());
        storeDto.setDescription(store.getDescription());
        storeDto.setStoreAdmin(UserMapper.toDTO(store.getStoreAdmin()));
        storeDto.setStoreType(store.getStoreType());
        storeDto.setContact(store.getContact());
        storeDto.setCreatedAt(store.getCreatedAt());
        storeDto.setUpdatedAt(store.getUpdatedAt());
        storeDto.setStatus(store.getStatus() == null ? StoreStatus.ACTIVE : store.getStatus());
        return storeDto;
    }
    public static Store toEntity(StoreDto storeDto, User storeAdmin)
    {
        Store store = new Store();
        store.setId(storeDto.getId());
        store.setBrand(storeDto.getBrand());
        store.setStoreAdmin(storeAdmin);
        store.setCreatedAt(storeDto.getCreatedAt());
        store.setUpdatedAt(storeDto.getUpdatedAt());
        store.setDescription(storeDto.getDescription());
        store.setStoreType(storeDto.getStoreType());
        store.setStatus(storeDto.getStatus());
        store.setContact(storeDto.getContact());

        return store;
    }
}
