package ru.mirea.project.backend.controller;

import java.io.IOException;
import java.security.Principal;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.service.CsvImportService;

@RestController
@RequestMapping("/api/requests/import")
public class CsvImportController {
  private final CsvImportService service;
  private final UserAccountRepository users;

  public CsvImportController(CsvImportService service, UserAccountRepository users) {
    this.service = service;
    this.users = users;
  }

  public record Apply(
      @jakarta.validation.constraints.NotNull UUID previewId,
      @jakarta.validation.constraints.NotBlank String mode) {}

  @PostMapping("/preview")
  public Map<String, Object> preview(@RequestParam MultipartFile file, Principal principal)
      throws IOException {
    return service.preview(
        file.getBytes(), users.findByUsername(principal.getName()).orElseThrow().getId());
  }

  @PostMapping("/apply")
  public Map<String, Object> apply(
      @jakarta.validation.Valid @RequestBody Apply input, Principal principal) {
    return service.apply(
        input.previewId(),
        input.mode(),
        users.findByUsername(principal.getName()).orElseThrow().getId());
  }
}
