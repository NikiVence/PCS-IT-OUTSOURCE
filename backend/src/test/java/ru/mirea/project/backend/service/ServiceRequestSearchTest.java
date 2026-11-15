package ru.mirea.project.backend.service;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.project.backend.domain.Category;
import ru.mirea.project.backend.domain.RequestPriority;
import ru.mirea.project.backend.domain.RequestStatus;
import ru.mirea.project.backend.domain.ServiceRequest;
import ru.mirea.project.backend.dto.request.NumericOperation;
import ru.mirea.project.backend.dto.request.RequestFilters;
import ru.mirea.project.backend.repository.CategoryRepository;
import ru.mirea.project.backend.repository.RequestNoteRepository;
import ru.mirea.project.backend.repository.ServiceRequestRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.ArgumentCaptor;

class ServiceRequestSearchTest {

    private final ServiceRequestRepository requests = mock(ServiceRequestRepository.class);
    private final ServiceRequestService service = new ServiceRequestService(
            requests, mock(CategoryRepository.class), mock(RequestNoteRepository.class));

    @Test
    void combinesAllProvidedFiltersInOneSpecification() {
        RequestFilters filters = new RequestFilters(
                "printer", 4L, RequestStatus.IN_PROGRESS, true,
                BigDecimal.TEN, "urgent", false, BigDecimal.valueOf(5),
                NumericOperation.GTE);
        CriteriaBuilder builder = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        Root<ServiceRequest> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);

        service.buildSearchSpecification(filters).toPredicate(root, query, builder);

        ArgumentCaptor<Predicate[]> predicates = ArgumentCaptor.forClass(Predicate[].class);
        verify(builder).and(predicates.capture());
        assertEquals(8, predicates.getValue().length);
        verify(query).distinct(true);
    }

    @Test
    void appliesPaginationAndWhitelistedSort() {
        when(requests.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), Pageable.ofSize(7), 0));
        RequestFilters filters = new RequestFilters(
                "printer", null, null, null, null, null,
                false, null, null);

        service.getRequests(filters, 2, 7, "updatedAt", "ASC");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(requests).findAll(any(Specification.class), pageable.capture());
        assertEquals(2, pageable.getValue().getPageNumber());
        assertEquals(7, pageable.getValue().getPageSize());
        Sort.Order order = pageable.getValue().getSort().getOrderFor("updatedAt");
        assertTrue(order.isAscending());
    }

    @Test
    void exportsFilteredTextAsSafeCsv() {
        Category category = new Category();
        category.setName("Support");
        ServiceRequest request = new ServiceRequest();
        request.setTitle("=1+1");
        request.setDescription("+SUM(A1:A2)");
        request.setCategory(category);
        request.setStatus(RequestStatus.NEW);
        request.setPriority(RequestPriority.MEDIUM);
        when(requests.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(request));

        byte[] result = service.exportRequestsCsv(
                new RequestFilters("1+1", null, null, null, null, null,
                        false, null, null),
                "requestNumber", "DESC");
        String csv = new String(result, java.nio.charset.StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("requestNumber,publicId,title,description,category"));
        assertTrue(csv.contains("\"'=1+1\""));
        assertTrue(csv.contains("\"'+SUM(A1:A2)\""));
        verify(requests).findAll(any(Specification.class), eq(Sort.by(Sort.Direction.DESC,
                "requestNumber")));
    }
}
