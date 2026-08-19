package org.example.petjari.mapper;

import java.sql.Date;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AdminStatisticsMapper {

  Map<String, Object> findKpiCounts();

  List<Map<String, Object>> findUserRoleBreakdown();

  List<Map<String, Object>> findUserStatusBreakdown();

  List<Map<String, Object>> findPropertyStatusBreakdown();

  List<Map<String, Object>> findPropertyTypeBreakdown();

  List<Map<String, Object>> findTradeTypeBreakdown();

  List<Map<String, Object>> findReportStatusBreakdown();

  List<Map<String, Object>> findReportTypeBreakdown();

  List<Map<String, Object>> findOfferStatusBreakdown();

  List<Map<String, Object>> findPetFitScoreDistribution();

  Map<String, Object> findPetPolicyCoverage();

  List<Map<String, Object>> findDailyUsers(@Param("startDate") Date startDate);

  List<Map<String, Object>> findDailyProperties(@Param("startDate") Date startDate);

  List<Map<String, Object>> findDailyReports(@Param("startDate") Date startDate);

  List<Map<String, Object>> findDailyReviews(@Param("startDate") Date startDate);

  List<Map<String, Object>> findDailyOffers(@Param("startDate") Date startDate);

  List<Map<String, Object>> findTopRegions();

  List<Map<String, Object>> findTopAgents();

  List<Map<String, Object>> findOpenReportCreatedAts();
}
