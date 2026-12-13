package ru.mirea.project.backend.service;

import java.security.Principal;
import java.util.Map;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.domain.*;
import ru.mirea.project.backend.dto.*;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.security.*;

@Service
public class AccountAdministration {
  private final UserAccountRepository users;
  private final PasswordEncoder encoder;
  private final SessionService sessions;

  public AccountAdministration(
      UserAccountRepository users, PasswordEncoder encoder, SessionService sessions) {
    this.users = users;
    this.encoder = encoder;
    this.sessions = sessions;
  }

  public Map<String, Object> list(int page, int size) {
    var result =
        users.findAll(
            PageRequest.of(Math.max(0, page), Math.max(1, Math.min(100, size)), Sort.by("id")));
    return Map.of(
        "content",
        result.map(AccountResponse::from).getContent(),
        "totalElements",
        result.getTotalElements(),
        "totalPages",
        result.getTotalPages());
  }

  public AccountResponse create(AccountInput input) {
    PasswordPolicy.validate(input.temporaryPassword());
    var user =
        UserAccount.create(
            input.username().trim(),
            input.fullName().trim(),
            input.email().trim(),
            input.role(),
            encoder.encode(input.temporaryPassword()));
    user.updateProfile(
        user.getUsername(), user.getFullName(), user.getEmail(), user.getRole(), input.active());
    return AccountResponse.from(users.saveAndFlush(user));
  }

  @Transactional
  public AccountResponse update(Integer id, AccountInput input, Principal actor) {
    var user = find(id);
    if (user.getUsername().equals(actor.getName())
        && (!input.active() || input.role() != UserRole.ADMIN)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Нельзя отключить себя или снять свою роль администратора");
    }
    user.updateProfile(
        input.username().trim(),
        input.fullName().trim(),
        input.email().trim(),
        input.role(),
        input.active());
    sessions.revokeAll(id);
    return AccountResponse.from(users.saveAndFlush(user));
  }

  @Transactional
  public void reset(Integer id, String temporaryPassword) {
    PasswordPolicy.validate(temporaryPassword);
    var user = find(id);
    user.setPasswordHash(encoder.encode(temporaryPassword));
    user.setMustChangePassword(true);
    users.save(user);
    sessions.revokeAll(id);
  }

  private UserAccount find(int id) {
    return users
        .findById(id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пользователь не найден"));
  }
}
