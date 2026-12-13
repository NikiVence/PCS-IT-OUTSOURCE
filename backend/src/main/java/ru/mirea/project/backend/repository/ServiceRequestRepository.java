package ru.mirea.project.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.mirea.project.backend.domain.ServiceRequest;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequest, Integer>,
        JpaSpecificationExecutor<ServiceRequest> {

    Optional<ServiceRequest> findByPublicId(UUID publicId);

    List<ServiceRequest> findAllByArchivedFalseOrderByRequestNumberAsc();
}
