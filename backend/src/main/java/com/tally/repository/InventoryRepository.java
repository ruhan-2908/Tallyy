package com.tally.repository;

import com.tally.model.Inventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory,Long> {

    Inventory findByProductIdAndBranchId(Long productId,Long branchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.product.id = :productId and i.branch.id = :branchId")
    Optional<Inventory> findByProductAndBranchForUpdate(
            @Param("productId") Long productId,
            @Param("branchId") Long branchId
    );

    List<Inventory> findByBranchId(Long branchId);

    void deleteByProductId(Long productId);
}
