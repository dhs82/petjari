package org.example.petjari.batch.deal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.TransactionDealMapper;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.stereotype.Component;

@Component
public class TransactionDealUpsertWriter implements ItemWriter<TransactionDeal> {

  private final TransactionDealMapper mapper;

  public TransactionDealUpsertWriter(TransactionDealMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  public void write(Chunk<? extends TransactionDeal> chunk) {
    List<? extends TransactionDeal> items = chunk.getItems();
    for (TransactionDeal item : items) {
      mapper.upsert(toParams(item));
    }
  }

  private Map<String, Object> toParams(TransactionDeal deal) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("dealType", deal.getDealType());
    params.put("aptName", deal.getAptName());
    params.put("sigunguCd", deal.getSigunguCd());
    params.put("umdCd", deal.getUmdCd());
    params.put("umdName", deal.getUmdName());
    params.put("jibun", deal.getJibun());
    params.put("area", deal.getExclusiveAreaM2());
    params.put("floor", deal.getFloor());
    params.put("buildYear", deal.getBuildYear());
    params.put("dealAmount", deal.getDealAmount());
    params.put("monthlyRent", deal.getMonthlyRent());
    params.put("dealDate", deal.getDealDate());
    params.put("latitude", deal.getLatitude());
    params.put("longitude", deal.getLongitude());
    params.put("veterinary", deal.getScores() == null ? null : deal.getScores().veterinary());
    params.put("walkingParks", deal.getScores() == null ? null : deal.getScores().walkingParks());
    params.put(
        "dailyConvenience", deal.getScores() == null ? null : deal.getScores().dailyConvenience());
    params.put("petServices", deal.getScores() == null ? null : deal.getScores().petServices());
    params.put("transit", deal.getScores() == null ? null : deal.getScores().transit());
    params.put("total", deal.getTotalScore());
    params.put("grade", deal.getGrade());
    params.put("sourceHash", deal.getSourceHash());
    return params;
  }
}
