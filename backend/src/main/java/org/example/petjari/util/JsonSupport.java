package org.example.petjari.util;

import com.fasterxml.jackson.databind.ObjectMapper;

public final class JsonSupport {
  private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

  private JsonSupport() {}

  public static ObjectMapper mapper() {
    return MAPPER;
  }
}
