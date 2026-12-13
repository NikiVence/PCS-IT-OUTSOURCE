package ru.mirea.project.backend.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.dto.category.CategoryRequest;
import ru.mirea.project.backend.dto.category.CategoryResponse;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.service.CategoryService;

import java.security.Principal;
import java.util.List;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categories;
    private final UserAccountRepository userAccounts;

    public CategoryController(CategoryService categories,
                              UserAccountRepository userAccounts) {
        this.categories = categories;
        this.userAccounts = userAccounts;
    }

    @GetMapping
    public List<CategoryResponse> getCategories() {
        return categories.getCategories();
    }

    @GetMapping("/{id}")
    public CategoryResponse getCategory(@PathVariable Long id) {
        return categories.getCategory(id);
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> createCategory(
            @Valid @RequestBody CategoryRequest request,
            Principal principal) {
        CategoryResponse created = categories.createCategory(request, currentUser(principal));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public CategoryResponse updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody CategoryRequest request,
            Principal principal) {
        return categories.updateCategory(id, request, currentUser(principal));
    }

    @PatchMapping("/{id}/activate")
    public CategoryResponse activateCategory(@PathVariable Long id, Principal principal) {
        return categories.activateCategory(id, currentUser(principal));
    }

    @PatchMapping("/{id}/deactivate")
    public CategoryResponse deactivateCategory(@PathVariable Long id, Principal principal) {
        return categories.deactivateCategory(id, currentUser(principal));
    }

    private UserAccount currentUser(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Требуется авторизация");
        }

        return userAccounts.findByUsername(principal.getName())
                .filter(UserAccount::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        FORBIDDEN, "Активный пользователь не найден"));
    }
}
