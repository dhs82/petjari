package org.example.petjari.service;

import lombok.RequiredArgsConstructor;
import org.example.petjari.model.AdminStatistics;
import org.example.petjari.repository.AdminStatisticsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminStatisticsService {

  private final AdminStatisticsRepository adminStatisticsRepository;

  @Transactional(readOnly = true)
  public AdminStatistics.Dashboard findDashboard() {
    return adminStatisticsRepository.findDashboard();
  }
}
