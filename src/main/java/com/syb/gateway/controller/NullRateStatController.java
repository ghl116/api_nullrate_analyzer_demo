package com.syb.gateway.controller;

import com.syb.gateway.model.GatewayResponse;
import com.syb.gateway.model.NullRateStatVO;
import com.syb.gateway.service.NullRateStatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * 空值率统计 REST 控制器
 */
@RestController
@RequestMapping("/api/stat")
@Slf4j
public class NullRateStatController {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final NullRateStatService statService;

    public NullRateStatController(NullRateStatService statService) {
        this.statService = statService;
    }

    /**
     * 查询空值率统计
     * GET /api/stat/null-rate?apiCode=xxx&startDate=2026-06-01&endDate=2026-06-28
     */
    @GetMapping("/null-rate")
    public GatewayResponse<NullRateStatVO> queryNullRate(@RequestParam String apiCode,
                                                          @RequestParam String startDate,
                                                          @RequestParam String endDate) {
        try {
            if (apiCode == null || apiCode.trim().isEmpty()) {
                return GatewayResponse.error("400", "apiCode 不能为空");
            }
            LocalDate start = parseDate(startDate, "startDate");
            LocalDate end = parseDate(endDate, "endDate");

            if (start.isAfter(end)) {
                return GatewayResponse.error("400", "startDate 不能晚于 endDate");
            }
            if (ChronoUnit.DAYS.between(start, end) > 90) {
                return GatewayResponse.error("400", "日期跨度不能超过 90 天");
            }

            NullRateStatVO result = statService.queryNullRateStat(apiCode, start, end);
            return GatewayResponse.success(result);
        } catch (IllegalArgumentException e) {
            log.warn("查询空值率参数错误: {}", e.getMessage());
            return GatewayResponse.error("400", e.getMessage());
        } catch (Exception e) {
            log.error("查询空值率统计异常", e);
            return GatewayResponse.error("500", "服务内部错误");
        }
    }

    /**
     * 手动触发统计任务
     * POST /api/stat/trigger
     */
    @PostMapping("/trigger")
    public GatewayResponse<String> triggerStat(@RequestBody(required = false) StatTriggerRequest request) {
        try {
            String statDate = (request != null) ? request.getStatDate() : null;
            String apiCode = (request != null) ? request.getApiCode() : null;

            // 日期格式校验
            if (statDate != null && !statDate.trim().isEmpty()) {
                parseDate(statDate, "statDate");
            }

            String message = statService.triggerStat(statDate, apiCode);
            return GatewayResponse.success(message);
        } catch (IllegalArgumentException e) {
            log.warn("触发统计任务参数错误: {}", e.getMessage());
            return GatewayResponse.error("400", e.getMessage());
        } catch (Exception e) {
            log.error("触发统计任务异常", e);
            return GatewayResponse.error("500", "服务内部错误");
        }
    }

    /**
     * 解析日期字符串，格式必须为 yyyy-MM-dd
     */
    private LocalDate parseDate(String dateStr, String paramName) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            throw new IllegalArgumentException(paramName + " 不能为空");
        }
        try {
            return LocalDate.parse(dateStr, DATE_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(paramName + " 日期格式不正确，应为 yyyy-MM-dd");
        }
    }
}
