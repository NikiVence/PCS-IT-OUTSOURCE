package ru.mirea.project.backend.service;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.project.backend.repository.ReportingRepository;

@Service
@Transactional(readOnly = true)
public class ReportingService {
  private final ReportingRepository reports;

  public ReportingService(ReportingRepository reports) {
    this.reports = reports;
  }

  public Map<String, Object> summary() {
    return reports.summary();
  }

  public Map<String, Object> audit(
      String search, int page, int size, String sortBy, String direction) {
    return reports.audit(search, page, size, sortBy, direction);
  }
}
