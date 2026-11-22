package ru.mirea.project.backend.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.mirea.project.backend.dto.*;
import ru.mirea.project.backend.service.AccountAdministration;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {
  private final AccountAdministration accounts;

  public AdminUserController(AccountAdministration accounts) {
    this.accounts = accounts;
  }

  public record Reset(@NotBlank String temporaryPassword) {}

  @GetMapping
  public Map<String, Object> list(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return accounts.list(page, size);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public AccountResponse create(@Valid @RequestBody AccountInput input) {
    return accounts.create(input);
  }

  @PutMapping("/{id}")
  public AccountResponse update(
      @PathVariable Integer id, @Valid @RequestBody AccountInput input, Principal actor) {
    return accounts.update(id, input, actor);
  }

  @PostMapping("/{id}/reset-password")
  public void reset(@PathVariable Integer id, @Valid @RequestBody Reset input) {
    accounts.reset(id, input.temporaryPassword());
  }
}
