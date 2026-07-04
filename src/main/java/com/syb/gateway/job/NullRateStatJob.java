package com.syb.gateway.job;

import com.syb.gateway.mapper.FieldNullRateStatMapper;
import com.syb.gateway.mapper.GatewayTransactionMapper;
import com.syb.gateway.mapper.StatTaskLogMapper;
import com.syb.gateway.model.FieldNullRateStat;
import com.syb.gateway.model.GatewayTransaction;
import com.syb.gateway.model.StatTaskLog;
import com.syb.gateway.extractor.FieldOccurrence;
import com.syb.gateway.extractor.JsonFieldExtractor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 空值率统计定时任务
 * 凌晨2点自动执行前一天的空值率统计
 */
@Component
@Slf4j
public class NullRateStatJob {

    private final GatewayTransactionMapper transactionMapper;
    private final FieldNullRateStatMapper statMapper;
    private final StatTaskLogMapper taskLogMapper;
    private final JsonFieldExtractor extractor;

    /** 并发处理线程池，核心数 = CPU核心数，最大线程数 = CPU核心数 * 2 */
    private static final int THREAD_POOL_SIZE = Runtime.getRuntime().availableProcessors();
    //private static final int THREAD_POOL_SIZE = 4;

    private final ExecutorService statExecutor = Executors.newFixedThreadPool(THREAD_POOL_SIZE,
        new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(0);
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "stat-worker-" + counter.incrementAndGet());
                t.setDaemon(true);
                return t;
            }
        });

    /** 任务状态常量 */
    private static final int TASK_STATUS_PENDING = 0;
    private static final int TASK_STATUS_RUNNING = 1;
    private static final int TASK_STATUS_SUCCESS = 2;
    private static final int TASK_STATUS_FAILED = 3;

    /** 10MB 报文大小限制 */
    private static final int MAX_RESPONSE_SIZE = 10 * 1024 * 1024;

    public NullRateStatJob(GatewayTransactionMapper transactionMapper,
                           FieldNullRateStatMapper statMapper,
                           StatTaskLogMapper taskLogMapper,
                           JsonFieldExtractor extractor) {
        this.transactionMapper = transactionMapper;
        this.statMapper = statMapper;
        this.taskLogMapper = taskLogMapper;
        this.extractor = extractor;
    }

    /**
     * 定时任务入口：统计前一天的数据
     */
