package org.example.petjari.service;

import lombok.RequiredArgsConstructor;
import org.example.petjari.model.PetProfile;
import org.example.petjari.repository.PetProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PetProfileService {

  private final PetProfileRepository repository;

  @Transactional(readOnly = true)
  public PetProfile.Response get(long userId) {
    return repository.findByUserId(userId).orElseGet(PetProfile.Response::empty);
  }

  @Transactional
  public PetProfile.Response save(long userId, PetProfile.Request request) {
    repository.save(userId, request);
    return repository.findByUserId(userId).orElseThrow();
  }
}
