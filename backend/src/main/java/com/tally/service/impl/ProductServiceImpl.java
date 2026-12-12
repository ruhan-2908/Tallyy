package com.tally.service.impl;

import com.tally.mapper.ProductMapper;
import com.tally.model.Category;
import com.tally.model.Product;
import com.tally.model.Store;
import com.tally.model.User;
import com.tally.payload.dto.ProductDto;
import com.tally.repository.CategoryRepository;
import com.tally.repository.ProductRepository;
import com.tally.repository.StoreRepository;
import com.tally.service.ProductService;
import com.tally.service.StoreAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final StoreRepository storeRepository;
    private final CategoryRepository categoryRepository;

    @Override
    @Transactional
    public ProductDto createProduct(ProductDto productDto, User user) {
        Store store = getStore(productDto.getStoreId());
        requireStoreManager(user, store);
        Category category = getCategory(productDto.getCategoryId());
        requireCategoryInStore(category, store);
        validatePrices(productDto);

        Product product = Product.builder()
                .name(requiredName(productDto.getName()))
                .sku(getSku(productDto.getSku()))
                .description(productDto.getDescription())
                .mrp(productDto.getMrp())
                .sellingPrice(productDto.getSellingPrice())
                .brand(productDto.getBrand())
                .image(productDto.getImage())
                .store(store)
                .category(category)
                .build();
        return ProductMapper.toDTO(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductDto updateProduct(Long id, ProductDto productDto, User user) {
        Product product = getProduct(id);
        requireStoreManager(user, product.getStore());
        validatePrices(productDto);

        if (productDto.getName() != null) product.setName(requiredName(productDto.getName()));
        if (productDto.getSku() != null) product.setSku(getSku(productDto.getSku()));
        if (productDto.getDescription() != null) product.setDescription(productDto.getDescription());
        if (productDto.getImage() != null) product.setImage(productDto.getImage());
        if (productDto.getMrp() != null) product.setMrp(productDto.getMrp());
        if (productDto.getSellingPrice() != null) product.setSellingPrice(productDto.getSellingPrice());
        if (productDto.getBrand() != null) product.setBrand(productDto.getBrand());
        if (productDto.getCategoryId() != null) {
            Category category = getCategory(productDto.getCategoryId());
            requireCategoryInStore(category, product.getStore());
            product.setCategory(category);
        }
        return ProductMapper.toDTO(productRepository.save(product));
    }

    @Override
    @Transactional
    public void deleteProduct(Long id, User user) {
        Product product = getProduct(id);
        requireStoreManager(user, product.getStore());
        productRepository.delete(product);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductDto> getProductsByStoreId(Long storeId, User user) {
        Store store = getStore(storeId);
        requireStoreAccess(user, store);
        return productRepository.getProductsByStoreId(storeId).stream()
                .map(ProductMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductDto> searchByKeyword(Long storeId, String keyword, User user) {
        Store store = getStore(storeId);
        requireStoreAccess(user, store);
        if (keyword == null || keyword.isBlank()) return List.of();
        return productRepository.searchByKeyword(storeId, keyword.trim()).stream()
                .map(ProductMapper::toDTO)
                .toList();
    }

    private Store getStore(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A store ID is required.");
        }
        return storeRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Store not found.")
        );
    }

    private Product getProduct(Long id) {
        return productRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.")
        );
    }

    private Category getCategory(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A product category is required.");
        }
        return categoryRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found.")
        );
    }

    private void requireStoreAccess(User user, Store store) {
        if (!StoreAccess.canAccessStore(user, store)) {
            throw new AccessDeniedException("You do not have access to this store.");
        }
    }

    private void requireStoreManager(User user, Store store) {
        if (!StoreAccess.canManageStore(user, store)) {
            throw new AccessDeniedException("Only a store administrator or store manager can manage products.");
        }
    }

    private void requireCategoryInStore(Category category, Store store) {
        if (category.getStore() == null || !Objects.equals(category.getStore().getId(), store.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The category does not belong to this store.");
        }
    }

    private void validatePrices(ProductDto productDto) {
        if (productDto.getMrp() != null && productDto.getMrp() < 0
                || productDto.getSellingPrice() != null && productDto.getSellingPrice() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Prices cannot be negative.");
        }
    }

    private String requiredName(String name) {
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A product name is required.");
        }
        return name.trim();
    }

    private String getSku(String sku) {
        return sku == null || sku.isBlank() ? "TAL-" + UUID.randomUUID() : sku.trim();
    }
}
