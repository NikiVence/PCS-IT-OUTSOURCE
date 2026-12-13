package ru.mirea.project.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.mirea.project.backend.repository.CategoryRepository;
import ru.mirea.project.backend.repository.RequestNoteRepository;
import ru.mirea.project.backend.repository.ServiceRequestRepository;
import ru.mirea.project.backend.repository.UserAccountRepository;

// Проверка контекста без внешней БД. Миграции проверяются на PostgreSQL.
@SpringBootTest(properties = {
    "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration",
    "app.jwt.secret-base64=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
class ItOutsourceBackendApplicationTest {

    @MockitoBean
    private UserAccountRepository userAccountRepository;

    @MockitoBean
    private ServiceRequestRepository serviceRequestRepository;

    @MockitoBean
    private CategoryRepository categoryRepository;

    @MockitoBean
    private RequestNoteRepository requestNoteRepository;

    @MockitoBean
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Test
    void contextLoads() {
    }
}
