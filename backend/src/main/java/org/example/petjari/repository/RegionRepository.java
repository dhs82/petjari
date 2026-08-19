package org.example.petjari.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.example.petjari.model.Region;
import org.example.petjari.util.JsonSupport;
import org.springframework.stereotype.Repository;

@Repository
public class RegionRepository {
  private final List<Region> sidoList;
  private final List<Region> sigunguList;
  private final List<Region> emdList;
  private final Map<String, double[]> sigunguCoords;

  public RegionRepository() throws IOException {
    this.sidoList = loadRegionList("data/sido.json");
    this.sigunguList = loadRegionList("data/sigungu.json");
    this.emdList = loadRegionList("data/emd.json");
    this.sigunguCoords = loadSigunguCoords("data/sigungu-coords.json");
  }

  public List<Region> findSidoList() {
    return sidoList;
  }

  public List<Region> findSigunguBySido(String sidoCode) {
    return sigunguList.stream().filter(region -> region.getSido().equals(sidoCode)).toList();
  }

  public List<Region> findEmdBySigungu(String sigunguCode) {
    return emdList.stream().filter(region -> region.getSigungu().equals(sigunguCode)).toList();
  }

  public Map<String, double[]> findSigunguCoords() {
    return Collections.unmodifiableMap(sigunguCoords);
  }

  public double[] findSigunguCoord(String sigunguCode) {
    return sigunguCoords.get(sigunguCode);
  }

  private List<Region> loadRegionList(String resourcePath) throws IOException {
    try (InputStream inputStream = resourceStream(resourcePath)) {
      return JsonSupport.mapper().readValue(inputStream, new TypeReference<>() {});
    }
  }

  private Map<String, double[]> loadSigunguCoords(String resourcePath) throws IOException {
    Map<String, double[]> coords = new HashMap<>();
    try (InputStream inputStream = resourceStream(resourcePath)) {
      JsonNode root = JsonSupport.mapper().readTree(inputStream);
      root.fields()
          .forEachRemaining(
              entry -> {
                JsonNode value = entry.getValue();
                coords.put(
                    entry.getKey(),
                    new double[] {value.get(0).asDouble(), value.get(1).asDouble()});
              });
    }
    return coords;
  }

  private InputStream resourceStream(String resourcePath) {
    InputStream inputStream =
        Thread.currentThread().getContextClassLoader().getResourceAsStream(resourcePath);
    if (inputStream == null) {
      throw new IllegalArgumentException("Missing resource: " + resourcePath);
    }
    return inputStream;
  }
}
