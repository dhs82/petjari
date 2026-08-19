package org.example.petjari.model;

/** 매물 반경 내 펫 생활 시설 개수(점수 산정 입력). */
public record FacilityCounts(
    int veterinary, int walkingParks, int dailyConvenience, int petServices, int transit) {}
