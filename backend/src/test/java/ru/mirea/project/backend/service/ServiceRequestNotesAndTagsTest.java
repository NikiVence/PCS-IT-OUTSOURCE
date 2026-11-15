package ru.mirea.project.backend.service;

import org.junit.jupiter.api.Test;
import ru.mirea.project.backend.domain.Category;
import ru.mirea.project.backend.domain.RequestNote;
import ru.mirea.project.backend.domain.RequestStatus;
import ru.mirea.project.backend.domain.ServiceRequest;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.domain.UserRole;
import ru.mirea.project.backend.dto.request.CreateNoteRequest;
import ru.mirea.project.backend.repository.CategoryRepository;
import ru.mirea.project.backend.repository.RequestNoteRepository;
import ru.mirea.project.backend.repository.ServiceRequestRepository;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ServiceRequestNotesAndTagsTest {

    private final ServiceRequestRepository requests = mock(ServiceRequestRepository.class);
    private final RequestNoteRepository notes = mock(RequestNoteRepository.class);
    private final ServiceRequestService service = new ServiceRequestService(
            requests, mock(CategoryRepository.class), notes);

    @Test
    void createsAndListsNoteUsingCurrentUserAsAuthor() {
        UUID publicId = UUID.randomUUID();
        ServiceRequest request = request(publicId);
        UserAccount author = mock(UserAccount.class);
        when(author.getId()).thenReturn(9);
        when(author.getFullName()).thenReturn("Иван");
        when(requests.findByPublicId(publicId)).thenReturn(Optional.of(request));
        when(notes.saveAndFlush(any(RequestNote.class))).thenAnswer(call -> call.getArgument(0));

        var created = service.addNote(publicId, new CreateNoteRequest("  Нужна помощь  "), author);
        var savedNote = org.mockito.ArgumentCaptor.forClass(RequestNote.class);
        verify(notes).saveAndFlush(savedNote.capture());
        when(notes.findAllByRequest_PublicIdOrderByPinnedDescCreatedAtAsc(publicId))
                .thenReturn(java.util.List.of(savedNote.getValue()));

        var listed = service.getNotes(publicId);

        assertEquals("Нужна помощь", created.text());
        assertEquals(9, created.authorId());
        assertEquals(1, listed.size());
        assertEquals("Иван", listed.get(0).authorName());
    }

    @Test
    void pinsNote() {
        UUID publicId = UUID.randomUUID();
        RequestNote note = new RequestNote();
        note.setRequest(request(publicId));
        UserAccount author = mock(UserAccount.class);
        when(author.getId()).thenReturn(9);
        when(author.getFullName()).thenReturn("Иван");
        note.setAuthor(author);
        when(notes.findByIdAndRequest_PublicId(1L, publicId)).thenReturn(Optional.of(note));
        when(notes.saveAndFlush(note)).thenReturn(note);

        var result = service.setNotePinned(publicId, 1L, true);

        assertTrue(result.pinned());
        verify(notes).saveAndFlush(note);
    }

    @Test
    void addsTagWithoutDuplicatesAndCanReadIt() {
        UUID publicId = UUID.randomUUID();
        UserAccount client = mock(UserAccount.class);
        when(client.getId()).thenReturn(9);
        when(client.getRole()).thenReturn(UserRole.CLIENT);
        ServiceRequest request = request(publicId, client);
        when(requests.findByPublicId(publicId)).thenReturn(Optional.of(request));
        when(requests.saveAndFlush(request)).thenReturn(request);

        service.addTag(publicId, "urgent", client);
        Set<String> result = service.addTag(publicId, "urgent", client);

        assertEquals(Set.of("urgent"), result);
        assertEquals(Set.of("urgent"), service.getTags(publicId));
        assertEquals(Set.of(), service.removeTag(publicId, " urgent ", client));
        verify(requests, org.mockito.Mockito.times(3)).saveAndFlush(request);
    }

    private ServiceRequest request(UUID publicId) {
        return request(publicId, mock(UserAccount.class));
    }

    private ServiceRequest request(UUID publicId, UserAccount client) {
        ServiceRequest request = new ServiceRequest();
        request.setCategory(new Category());
        request.setTitle("Заявка");
        request.setStatus(RequestStatus.NEW);
        request.setClient(client);
        return request;
    }

}
