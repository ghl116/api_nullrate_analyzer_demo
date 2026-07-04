package com.syb.gateway.aggregator;

import com.syb.gateway.model.FieldNullRateStat;
import com.syb.gateway.extractor.FieldOccurrence;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 空值率聚合器
 * 接收一个接口（apiCode）一天内所有交易记录的 FieldOccurrence 列表，
 * 按 fieldPath 聚合计算空值率。
 */
@Component
@Slf4j
public class NullRateAggregator {

    /**
     * 聚合一个接口一天的所有字段出现记录，生成统计结果
     *
     * @param apiCode        接口编码
     * @param statDate       统计日期
     * @param allOccurrences 所有交易记录的字段出现列表（已展平）
     * @return 统计结果列表
     */
    public List<FieldNullRateStat> aggregate(String apiCode, LocalDate statDate,
                                             List<FieldOccurrence> allOccurrences) {
        if (allOccurrences == null || allOccurrences.isEmpty()) {
            return new ArrayList<>();
        }

        // 按 fieldPath 分组统计
        Map<String, long[]> statsMap = new HashMap<>();
        // long[0] = totalCount, long[1] = nullCount
        for (FieldOccurrence occ : allOccurrences) {
            String fieldPath = occ.getFieldPath();
            if (fieldPath == null || fieldPath.isEmpty()) {
                continue;
            }
            long[] counts = statsMap.computeIfAbsent(fieldPath, k -> new long[2]);
            counts[0]++;
            if (occ.isNullValue()) {
                counts[1]++;
            }
        }

        // 组装结果
        List<FieldNullRateStat> results = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : statsMap.entrySet()) {
            long totalCount = entry.getValue()[0];
            long nullCount = entry.getValue()[1];

            // totalCount == 0 理论上不会发生，跳过
            if (totalCount == 0) {
                continue;
            }

            // 防御性校验：totalCount 超过 INT 上限时截断
            if (totalCount > Integer.MAX_VALUE) {
                log.warn("totalCount {} 超过 INT 上限，fieldPath={}，已截断为 Integer.MAX_VALUE", totalCount, entry.getKey());
                totalCount = Integer.MAX_VALUE;
            }
            if (nullCount > Integer.MAX_VALUE) {
                log.warn("nullCount {} 超过 INT 上限，fieldPath={}，已截断为 Integer.MAX_VALUE", nullCount, entry.getKey());
                nullCount = Integer.MAX_VALUE;
            }

            BigDecimal nullRate = BigDecimal.valueOf(nullCount)
                    .divide(BigDecimal.valueOf(totalCount), 4, RoundingMode.HALF_UP);

            FieldNullRateStat stat = new FieldNullRateStat();
            stat.setStatDate(statDate);
            stat.setApiCode(apiCode);
            stat.setFieldPath(entry.getKey());
            stat.setTotalCount((int) totalCount);
            stat.setNullCount((int) nullCount);
            stat.setNullRate(nullRate);

            results.add(stat);
        }

        return results;
    }
}
