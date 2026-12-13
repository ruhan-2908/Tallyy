package com.tally.service.impl;

import com.tally.mapper.InventoryMapper;
import com.tally.model.Branch;
import com.tally.model.Inventory;
import com.tally.model.Product;
import com.tally.payload.dto.InventoryDto;
import com.tally.repository.BranchRepository;
import com.tally.repository.InventoryRepository;
import com.tally.repository.ProductRepository;
import com.tally.service.AccessGuard;
import com.tally.service.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final AccessGuard accessGuard;

    @Override
    @Transactional
    public InventoryDto createInventory(InventoryDto inventoryDto) throws Exception {
        Branch branch = getBranch(inventoryDto.getBranchId());
        accessGuard.requireBranchManagement(branch);
        Product product = getProduct(inventoryDto.getProductId());
        requireProductInBranchStore(product, branch);
        requireQuantity(inventoryDto.getQuantity());

        Inventory inventory = inventoryRepository.findByProductIdAndBranchId(product.getId(), branch.getId());
        if (inventory == null) {
            inventory = Inventory.builder().branch(branch).product(product).build();
        }
        inventory.setQuantity(inventoryDto.getQuantity());
        return InventoryMapper.toDTO(inventoryRepository.save(inventory));
    }

    @Override
    @Transactional
    public InventoryDto updateInventory(Long id, InventoryDto inventoryDto) throws Exception {
        Inventory inventory = getInventory(id);
        accessGuard.requireBranchManagement(inventory.getBranch());
        requireQuantity(inventoryDto.getQuantity());
        inventory.setQuantity(inventoryDto.getQuantity());
        return InventoryMapper.toDTO(inventoryRepository.save(inventory));
    }

    @Override
    @Transactional
    public void deleteInventory(Long id) throws Exception {
        Inventory inventory = getInventory(id);
        accessGuard.requireBranchManagement(inventory.getBranch());
        inventoryRepository.delete(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryDto getInventoryById(Long id) {
        Inventory inventory = getInventory(id);
        accessGuard.requireBranchAccess(inventory.getBranch());
        return InventoryMapper.toDTO(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryDto getInventoryByProductIdAndBranchId(Long productId, Long branchId) {
        Branch branch = getBranch(branchId);
        accessGuard.requireBranchAccess(branch);
        Inventory inventory = inventoryRepository.findByProductIdAndBranchId(productId, branchId);
        if (inventory == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory record not found.");
        }
        return InventoryMapper.toDTO(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryDto> getAllInventoryByBranch(Long branchId) {
        Branch branch = getBranch(branchId);
        accessGuard.requireBranchAccess(branch);
        return inventoryRepository.findByBranchId(branchId).stream()
                .map(InventoryMapper::toDTO)
                .toList();
    }

    private Branch getBranch(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A branch ID is required.");
        }
        return branchRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
        );
    }

    private Product getProduct(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A product ID is required.");
        }
        return productRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.")
        );
    }

    private Inventory getInventory(Long id) {
        return inventoryRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory record not found.")
        );
    }

    private void requireProductInBranchStore(Product product, Branch branch) {
        if (product.getStore() == null || branch.getStore() == null
                || !Objects.equals(product.getStore().getId(), branch.getStore().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product does not belong to this branch's store.");
        }
    }

    private void requireQuantity(Integer quantity) {
        if (quantity == null || quantity < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inventory quantity must be zero or greater.");
        }
    }
}
