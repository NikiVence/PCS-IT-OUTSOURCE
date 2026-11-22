package ru.mirea.project.backend.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import ru.mirea.project.backend.service.ReportingService;

@RestController
public class AnalyticsController {
  private final ReportingService reports;

  public AnalyticsController(ReportingService reports) {
    this.reports = reports;
  }

  @GetMapping("/api/analytics/summary")
  public Map<String, Object> summary() {
    return reports.summary();
  }

  @GetMapping("/api/admin/audit")
  public Map<String, Object> audit(
      @RequestParam(defaultValue = "") String search,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "30") int size,
      @RequestParam(defaultValue = "created_at") String sortBy,
      @RequestParam(defaultValue = "DESC") String direction) {
    return reports.audit(search, page, size, sortBy, direction);
  }
}
