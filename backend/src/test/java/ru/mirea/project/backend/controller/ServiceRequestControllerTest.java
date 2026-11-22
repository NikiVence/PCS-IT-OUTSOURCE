package ru.mirea.project.backend.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.dto.request.BulkRequestOperation;
import ru.mirea.project.backend.domain.RequestPriority;
import ru.mirea.project.backend.domain.RequestStatus;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.dto.request.CreateRequest;
import ru.mirea.project.backend.dto.request.RequestResponse;
import ru.mirea.project.backend.dto.request.UpdateRequest;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.service.ServiceRequestService;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ServiceRequestControllerTest {

    private final ServiceRequestService requests = mock(ServiceRequestService.class);
    private final UserAccountRepository userAccounts = mock(UserAccountRepository.class);
    private final UserAccount client = mock(UserAccount.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new ServiceRequestController(requests, userAccounts))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        when(userAccounts.findByUsername("client")).thenReturn(Optional.of(client));
        when(client.isActive()).thenReturn(true);
    }

    @Test
    void getsRequestByPublicId() throws Exception {
        UUID publicId = UUID.randomUUID();
        when(requests.getRequest(publicId)).thenReturn(response(publicId));

        mvc.perform(get("/api/requests/{uuid}", publicId).principal(() -> "client"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicId").value(publicId.toString()));

        verify(requests).getRequest(publicId);
    }

    @Test
    void deniesRequestReadsWithoutAuthenticatedPrincipal() throws Exception {
        mvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void createsRequestWith201Response() throws Exception {
        UUID publicId = UUID.randomUUID();
        when(requests.createRequest(any(CreateRequest.class), same(client)))
                .thenReturn(response(publicId));

        mvc.perform(post("/api/requests")
                        .principal(() -> "client")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Сбой сети",
                                  "description": "Нет подключения",
                                  "categoryId": 3,
                                  "tags": []
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicId").value(publicId.toString()));
    }

    @Test
    void returns409WhenServiceReportsVersionConflict() throws Exception {
        UUID publicId = UUID.randomUUID();
        when(requests.updateRequest(eq(publicId), any(UpdateRequest.class), same(client)))
                .thenThrow(new ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT, "Устаревшая версия"));

        mvc.perform(put("/api/requests/{uuid}", publicId)
                        .principal(() -> "client")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Сбой сети",
                                  "description": "Нет подключения",
                                  "categoryId": 3,
                                  "status": "NEW",
                                  "priority": "MEDIUM",
                                  "version": 1
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void bulkOperationContinuesAfterOneRequestFails() throws Exception {
        UUID missingId = UUID.randomUUID();
        UUID existingId = UUID.randomUUID();
        org.mockito.Mockito.doThrow(new ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Заявка не найдена"))
                .when(requests).executeBulkOperation(
                        eq(missingId), eq(BulkRequestOperation.ARCHIVE),
                        isNull(), isNull(), same(client));

        mvc.perform(post("/api/requests/bulk")
                        .principal(() -> "client")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "publicIds": ["%s", "%s"],
                                  "operation": "ARCHIVE"
                                }
                                """.formatted(missingId, existingId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].result").value("NOT_FOUND"))
                .andExpect(jsonPath("$[1].result").value("SUCCESS"));

        verify(requests).executeBulkOperation(
                eq(existingId), eq(BulkRequestOperation.ARCHIVE),
                isNull(), isNull(), same(client));
    }

    private RequestResponse response(UUID publicId) {
        return new RequestResponse(
                publicId, 1L, "Сбой сети", "Нет подключения",
                3L, "NETWORK", "Сеть",
                RequestStatus.NEW, RequestPriority.MEDIUM,
                1, null, null, null, null,
                null, null, null, Set.of(),
                null, null, 0L, false
        );
    }
}
