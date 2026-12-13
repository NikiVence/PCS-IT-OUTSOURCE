package ru.mirea.project.backend.controller;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.domain.RequestStatus;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.dto.request.BulkRequest;
import ru.mirea.project.backend.dto.request.BulkRequestOperation;
import ru.mirea.project.backend.dto.request.BulkRequestResult;
import ru.mirea.project.backend.dto.request.CreateNoteRequest;
import ru.mirea.project.backend.dto.request.CreateRequest;
import ru.mirea.project.backend.dto.request.NumericOperation;
import ru.mirea.project.backend.dto.request.RequestFilters;
import ru.mirea.project.backend.dto.request.RequestNoteResponse;
import ru.mirea.project.backend.dto.request.RequestPageResponse;
import ru.mirea.project.backend.dto.request.RequestResponse;
import ru.mirea.project.backend.dto.request.RequestTag;
import ru.mirea.project.backend.dto.request.UpdateRequest;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.service.ServiceRequestService;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;

@RestController
@RequestMapping("/api/requests")
public class ServiceRequestController {

    private static final Logger logger = LoggerFactory.getLogger(ServiceRequestController.class);

    private final ServiceRequestService requests;
    private final UserAccountRepository userAccounts;

    public ServiceRequestController(ServiceRequestService requests,
                                    UserAccountRepository userAccounts) {
        this.requests = requests;
        this.userAccounts = userAccounts;
    }

