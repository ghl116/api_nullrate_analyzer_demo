package com.syb.gateway.runner;

import com.syb.gateway.job.NullRateStatJob;
import com.syb.gateway.model.FieldNullRateStat;
import com.syb.gateway.mapper.FieldNullRateStatMapper;
import com.syb.gateway.service.NullRateStatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 命令行运行器，支持通过命令行参数触发统计任务
 */
@Component
@Slf4j
public class StatCommandLineRunner implements CommandLineRunner {

    private final NullRateStatJob statJob;
    private final NullRateStatService statService;
    private final FieldNullRateStatMapper statMapper;
    private final ConfigurableApplicationContext applicationContext;

    public StatCommandLineRunner(NullRateStatJob statJob,
                                  NullRateStatService statService,
                                  FieldNullRateStatMapper statMapper,
                                  ConfigurableApplicationContext applicationContext) {
        this.statJob = statJob;
        this.statService = statService;
        this.statMapper = statMapper;
        this.applicationContext = applicationContext;
    }

    @Override
    public void run(String... args) throws Exception {
        Map<String, String> params = parseArgs(args);
        String mode = params.getOrDefault("mode", "stat"); // 默认 stat

        try {
            switch (mode) {
                case "stat":
                    runStat(params);
                    break;
                case "query":
                    runQuery(params);
                    break;
                case "help":
                    printHelp();
                    break;
                default:
                    log.warn("未知模式: {}，使用默认统计模式", mode);
                    runStat(params);
                    break;
            }
        } finally {
            // 任务完成后关闭 Spring 上下文，释放所有线程池资源，确保进程退出
            log.info("任务执行完毕，正在关闭应用...");
            applicationContext.close();
        }
    }

    private void runStat(Map<String, String> params) {
        String statDate = params.get("stat-date");
        String apiCode = params.get("api-code");
        if (statDate == null) {
            // 默认为昨天
//            statDate = LocalDate.now().minusDays(1).toString();
            statDate = LocalDate.now().toString();
        }
        log.info("开始执行空值率统计，statDate={}, apiCode={}", statDate, apiCode);
        long start = System.currentTimeMillis();
        statJob.executeStat(LocalDate.parse(statDate), apiCode);
        long elapsed = System.currentTimeMillis() - start;
        log.info("空值率统计完成，耗时 {}ms", elapsed);
    }

    private void runQuery(Map<String, String> params) {
        String apiCode = params.get("api-code");
        String startDate = params.get("start-date");
        String endDate = params.get("end-date");

        if (apiCode == null || apiCode.trim().isEmpty()) {
            System.err.println("错误: --api-code 参数为必填项");
            printHelp();
            return;
        }
        if (startDate == null || endDate == null) {
            System.err.println("错误: --start-date 和 --end-date 参数为必填项");
            printHelp();
            return;
        }

        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);

        log.info("查询统计结果，apiCode={}, startDate={}, endDate={}", apiCode, startDate, endDate);
        List<FieldNullRateStat> results = statMapper.selectByApiCodeAndDateRange(apiCode, start, end);

        System.out.println("=== 空值率统计结果 ===");
        System.out.printf("接口编码: %s, 日期范围: %s ~ %s%n", apiCode, startDate, endDate);
        System.out.println("---------------------------------------------------");
        System.out.printf("%-12s %-30s %8s %8s %8s%n", "日期", "字段路径", "总数", "空值数", "空值率");
        System.out.println("---------------------------------------------------");

        for (FieldNullRateStat stat : results) {
            System.out.printf("%-12s %-30s %8d %8d %8.4f%n",
                    stat.getStatDate(),
                    stat.getFieldPath(),
                    stat.getTotalCount(),
                    stat.getNullCount(),
                    stat.getNullRate());
        }

        System.out.println("---------------------------------------------------");
        System.out.println("共 " + results.size() + " 条记录");
    }

    private void printHelp() {
        System.out.println("=== 网关JSON字段空值率统计工具 ===");
        System.out.println();
        System.out.println("用法:");
        System.out.println("  默认（全量统计）:  java -jar syb-gateway.jar");
        System.out.println("  指定接口统计:      java -jar syb-gateway.jar --api-code=order.query");
        System.out.println("  指定日期统计:      java -jar syb-gateway.jar --stat-date=2026-06-28");
        System.out.println("  指定接口+日期:     java -jar syb-gateway.jar --api-code=order.query --stat-date=2026-06-28");
        System.out.println("  查询统计结果:      java -jar syb-gateway.jar --mode=query --api-code=order.query --start-date=2026-06-28 --end-date=2026-06-28");
        System.out.println();
        System.out.println("参数说明:");
        System.out.println("  --mode        运行模式: stat(统计,默认) | query(查询结果) | help(帮助)");
        System.out.println("  --stat-date   统计日期，格式 yyyy-MM-dd，默认昨天");
        System.out.println("  --api-code    接口编码，不指定则处理全量接口");
        System.out.println("  --start-date  查询起始日期，格式 yyyy-MM-dd");
        System.out.println("  --end-date    查询结束日期，格式 yyyy-MM-dd");
        System.out.println();
        System.out.println("注意: 批处理模式请添加 --spring.main.web-application-type=none");
    }

    /**
     * 解析命令行参数，格式: --key=value
     */
    private Map<String, String> parseArgs(String[] args) {
        Map<String, String> params = new java.util.HashMap<>();
        if (args == null) {
            return params;
        }
        for (String arg : args) {
            if (arg.startsWith("--") && arg.contains("=")) {
                String key = arg.substring(2, arg.indexOf('='));
                String value = arg.substring(arg.indexOf('=') + 1);
                params.put(key, value);
            }
        }
        return params;
    }
}
