package ru.mirea.project.backend.service;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.domain.Category;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.domain.UserRole;
import ru.mirea.project.backend.dto.category.CategoryRequest;
import ru.mirea.project.backend.dto.category.CategoryResponse;
import ru.mirea.project.backend.repository.CategoryRepository;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> getCategories() {
        return categories.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategory(Long id) {
        return toResponse(findCategory(id));
    }

    @Transactional
    public CategoryResponse createCategory(CategoryRequest input, UserAccount actor) {
        requireAdmin(actor);
        Category category = new Category();
        category.setCode(input.code().trim());
        category.setName(input.name().trim());
        category.setActive(true);
        return toResponse(categories.saveAndFlush(category));
    }

    @Transactional
    public CategoryResponse updateCategory(Long id, CategoryRequest input, UserAccount actor) {
        requireAdmin(actor);
        Category category = findCategory(id);
        category.setCode(input.code().trim());
        category.setName(input.name().trim());
        return toResponse(categories.saveAndFlush(category));
    }

    @Transactional
    public CategoryResponse activateCategory(Long id, UserAccount actor) {
        requireAdmin(actor);
        Category category = findCategory(id);
        category.setActive(true);
        return toResponse(categories.saveAndFlush(category));
    }

    @Transactional
    public CategoryResponse deactivateCategory(Long id, UserAccount actor) {
        requireAdmin(actor);
        Category category = findCategory(id);
        category.setActive(false);
        return toResponse(categories.saveAndFlush(category));
    }

    private void requireAdmin(UserAccount actor) {
        if (actor.getRole() != UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Изменять категории может только администратор");
        }
    }

    private Category findCategory(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Категория не найдена"));
    }

    private CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getCode(),
                category.getName(),
                category.isActive(),
                category.getCreatedAt()
        );
    }
}