    @GetMapping
    public RequestPageResponse getRequests(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) Boolean booleanIndicator,
            @RequestParam(required = false) java.math.BigDecimal computedIndicator,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Boolean archived,
            @RequestParam(required = false) java.math.BigDecimal numericIndicator,
            @RequestParam(required = false) NumericOperation numericOp,
            @RequestParam(required = false) Boolean includeArchived,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction,
            Principal principal) {
        currentUser(principal);
        RequestFilters filters = createFilters(search, categoryId, status, booleanIndicator,
                computedIndicator, tag, archived, numericIndicator, numericOp, includeArchived);
        return requests.getRequests(filters, page, size, sortBy, direction);
    }

    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> exportRequestsCsv(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) Boolean booleanIndicator,
            @RequestParam(required = false) java.math.BigDecimal computedIndicator,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Boolean archived,
            @RequestParam(required = false) java.math.BigDecimal numericIndicator,
            @RequestParam(required = false) NumericOperation numericOp,
            @RequestParam(required = false) Boolean includeArchived,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction,
            Principal principal) {
        currentUser(principal);
        RequestFilters filters = createFilters(search, categoryId, status, booleanIndicator,
                computedIndicator, tag, archived, numericIndicator, numericOp, includeArchived);
        byte[] csv = requests.exportRequestsCsv(filters, sortBy, direction);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header("Content-Disposition", "attachment; filename=\"requests.csv\"")
                .body(csv);
    }

    @GetMapping("/{uuid}")
    public RequestResponse getRequest(@PathVariable UUID uuid, Principal principal) {
        currentUser(principal);
        return requests.getRequest(uuid);
    }

    @PostMapping
    public ResponseEntity<RequestResponse> createRequest(
            @Valid @RequestBody CreateRequest request,
            Principal principal) {
        RequestResponse created = requests.createRequest(request, currentUser(principal));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{uuid}")
    public RequestResponse updateRequest(
            @PathVariable UUID uuid,
            @Valid @RequestBody UpdateRequest request,
            Principal principal) {
        return requests.updateRequest(uuid, request, currentUser(principal));
    }

    @DeleteMapping("/{uuid}")
    public ResponseEntity<Void> deleteRequest(@PathVariable UUID uuid, Principal principal) {
        requests.checkEditAccess(uuid, currentUser(principal));
        requests.archiveRequest(uuid);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{uuid}/archive")
    public RequestResponse archiveRequest(@PathVariable UUID uuid, Principal principal) {
        requests.checkEditAccess(uuid, currentUser(principal));
        return requests.archiveRequest(uuid);
    }

    @PostMapping("/{uuid}/restore")
    public RequestResponse restorePost(@PathVariable UUID uuid, Principal principal) {
        return restoreRequest(uuid, principal);
    }

    @DeleteMapping("/{uuid}/permanent")
    public ResponseEntity<Void> permanent(@PathVariable UUID uuid, Principal principal) {
        requests.deleteRequest(uuid, currentUser(principal));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{uuid}/notes/{noteId}")
    public RequestNoteResponse editNote(@PathVariable UUID uuid,@PathVariable Long noteId,
            @Valid @RequestBody CreateNoteRequest input,Principal principal) {
        return requests.editNote(uuid,noteId,input,currentUser(principal));
    }

    @PatchMapping("/{uuid}/restore")
    public RequestResponse restoreRequest(@PathVariable UUID uuid, Principal principal) {
        requests.checkEditAccess(uuid, currentUser(principal));
        return requests.restoreRequest(uuid);
    }

    @GetMapping("/{uuid}/notes")
    public List<RequestNoteResponse> getNotes(@PathVariable UUID uuid, Principal principal) {
        currentUser(principal);
        return requests.getNotes(uuid);
    }

    @PostMapping("/{uuid}/notes")
    public ResponseEntity<RequestNoteResponse> addNote(
            @PathVariable UUID uuid,
            @Valid @RequestBody CreateNoteRequest request,
            Principal principal) {
        RequestNoteResponse note = requests.addNote(uuid, request, currentUser(principal));
        return ResponseEntity.status(HttpStatus.CREATED).body(note);
    }

    @DeleteMapping("/{uuid}/notes/{noteId}")
    public ResponseEntity<Void> deleteNote(
            @PathVariable UUID uuid,
            @PathVariable Long noteId,
            Principal principal) {
        requests.deleteNote(uuid, noteId, currentUser(principal));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{uuid}/notes/{noteId}/pin")
    public RequestNoteResponse pinNote(
            @PathVariable UUID uuid,
            @PathVariable Long noteId,
            Principal principal) {
        currentUser(principal);
        return requests.setNotePinned(uuid, noteId, true);
    }

    @PatchMapping("/{uuid}/notes/{noteId}/unpin")
    public RequestNoteResponse unpinNote(
            @PathVariable UUID uuid,
            @PathVariable Long noteId,
            Principal principal) {
        currentUser(principal);
        return requests.setNotePinned(uuid, noteId, false);
    }

    @GetMapping("/{uuid}/tags")
    public Set<String> getTags(@PathVariable UUID uuid, Principal principal) {
        currentUser(principal);
        return requests.getTags(uuid);
    }

    @PostMapping("/{uuid}/tags")
    public Set<String> addTag(
            @PathVariable UUID uuid,
            @Valid @RequestBody RequestTag request,
            Principal principal) {
        return requests.addTag(uuid, request.tag(), currentUser(principal));
    }

    @DeleteMapping("/{uuid}/tags/{tag}")
    public Set<String> removeTag(
            @PathVariable UUID uuid,
            @PathVariable String tag,
            Principal principal) {
        return requests.removeTag(uuid, tag, currentUser(principal));
    }

    @PostMapping("/bulk")
    public List<BulkRequestResult> bulkUpdate(
            @Valid @RequestBody BulkRequest request,
            Principal principal) {
        UserAccount actor = currentUser(principal);
        validateBulkRequest(request);
        return request.publicIds().stream().map(publicId -> {
            try {
                requests.executeBulkOperation(
                        publicId, request.operation(), request.status(), request.tag(), actor);
                return new BulkRequestResult(publicId, "SUCCESS", "Операция выполнена");
            } catch (ResponseStatusException exception) {
                int statusCode = exception.getStatusCode().value();
                String result = statusCode == 403 ? "FORBIDDEN"
                        : statusCode == 404 ? "NOT_FOUND" : "ERROR";
                return new BulkRequestResult(publicId, result, exception.getReason());
            } catch (ObjectOptimisticLockingFailureException
                     | DataIntegrityViolationException exception) {
                logger.warn("Bulk operation failed for request {}", publicId, exception);
                return new BulkRequestResult(publicId, "ERROR",
                        "Не удалось выполнить операцию из-за конфликта данных");
            } catch (RuntimeException exception) {
                logger.error("Unexpected bulk operation failure for request {}", publicId, exception);
                return new BulkRequestResult(publicId, "ERROR", "Внутренняя ошибка операции");
            }
        }).toList();
    }

    private RequestFilters createFilters(String search,
                                         Long categoryId,
                                         RequestStatus status,
                                         Boolean booleanIndicator,
                                         java.math.BigDecimal computedIndicator,
                                         String tag,
                                         Boolean archived,
                                         java.math.BigDecimal numericIndicator,
                                         NumericOperation numericOp,
                                         Boolean includeArchived) {
        if (numericOp != null && numericIndicator == null) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "numericOp можно передать только вместе с numericIndicator");
        }
        Boolean archivedFilter = archived;
        if (archivedFilter == null && !Boolean.TRUE.equals(includeArchived)) {
            archivedFilter = false;
        }
        return new RequestFilters(search, categoryId, status, booleanIndicator,
                computedIndicator, tag, archivedFilter, numericIndicator, numericOp);
    }

    private void validateBulkRequest(BulkRequest request) {
        if (request.operation() == BulkRequestOperation.CHANGE_STATUS
                && request.status() == null) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "Для CHANGE_STATUS требуется status");
        }
        if ((request.operation() == BulkRequestOperation.ADD_TAG
                || request.operation() == BulkRequestOperation.REMOVE_TAG)
                && (request.tag() == null || request.tag().isBlank()
                || request.tag().length() > 100)) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "Для операции с тегом укажите значение длиной до 100 символов");
        }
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
