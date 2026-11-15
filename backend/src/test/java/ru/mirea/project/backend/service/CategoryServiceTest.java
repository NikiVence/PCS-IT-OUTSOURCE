package ru.mirea.project.backend.service;

import org.junit.jupiter.api.Test;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.domain.UserRole;
import ru.mirea.project.backend.dto.category.CategoryRequest;
import ru.mirea.project.backend.repository.CategoryRepository;
import ru.mirea.project.backend.domain.Category;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CategoryServiceTest {

    @Test
    void createsCategoryForAdministrator() {
        CategoryRepository repository = mock(CategoryRepository.class);
        when(repository.saveAndFlush(any(Category.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        CategoryService service = new CategoryService(repository);
        UserAccount admin = mock(UserAccount.class);
        when(admin.getRole()).thenReturn(UserRole.ADMIN);

        var result = service.createCategory(
                new CategoryRequest("CUSTOM", "Другое"), admin);

        assertEquals("CUSTOM", result.code());
        assertEquals("Другое", result.name());
        assertEquals(true, result.active());
    }
}
