package ru.mirea.project.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.project.backend.domain.RequestNote;

public interface RequestNoteRepository extends JpaRepository<RequestNote, Long> {

    boolean existsByRequest_Id(Integer requestId);

    List<RequestNote> findAllByRequest_PublicIdOrderByPinnedDescCreatedAtAsc(UUID publicId);

    Optional<RequestNote> findByIdAndRequest_PublicId(Long id, UUID publicId);
}
