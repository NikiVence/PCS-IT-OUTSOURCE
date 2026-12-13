package ru.mirea.project.backend.config;

import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.mirea.project.backend.domain.*;
import ru.mirea.project.backend.repository.*;

@Configuration
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataConfig {
  @Bean
  ApplicationRunner demoData(
      UserAccountRepository users,
      CategoryRepository categories,
      ServiceRequestRepository requests,
      PasswordEncoder encoder,
      @Value("${app.demo.admin-password}") String adminPassword,
      @Value("${app.demo.client-password}") String clientPassword,
      @Value("${app.demo.executor-password}") String executorPassword) {
    return args -> {
      var admin = demoUser(users, encoder, "demo_admin", UserRole.ADMIN, adminPassword);
      var client = demoUser(users, encoder, "demo_client", UserRole.CLIENT, clientPassword);
      demoUser(users, encoder, "demo_executor", UserRole.EXECUTOR, executorPassword);
      if (requests.count() == 0) {
        var refs = categories.findAll();
        String[] titles = {"Не работает VPN", "Настроить рабочую почту", "Проверить принтер"};
        for (int i = 0; i < titles.length; i++) {
          var request = new ServiceRequest();
          request.setTitle(titles[i]);
          request.setDescription(
              "Демонстрационная заявка для проверки интерфейса и работы поддержки");
          request.setClient(client);
          String categoryCode = new String[] {"NETWORK", "SOFTWARE", "HARDWARE"}[i];
          request.setCategory(
              refs.stream()
                  .filter(ref -> ref.getCode().equals(categoryCode))
                  .findFirst()
                  .orElseThrow());
          request.setStatus(RequestStatus.NEW);
          request.setPriority(i == 0 ? RequestPriority.HIGH : RequestPriority.MEDIUM);
          request.setNumericIndicator(BigDecimal.valueOf((i + 1) * 120));
          request.setBooleanIndicator(i == 0);
          request.getTags().add("демо");
          requests.saveAndFlush(request);
        }
      }
    };
  }

  private UserAccount demoUser(
      UserAccountRepository users,
      PasswordEncoder encoder,
      String username,
      UserRole role,
      String password) {
    return users
        .findByUsername(username)
        .orElseGet(
            () -> {
              ru.mirea.project.backend.security.PasswordPolicy.validate(password);
              var user =
                  UserAccount.create(
                      username,
                      "Демо · " + role.name(),
                      username + "@example.test",
                      role,
                      encoder.encode(password));
              user.setMustChangePassword(false);
              return users.saveAndFlush(user);
            });
  }
}