//    @Scheduled(cron = "0 0 2 * * ?")
//    public void executeDailyStat() {
//        LocalDate yesterday = LocalDate.now().minusDays(1);
//        log.info("定时任务触发，开始统计日期: {}", yesterday);
//        executeStat(yesterday, null);
//    }

    /**
     * 指定日期执行统计（供手动触发和定时任务调用）
     *
     * @param statDate 统计日期
     * @param apiCode  指定接口编码，null 表示全量
     */
    /** 游标分页每批条数 */
    private static final int CURSOR_PAGE_SIZE = 10000;

    public void executeStat(LocalDate statDate, String apiCode) {
        log.info("开始执行空值率统计，statDate={}, apiCode={}", statDate, apiCode == null ? "全量" : apiCode);

        // 1. 创建任务日志记录（status=执行中）
        StatTaskLog taskLog = new StatTaskLog();
        taskLog.setStatDate(statDate);
        taskLog.setApiCode(apiCode);
        taskLog.setTaskStatus(TASK_STATUS_RUNNING);
        taskLog.setStartTime(LocalDateTime.now());
        taskLog.setProcessedCount(0);
        taskLog.setErrorCount(0);
        taskLog.setTotalRecords(0);
        taskLogMapper.insert(taskLog);

        LocalDateTime startTime = statDate.atStartOfDay();
        LocalDateTime endTime = statDate.plusDays(1).atStartOfDay();
        AtomicInteger totalProcessed = new AtomicInteger(0);
        AtomicInteger totalErrors = new AtomicInteger(0);

        try {
            // 2. 获取接口列表
            List<String> apiCodes;
            if (apiCode != null) {
                apiCodes = new ArrayList<>();
                apiCodes.add(apiCode);
            } else {
                apiCodes = transactionMapper.selectDistinctApiCodes(startTime, endTime);
            }

            if (apiCodes == null || apiCodes.isEmpty()) {
                log.info("日期 {} 无交易数据，跳过统计", statDate);
                taskLog.setTaskStatus(TASK_STATUS_SUCCESS);
                taskLog.setEndTime(LocalDateTime.now());
                taskLog.setTotalRecords(0);
                taskLogMapper.updateById(taskLog);
                return;
            }

            log.info("共发现 {} 个接口需要处理，线程池大小: {}", apiCodes.size(), THREAD_POOL_SIZE);

            // 3. 清空该日期的旧统计结果
            int deleted = statMapper.deleteByStatDate(statDate);
            log.info("已清空 stat_date={} 的旧统计结果 {} 条", statDate, deleted);

            // 提交所有接口任务到线程池
            List<Future<?>> futures = new ArrayList<>();
            for (String currentApiCode : apiCodes) {
                Future<?> future = statExecutor.submit(() -> {
                    int count = transactionMapper.countByApiCodeAndTimeRange(currentApiCode, startTime, endTime);
                    log.info("开始处理接口: {} (约 {} 条记录)", currentApiCode, count);

                    int[] result = processApiTransactionsPaged(currentApiCode, startTime, endTime, statDate);

                    int processed = totalProcessed.addAndGet(result[0]);
                    int errors = totalErrors.addAndGet(result[1]);
                    log.info("接口 {} 处理完成，本次处理: {} 条，错误: {} 条，累计进度: {}/{}",
                            currentApiCode, result[0], result[1], processed, processed + errors);
                });
                futures.add(future);
            }

            // 等待所有任务完成
            for (Future<?> future : futures) {
                try {
                    future.get(); // 阻塞等待，也能捕获子线程异常
                } catch (ExecutionException e) {
                    log.error("接口处理任务异常", e.getCause());
                }
            }

            // 4. 更新任务日志（成功）
            taskLog.setTaskStatus(TASK_STATUS_SUCCESS);
            taskLog.setTotalRecords(totalProcessed.get() + totalErrors.get());
            taskLog.setProcessedCount(totalProcessed.get());
            taskLog.setErrorCount(totalErrors.get());
            taskLog.setEndTime(LocalDateTime.now());
            taskLogMapper.updateById(taskLog);

            log.info("空值率统计完成，statDate={}, 总处理: {}, 总错误: {}, 耗时: {}ms",
                    statDate, totalProcessed.get(), totalErrors.get(),
                    java.time.Duration.between(taskLog.getStartTime(), taskLog.getEndTime()).toMillis());

        } catch (Exception e) {
            log.error("空值率统计异常，statDate={}", statDate, e);
            try {
                taskLog.setTaskStatus(TASK_STATUS_FAILED);
                taskLog.setErrorMsg(truncateErrorMsg(e.getMessage()));
                taskLog.setEndTime(LocalDateTime.now());
                taskLog.setTotalRecords(totalProcessed.get() + totalErrors.get());
                taskLog.setProcessedCount(totalProcessed.get());
                taskLog.setErrorCount(totalErrors.get());
                taskLogMapper.updateById(taskLog);
            } catch (Exception updateEx) {
                log.error("更新任务日志失败，taskLogId={}", taskLog.getId(), updateEx);
            }
        }
    }

    /**
     * 游标分页处理单个接口的交易流水（避免一次性加载全量数据导致 OOM）
     *
     * @param apiCode   接口编码
     * @param startTime 开始时间（含）
     * @param endTime   结束时间（不含）
     * @param statDate  统计日期
     * @return int[]{processedCount, errorCount}
     */
    private int[] processApiTransactionsPaged(String apiCode, LocalDateTime startTime,
                                               LocalDateTime endTime, LocalDate statDate) {
        int processedCount = 0;
        int errorCount = 0;
        long lastId = 0;

        // 直接 HashMap 累加：fieldPath → long[]{totalCount, nullCount}
        Map<String, long[]> statsMap = new HashMap<>();

        while (true) {
            List<GatewayTransaction> page = transactionMapper.selectByApiCodeAndTimeRange(
                    apiCode, startTime, endTime, lastId, CURSOR_PAGE_SIZE);
            if (page == null || page.isEmpty()) {
                break;
            }

            for (GatewayTransaction tx : page) {
                String responseBody = tx.getResponseBody();

                if (responseBody == null) {
                    processedCount++;
                    continue;
                }

                if (responseBody.length() > MAX_RESPONSE_SIZE) {
                    log.warn("接口 {} 请求 {} 的报文过大（{}字节），跳过",
                            apiCode, tx.getRequestId(), responseBody.length());
                    processedCount++;
                    continue;
                }

                try {
                    List<FieldOccurrence> occurrences = extractor.extract(responseBody);
                    // 直接累加到 HashMap
                    for (FieldOccurrence occ : occurrences) {
                        String fieldPath = occ.getFieldPath();
                        if (fieldPath == null || fieldPath.isEmpty()) continue;
                        long[] counts = statsMap.computeIfAbsent(fieldPath, k -> new long[2]);
                        counts[0]++;
                        if (occ.isNullValue()) {
                            counts[1]++;
                        }
                    }
                    processedCount++;
                } catch (Exception e) {
                    errorCount++;
                    log.warn("接口 {} 请求 {} JSON解析失败: {}", apiCode, tx.getRequestId(), e.getMessage());
                }
            }

            lastId = page.get(page.size() - 1).getId();

            if (page.size() < CURSOR_PAGE_SIZE) {
                break;
            }
        }

        // HashMap 转结果列表
        List<FieldNullRateStat> results = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : statsMap.entrySet()) {
            long totalCount = entry.getValue()[0];
            long nullCount = entry.getValue()[1];

            if (totalCount == 0) continue;

            // 防御性校验
            if (totalCount > Integer.MAX_VALUE) {
                log.warn("totalCount {} 超过 INT 上限，fieldPath={}，已截断", totalCount, entry.getKey());
                totalCount = Integer.MAX_VALUE;
            }
            if (nullCount > Integer.MAX_VALUE) {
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

        // 批量写入（普通 INSERT，已提前清空旧数据）
        if (!results.isEmpty()) {
            int insertBatchSize = 1000;
            for (int i = 0; i < results.size(); i += insertBatchSize) {
                int toIndex = Math.min(i + insertBatchSize, results.size());
                statMapper.batchInsert(results.subList(i, toIndex));
            }
            log.info("接口 {} 统计完成，写入 {} 条结果", apiCode, results.size());
        } else {
            log.info("接口 {} 无有效数据产生统计结果", apiCode);
        }

        return new int[]{processedCount, errorCount};
    }



    /**
     * 截断错误信息，避免超长
     */
    private String truncateErrorMsg(String msg) {
        if (msg == null) {
            return "未知错误";
        }
        return msg.length() > 500 ? msg.substring(0, 500) : msg;
    }
}
