package org.example.petjari.service;

import java.util.Optional;

public interface AddressGeocodingService {

  Optional<Coordinates> findCoordinates(String address);

  record Coordinates(double latitude, double longitude) {}
}
