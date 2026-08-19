package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReportMapper {

  Long countByReporterAndProperty(
      @Param("reporterUserId") long reporterUserId, @Param("propertyId") long propertyId);

  List<Map<String, Object>> findAdminReports(@Param("status") String status);

  List<Map<String, Object>> findCommunityReports();

  int addPropertyReport(
      @Param("reporterUserId") long reporterUserId,
      @Param("propertyId") long propertyId,
      @Param("reportType") String reportType,
      @Param("reason") String reason);

  int updateAdminStatus(
      @Param("reportId") long reportId,
      @Param("adminUserId") long adminUserId,
      @Param("status") String status,
      @Param("resultMessage") String resultMessage);
}
