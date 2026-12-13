package ru.mirea.project.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.project.backend.domain.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
