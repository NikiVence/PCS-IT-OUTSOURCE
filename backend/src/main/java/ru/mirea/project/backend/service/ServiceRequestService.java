package ru.mirea.project.backend.service;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.domain.Category;
import ru.mirea.project.backend.domain.RequestNote;
import ru.mirea.project.backend.domain.RequestPriority;
import ru.mirea.project.backend.domain.RequestStatus;
import ru.mirea.project.backend.domain.ServiceRequest;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.domain.UserRole;
import ru.mirea.project.backend.dto.request.BulkRequestOperation;
import ru.mirea.project.backend.dto.request.CreateNoteRequest;
import ru.mirea.project.backend.dto.request.CreateRequest;
import ru.mirea.project.backend.dto.request.NumericOperation;
import ru.mirea.project.backend.dto.request.RequestFilters;
import ru.mirea.project.backend.dto.request.RequestNoteResponse;
import ru.mirea.project.backend.dto.request.RequestPageResponse;
import ru.mirea.project.backend.dto.request.RequestResponse;
import ru.mirea.project.backend.dto.request.UpdateRequest;
import ru.mirea.project.backend.repository.CategoryRepository;
import ru.mirea.project.backend.repository.RequestNoteRepository;
import ru.mirea.project.backend.repository.ServiceRequestRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ServiceRequestService {

    private final ServiceRequestRepository requests;
    private final CategoryRepository categories;
    private final RequestNoteRepository notes;

    public ServiceRequestService(ServiceRequestRepository requests,
                                 CategoryRepository categories,
                                 RequestNoteRepository notes) {
        this.requests = requests;
        this.categories = categories;
        this.notes = notes;
    }

    @Transactional(readOnly = true)
    public RequestPageResponse getRequests(RequestFilters filters,
                                           int page,
                                           int size,
                                           String sortBy,
                                           String direction) {
        Pageable pageable = createPageable(page, size, sortBy, direction);
        Page<RequestResponse> result = requests.findAll(buildSearchSpecification(filters), pageable)
                .map(this::toResponse);
        return new RequestPageResponse(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public byte[] exportRequestsCsv(RequestFilters filters, String sortBy, String direction) {
        Sort sort = createSort(sortBy, direction);
        List<ServiceRequest> result = requests.findAll(buildSearchSpecification(filters), sort);
        StringBuilder csv = new StringBuilder();
        csv.append("requestNumber,publicId,title,description,category,status,priority,createdAt,updatedAt,")
                .append("takenAt,closedAt,rating,numericIndicator,booleanIndicator,computedIndicator,archived,tags,externalCode\r\n");

        for (ServiceRequest request : result) {
            String tags = request.getTags().stream().sorted()
                    .collect(Collectors.joining(";"));
            csv.append(csvRow(List.of(
                    csvCell(request.getRequestNumber(), false),
                    csvCell(request.getPublicId(), false),
                    csvCell(request.getTitle(), true),
                    csvCell(request.getDescription(), true),
                    csvCell(request.getCategory().getName(), true),
                    csvCell(request.getStatus(), false),
                    csvCell(request.getPriority(), false),
                    csvCell(request.getCreatedAt(), false),
                    csvCell(request.getUpdatedAt(), false),
                    csvCell(request.getTakenAt(), false),
                    csvCell(request.getClosedAt(), false),
                    csvCell(request.getRating(), false),
                    csvCell(request.getNumericIndicator(), false),
                    csvCell(request.getBooleanIndicator(), false),
                    csvCell(request.getComputedIndicator(), false),
                    csvCell(request.isArchived(), false),
                    csvCell(tags, true),
                    csvCell(request.getExternalCode(), false)
            )));
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public List<RequestNoteResponse> getNotes(UUID publicId) {
        findRequest(publicId);
        return notes.findAllByRequest_PublicIdOrderByPinnedDescCreatedAtAsc(publicId)
                .stream().map(this::toNoteResponse).toList();
    }

    @Transactional
    public RequestNoteResponse addNote(UUID publicId, CreateNoteRequest input, UserAccount author) {
        RequestNote note = new RequestNote();
        note.setRequest(findRequest(publicId));
        note.setAuthor(author);
        note.setText(input.text().trim());
        return toNoteResponse(notes.saveAndFlush(note));
    }

    @Transactional
    public void deleteNote(UUID publicId, Long noteId, UserAccount actor) {
        RequestNote note = findNote(publicId, noteId);
        if (actor.getRole() != UserRole.ADMIN
                && !Objects.equals(note.getAuthor().getId(), actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Удалить заметку может только её автор или администратор");
        }
        notes.delete(note);
    }

    @Transactional
    public RequestNoteResponse setNotePinned(UUID publicId, Long noteId, boolean pinned) {
        RequestNote note = findNote(publicId, noteId);
        note.setPinned(pinned);
        return toNoteResponse(notes.saveAndFlush(note));
    }

    @Transactional(readOnly = true)
    public Set<String> getTags(UUID publicId) {
        return Set.copyOf(new TreeSet<>(findRequest(publicId).getTags()));
    }

    @Transactional
    public Set<String> addTag(UUID publicId, String tag, UserAccount actor) {
        ServiceRequest request = findRequest(publicId);
        checkClientCanEdit(request, actor, request.getStatus());
        request.getTags().add(tag.trim());
        requests.saveAndFlush(request);
        return Set.copyOf(new TreeSet<>(request.getTags()));
    }

    @Transactional
    public Set<String> removeTag(UUID publicId, String tag, UserAccount actor) {
        ServiceRequest request = findRequest(publicId);
        checkClientCanEdit(request, actor, request.getStatus());
        request.getTags().remove(tag.trim());
        requests.saveAndFlush(request);
        return Set.copyOf(new TreeSet<>(request.getTags()));
    }

    @Transactional
    public void executeBulkOperation(UUID publicId,
                                     BulkRequestOperation operation,
                                     RequestStatus status,
                                     String tag,
                                     UserAccount actor) {
        ServiceRequest request = findRequest(publicId);
        checkClientCanEdit(request, actor, request.getStatus());
        switch (operation) {
            case ARCHIVE -> request.setArchived(true);
            case RESTORE -> request.setArchived(false);
            case ADD_TAG -> {
                checkClientCanEdit(request, actor, request.getStatus());
                request.getTags().add(tag.trim());
            }
            case REMOVE_TAG -> {
                checkClientCanEdit(request, actor, request.getStatus());
                request.getTags().remove(tag.trim());
            }
            case CHANGE_STATUS -> {
                checkClientCanEdit(request, actor, status);
                if (!isAllowedTransition(request.getStatus(), status)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Недопустимый переход статуса заявки");
                }
                if (status == RequestStatus.IN_PROGRESS && request.getExecutor() == null
                        && actor.getRole() == UserRole.EXECUTOR) {
                    request.setExecutor(actor);
                }
                if (status == RequestStatus.IN_PROGRESS && request.getTakenAt() == null) {
                    request.setTakenAt(LocalDateTime.now());
                }
                if (status == RequestStatus.CLOSED && request.getClosedAt() == null) {
                    request.setClosedAt(LocalDateTime.now());
                }
                request.setStatus(status);
            }
        }
        requests.saveAndFlush(request);
    }

    @Transactional(readOnly = true)
    public RequestResponse getRequest(UUID publicId) {
        return toResponse(findRequest(publicId));
    }

    @Transactional
    public RequestResponse createRequest(CreateRequest input, UserAccount actor) {
        if (actor.getRole() != UserRole.CLIENT && actor.getRole() != UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Создавать заявки может клиент или администратор");
        }

        Category category = findRequestCategory(input.categoryId());
        if (!category.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Нельзя выбрать неактивную категорию");
        }

        ServiceRequest request = new ServiceRequest();
        request.setTitle(input.title().trim());
        request.setDescription(input.description().trim());
        request.setCategory(category);
        request.setStatus(RequestStatus.NEW);
        request.setPriority(input.priority() == null
                ? RequestPriority.MEDIUM
                : input.priority());
        request.setClient(actor);
        request.setExecutor(null);
        request.setNumericIndicator(input.numericIndicator());
        request.setBooleanIndicator(input.booleanIndicator());
        request.setArchived(false);
        copyTags(input.tags(), request);

        return toResponse(requests.saveAndFlush(request));
    }

    @Transactional
    public RequestResponse updateRequest(UUID publicId,
                                         UpdateRequest input,
                                         UserAccount actor) {
        ServiceRequest request = findRequest(publicId);
        checkClientCanEdit(request, actor, input.status());

        if (!Objects.equals(request.getVersion(), input.version())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Заявка была изменена другим пользователем");
        }

        Category category = findRequestCategory(input.categoryId());
        boolean categoryChanged = !Objects.equals(
                request.getCategory().getId(), category.getId());
        if (categoryChanged && !category.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Нельзя выбрать неактивную категорию");
        }

        if (input.status() != request.getStatus()
                && !isAllowedTransition(request.getStatus(), input.status())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Недопустимый переход статуса заявки");
        }
        if (input.rating() != null && input.status() != RequestStatus.CLOSED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Оценить можно только закрытую заявку");
        }

        if (input.status() == RequestStatus.IN_PROGRESS && request.getExecutor() == null
                && actor.getRole() == UserRole.EXECUTOR) {
            request.setExecutor(actor);
        }
        if (input.status() == RequestStatus.IN_PROGRESS && request.getTakenAt() == null) {
            request.setTakenAt(LocalDateTime.now());
        }
        if (input.status() == RequestStatus.CLOSED
                && request.getStatus() != RequestStatus.CLOSED) {
            request.setClosedAt(LocalDateTime.now());
        }

        request.setTitle(input.title().trim());
        request.setDescription(input.description().trim());
        request.setCategory(category);
        request.setStatus(input.status());
        request.setPriority(input.priority());
        request.setRating(input.rating());
        request.setNumericIndicator(input.numericIndicator());
        request.setBooleanIndicator(input.booleanIndicator());
        if (input.tags() != null) {
            copyTags(input.tags(), request);
        }

        return toResponse(requests.saveAndFlush(request));
    }

    @Transactional
    public void deleteRequest(UUID publicId, UserAccount actor) {
        if (actor.getRole() != UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Удалять заявки может только администратор");
        }

        ServiceRequest request = findRequest(publicId);
        if (!request.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Сначала архивируйте заявку");
        }
        if (notes.existsByRequest_Id(request.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Нельзя удалить заявку, пока у неё есть заметки");
        }

        requests.delete(request);
        requests.flush();
    }

    @Transactional
    public RequestResponse archiveRequest(UUID publicId) {
        ServiceRequest request = findRequest(publicId);
        request.setArchived(true);
        return toResponse(requests.saveAndFlush(request));
    }

    @Transactional
    public RequestResponse restoreRequest(UUID publicId) {
        ServiceRequest request = findRequest(publicId);
        request.setArchived(false);
        return toResponse(requests.saveAndFlush(request));
    }

    @Transactional(readOnly = true)
    public void checkEditAccess(UUID publicId, UserAccount actor) {
        ServiceRequest request = findRequest(publicId);
        checkClientCanEdit(request, actor, request.getStatus());
    }

    @Transactional
    public RequestNoteResponse editNote(UUID publicId, Long noteId, CreateNoteRequest input, UserAccount actor) {
        RequestNote note = findNote(publicId, noteId);
        if (actor.getRole() != UserRole.ADMIN && !Objects.equals(note.getAuthor().getId(), actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Изменить заметку может автор или администратор");
        }
        note.setText(input.text().trim());
        return toNoteResponse(notes.saveAndFlush(note));
    }

    private void checkClientCanEdit(ServiceRequest request,
                                   UserAccount actor,
                                   RequestStatus nextStatus) {
        if (actor.getRole() == UserRole.EXECUTOR && request.getExecutor() != null
                && !Objects.equals(request.getExecutor().getId(), actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Заявку уже обрабатывает другой исполнитель");
        }
        if (actor.getRole() == UserRole.CLIENT) {
            if (!Objects.equals(request.getClient().getId(), actor.getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Клиент может изменять только свою заявку");
            }
            if (request.getStatus() != RequestStatus.NEW) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Клиент может изменять только новую заявку");
            }
            if (request.getStatus() != nextStatus) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Клиент не может менять статус заявки");
            }
        }
    }

    private boolean isAllowedTransition(RequestStatus current, RequestStatus next) {
        return (current == RequestStatus.NEW && next == RequestStatus.IN_PROGRESS)
                || (current == RequestStatus.IN_PROGRESS && next == RequestStatus.WAITING)
                || (current == RequestStatus.WAITING && next == RequestStatus.IN_PROGRESS)
                || (current == RequestStatus.IN_PROGRESS && next == RequestStatus.RESOLVED)
                || (current == RequestStatus.RESOLVED && next == RequestStatus.CLOSED);
    }

    private void copyTags(Set<String> tags, ServiceRequest request) {
        request.getTags().clear();
        if (tags != null) {
            tags.stream().map(String::trim).filter(tag -> !tag.isEmpty())
                    .forEach(request.getTags()::add);
        }
    }

    private ServiceRequest findRequest(UUID publicId) {
        return requests.findByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Заявка не найдена"));
    }

    private Category findRequestCategory(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Указанная категория не существует"));
    }

    private RequestNote findNote(UUID publicId, Long noteId) {
        return notes.findByIdAndRequest_PublicId(noteId, publicId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Заметка не найдена"));
    }

    Specification<ServiceRequest> buildSearchSpecification(RequestFilters filters) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filters.archived() != null) {
                predicates.add(builder.equal(root.get("archived"), filters.archived()));
            }
            if (filters.search() != null && !filters.search().isBlank()) {
                String search = "%" + escapeLike(filters.search().trim().toLowerCase()) + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("title")), search, '!'),
                        builder.like(builder.lower(root.get("description")), search, '!')
                ));
            }
            if (filters.categoryId() != null) {
                predicates.add(builder.equal(root.get("category").get("id"), filters.categoryId()));
            }
            if (filters.status() != null) {
                predicates.add(builder.equal(root.get("status"), filters.status()));
            }
            if (filters.booleanIndicator() != null) {
                predicates.add(builder.equal(
                        root.get("booleanIndicator"), filters.booleanIndicator()));
            }
            if (filters.computedIndicator() != null) {
                predicates.add(builder.equal(
                        root.get("computedIndicator"), filters.computedIndicator()));
            }
            if (filters.tag() != null && !filters.tag().isBlank()) {
                Join<ServiceRequest, String> tags = root.join("tags");
                predicates.add(builder.equal(tags, filters.tag().trim()));
                query.distinct(true);
            }
            if (filters.numericIndicator() != null) {
                BigDecimal value = filters.numericIndicator();
                NumericOperation operation = filters.numericOp() == null
                        ? NumericOperation.EQ
                        : filters.numericOp();
                switch (operation) {
                    case EQ -> predicates.add(builder.equal(root.get("numericIndicator"), value));
                    case GT -> predicates.add(builder.greaterThan(
                            root.get("numericIndicator"), value));
                    case GTE -> predicates.add(builder.greaterThanOrEqualTo(
                            root.get("numericIndicator"), value));
                    case LT -> predicates.add(builder.lessThan(root.get("numericIndicator"), value));
                    case LTE -> predicates.add(builder.lessThanOrEqualTo(
                            root.get("numericIndicator"), value));
                }
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Pageable createPageable(int page, int size, String sortBy, String direction) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "page не может быть отрицательным, size должен быть от 1 до 100");
        }
        return PageRequest.of(page, size, createSort(sortBy, direction));
    }

    private Sort createSort(String sortBy, String direction) {
        String field = switch (sortBy) {
            case "title" -> "title";
            case "priority" -> "priority";
            case "numericIndicator" -> "numericIndicator";
            case "createdAt" -> "createdAt";
            case "updatedAt" -> "updatedAt";
            case "requestNumber" -> "requestNumber";
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Недопустимое поле сортировки");
        };
        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "direction должен быть ASC или DESC");
        }
        return Sort.by(sortDirection, field);
    }

    private String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private String csvRow(List<String> cells) {
        return String.join(",", cells) + "\r\n";
    }

    private String csvCell(Object value, boolean protectFormula) {
        String cell = value == null ? "" : value.toString();
        if (protectFormula) {
            String firstMeaningfulCharacter = cell.stripLeading();
            if (!firstMeaningfulCharacter.isEmpty()
                    && "=+-@".indexOf(firstMeaningfulCharacter.charAt(0)) >= 0) {
                cell = "'" + cell;
            }
        }
        return "\"" + cell.replace("\"", "\"\"") + "\"";
    }

    private RequestNoteResponse toNoteResponse(RequestNote note) {
        UserAccount author = note.getAuthor();
        String authorName = author.getFullName() == null
                ? author.getUsername()
                : author.getFullName();
        return new RequestNoteResponse(
                note.getId(),
                note.getText(),
                author.getId(),
                authorName,
                note.getCreatedAt(),
                note.isPinned()
        );
    }

    private RequestResponse toResponse(ServiceRequest request) {
        return new RequestResponse(
                request.getPublicId(),
                request.getRequestNumber(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory().getId(),
                request.getCategory().getCode(),
                request.getCategory().getName(),
                request.getStatus(),
                request.getPriority(),
                request.getClient().getId(),
                request.getExecutor() == null ? null : request.getExecutor().getId(),
                request.getTakenAt(),
                request.getClosedAt(),
                request.getRating(),
                request.getNumericIndicator(),
                request.getBooleanIndicator(),
                request.getComputedIndicator(),
                Set.copyOf(request.getTags()),
                request.getCreatedAt(),
                request.getUpdatedAt(),
                request.getVersion(),
                request.isArchived()
        );
    }
}
