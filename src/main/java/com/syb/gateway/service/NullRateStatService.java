package com.syb.gateway.service;

import com.syb.gateway.mapper.FieldNullRateStatMapper;
import com.syb.gateway.model.FieldNullRateStat;
import com.syb.gateway.model.NullRateStatVO;
import com.syb.gateway.model.NullRateStatVO.DailyStatVO;
import com.syb.gateway.model.NullRateStatVO.FieldStatVO;
import com.syb.gateway.job.NullRateStatJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

/**
 * 空值率统计业务服务
 */
@Service
@Slf4j
public class NullRateStatService {

    private final FieldNullRateStatMapper statMapper;
    private final NullRateStatJob statJob;
    private final Executor statTaskExecutor;

    /** 跟踪正在执行的统计任务，防止同一天同一接口重复触发 */
    private final ConcurrentHashMap<String, Boolean> runningTasks = new ConcurrentHashMap<>();

    public NullRateStatService(FieldNullRateStatMapper statMapper,
                                NullRateStatJob statJob,
                                @Qualifier("statTaskExecutor") Executor statTaskExecutor) {
        this.statMapper = statMapper;
        this.statJob = statJob;
        this.statTaskExecutor = statTaskExecutor;
    }

    /**
     * 查询空值率统计
     *
     * @param apiCode   接口编码
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 统计结果视图
     */
    public NullRateStatVO queryNullRateStat(String apiCode, LocalDate startDate, LocalDate endDate) {
        log.info("查询空值率统计，apiCode={}, startDate={}, endDate={}", apiCode, startDate, endDate);

        List<FieldNullRateStat> statList = statMapper.selectByApiCodeAndDateRange(apiCode, startDate, endDate);

        // 按 statDate 分组（保持降序）
        Map<LocalDate, List<FieldNullRateStat>> grouped = statList.stream()
                .collect(Collectors.groupingBy(
                        FieldNullRateStat::getStatDate,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<DailyStatVO> dailyList = new ArrayList<>();
        for (Map.Entry<LocalDate, List<FieldNullRateStat>> entry : grouped.entrySet()) {
            DailyStatVO daily = new DailyStatVO();
            daily.setStatDate(entry.getKey().toString());

            List<FieldStatVO> fieldStats = entry.getValue().stream().map(stat -> {
                FieldStatVO fieldVO = new FieldStatVO();
                fieldVO.setFieldPath(stat.getFieldPath());
                fieldVO.setTotalCount(stat.getTotalCount());
                fieldVO.setNullCount(stat.getNullCount());
                fieldVO.setNullRate(stat.getNullRate());
                return fieldVO;
            }).collect(Collectors.toList());

            daily.setFields(fieldStats);
            dailyList.add(daily);
        }

        NullRateStatVO vo = new NullRateStatVO();
        vo.setApiCode(apiCode);
        vo.setRecords(dailyList);
        return vo;
    }

    /**
     * 手动触发统计任务（异步执行，立即返回）
     *
     * @param statDate 统计日期，为空则默认昨天
     * @param apiCode  接口编码，为空则全量
     * @return 任务提交提示
     */
    public String triggerStat(String statDate, String apiCode) {
        LocalDate date;
        if (statDate == null || statDate.trim().isEmpty()) {
            date = LocalDate.now().minusDays(1);
        } else {
            date = LocalDate.parse(statDate);
        }

        String taskKey = date + "_" + (apiCode != null ? apiCode : "ALL");
        if (runningTasks.putIfAbsent(taskKey, Boolean.TRUE) != null) {
            return "该统计任务正在执行中，请勿重复触发";
        }

        log.info("手动触发统计任务，statDate={}, apiCode={}", date, apiCode == null ? "全量" : apiCode);

        final LocalDate finalDate = date;
        CompletableFuture.runAsync(() -> {
            try {
                statJob.executeStat(finalDate, apiCode);
            } catch (Exception e) {
                log.error("异步统计任务执行异常，statDate={}, apiCode={}", finalDate, apiCode, e);
            } finally {
                runningTasks.remove(taskKey);
            }
        }, statTaskExecutor);

        return "统计任务已提交，statDate=" + finalDate + ", apiCode=" + (apiCode == null ? "全量" : apiCode);
    }
}
