package com.tally.service.impl;

import com.tally.mapper.CategoryMapper;
import com.tally.model.Category;
import com.tally.model.Store;
import com.tally.model.User;
import com.tally.payload.dto.CategoryDto;
import com.tally.repository.CategoryRepository;
import com.tally.repository.StoreRepository;
import com.tally.service.CategoryService;
import com.tally.service.StoreAccess;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserService userService;
    private final StoreRepository storeRepository;

    @Override
    @Transactional
    public CategoryDto createCategory(CategoryDto categoryDto) throws Exception {
        Store store = getStore(categoryDto.getStoreId());
        requireStoreManager(userService.getCurrentUser(), store);
        if (categoryDto.getName() == null || categoryDto.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A category name is required.");
        }
        Category category = Category.builder()
                .store(store)
                .name(categoryDto.getName().trim())
                .build();
        return CategoryMapper.toDTO(categoryRepository.save(category));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryDto> getCategoryByStore(Long storeId) throws Exception {
        Store store = getStore(storeId);
        if (!StoreAccess.canAccessStore(userService.getCurrentUser(), store)) {
            throw new AccessDeniedException("You do not have access to this store.");
        }
        return categoryRepository.findByStoreId(storeId).stream()
                .map(CategoryMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional
    public CategoryDto updateCategory(Long id, CategoryDto categoryDto) throws Exception {
        Category category = getCategory(id);
        requireStoreManager(userService.getCurrentUser(), category.getStore());
        if (categoryDto.getName() == null || categoryDto.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A category name is required.");
        }
        category.setName(categoryDto.getName().trim());
        return CategoryMapper.toDTO(categoryRepository.save(category));
    }

    @Override
    @Transactional
    public void deleteCategory(Long id) throws Exception {
        Category category = getCategory(id);
        requireStoreManager(userService.getCurrentUser(), category.getStore());
        categoryRepository.delete(category);
    }

    private Store getStore(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A store ID is required.");
        }
        return storeRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Store not found.")
        );
    }

    private Category getCategory(Long id) {
        return categoryRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found.")
        );
    }

    private void requireStoreManager(User user, Store store) {
        if (!StoreAccess.canManageStore(user, store)) {
            throw new AccessDeniedException("Only a store administrator or store manager can manage categories.");
        }
    }
}
