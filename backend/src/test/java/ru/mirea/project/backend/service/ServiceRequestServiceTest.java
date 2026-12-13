package ru.mirea.project.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.domain.Category;
import ru.mirea.project.backend.domain.RequestPriority;
import ru.mirea.project.backend.domain.RequestStatus;
import ru.mirea.project.backend.domain.ServiceRequest;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.domain.UserRole;
import ru.mirea.project.backend.dto.request.CreateRequest;
import ru.mirea.project.backend.dto.request.UpdateRequest;
import ru.mirea.project.backend.repository.CategoryRepository;
import ru.mirea.project.backend.repository.RequestNoteRepository;
import ru.mirea.project.backend.repository.ServiceRequestRepository;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ServiceRequestServiceTest {

    private final ServiceRequestRepository requests = mock(ServiceRequestRepository.class);
    private final CategoryRepository categories = mock(CategoryRepository.class);
    private final RequestNoteRepository notes = mock(RequestNoteRepository.class);
    private final ServiceRequestService service =
            new ServiceRequestService(requests, categories, notes);

    @Test
    void createsRequestForClientWithNewStatusAndPublicId() {
        Category category = activeCategory();
        UserAccount client = user(UserRole.CLIENT, 7);
        when(categories.findById(3L)).thenReturn(Optional.of(category));
        when(requests.saveAndFlush(any(ServiceRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.createRequest(
                new CreateRequest("Сбой сети", "Нет подключения", 3L,
                        null, null, null, Set.of("network")),
                client);

        assertEquals("Сбой сети", result.title());
        assertEquals(RequestStatus.NEW, result.status());
        assertEquals(RequestPriority.MEDIUM, result.priority());
        assertEquals(7, result.clientId());
        assertNotNull(result.publicId());
        assertFalse(result.archived());
    }

    @Test
    void getsRequestByPublicId() {
        ServiceRequest request = request(activeCategory(), user(UserRole.CLIENT, 7));
        UUID publicId = request.getPublicId();
        when(requests.findByPublicId(publicId)).thenReturn(Optional.of(request));

        var result = service.getRequest(publicId);

        assertEquals(publicId, result.publicId());
        assertEquals("Сбой сети", result.title());
    }

    @Test
    void returnsNotFoundForUnknownPublicId() {
        UUID publicId = UUID.randomUUID();
        when(requests.findByPublicId(publicId)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> service.getRequest(publicId));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void updatesRequestWhenVersionMatches() {
        UUID publicId = UUID.randomUUID();
        Category category = activeCategory();
        when(categories.findById(3L)).thenReturn(Optional.of(category));
        UserAccount executor = user(UserRole.EXECUTOR, 8);
        ServiceRequest request = mock(ServiceRequest.class);
        when(requests.findByPublicId(publicId)).thenReturn(Optional.of(request));
        when(request.getVersion()).thenReturn(2L);
        when(request.getStatus()).thenReturn(RequestStatus.WAITING);
        when(request.getCategory()).thenReturn(category);
        UserAccount client = user(UserRole.CLIENT, 7);
        when(request.getClient()).thenReturn(client);
        when(request.getPublicId()).thenReturn(publicId);
        when(request.getTitle()).thenReturn("Новое название");
        when(request.getDescription()).thenReturn("Новое описание");
        when(request.getPriority()).thenReturn(RequestPriority.MEDIUM);
        when(request.getTags()).thenReturn(Set.of());
        when(requests.saveAndFlush(request)).thenReturn(request);

        service.updateRequest(publicId,
                new UpdateRequest("Новое название", "Новое описание", 3L,
                        RequestStatus.WAITING, RequestPriority.MEDIUM,
                        null, null, null, null, 2L),
                executor);

        verify(request).setTitle("Новое название");
        verify(request).setStatus(RequestStatus.WAITING);
        verify(requests).saveAndFlush(request);
    }

    @Test
    void rejectsUpdateWithStaleVersionAsConflict() {
        UUID publicId = UUID.randomUUID();
        ServiceRequest request = mock(ServiceRequest.class);
        when(requests.findByPublicId(publicId)).thenReturn(Optional.of(request));
        when(request.getVersion()).thenReturn(4L);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.updateRequest(publicId,
                        new UpdateRequest("Заголовок", "Описание", 3L,
                                RequestStatus.NEW, RequestPriority.MEDIUM,
                                null, null, null, null, 3L),
                        user(UserRole.EXECUTOR, 8)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void rejectsRequestWithUnknownCategory() {
        when(categories.findById(404L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.createRequest(
                        new CreateRequest("Сбой сети", "Нет подключения", 404L,
                                null, null, null, null),
                        user(UserRole.CLIENT, 7)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    private Category activeCategory() {
        Category category = new Category();
        category.setCode("NETWORK");
        category.setName("Сеть");
        category.setActive(true);
        return category;
    }

    private ServiceRequest request(Category category, UserAccount client) {
        ServiceRequest request = new ServiceRequest();
        request.setTitle("Сбой сети");
        request.setDescription("Нет подключения");
        request.setCategory(category);
        request.setStatus(RequestStatus.NEW);
        request.setPriority(RequestPriority.MEDIUM);
        request.setClient(client);
        return request;
    }

    private UserAccount user(UserRole role, int id) {
        UserAccount user = mock(UserAccount.class);
        when(user.getRole()).thenReturn(role);
        when(user.getId()).thenReturn(id);
        return user;
    }
}
