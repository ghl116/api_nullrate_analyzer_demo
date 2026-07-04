package com.syb.gateway.extractor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON字段提取器
 * 使用 Jackson Tree Model（JsonNode）递归遍历 JSON 树，
 * 提取所有字段路径、空值状态、数组深度和字段类型。
 */
@Component
public class JsonFieldExtractor {

    private static final Logger log = LoggerFactory.getLogger(JsonFieldExtractor.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** JSON字符串最大允许大小：1MB */
    private static final int MAX_RESPONSE_SIZE = 1024 * 1024;

    /** 单报文最大字段数 */
    private static final int MAX_FIELD_COUNT = 500;

    /** 最大嵌套层级 */
    private static final int MAX_DEPTH = 20;

    /**
     * 从JSON字符串中提取所有字段及其空值状态
     *
     * @param jsonString JSON字符串
     * @return 字段出现记录列表
     * @throws IllegalArgumentException 当JSON字符串超过1MB或为空时
     * @throws RuntimeException         当JSON解析失败时
     */
    public List<FieldOccurrence> extract(String jsonString) {
        // 入参校验
        if (jsonString == null || jsonString.trim().isEmpty()) {
            throw new IllegalArgumentException("JSON字符串不能为空");
        }
        if (jsonString.length() > MAX_RESPONSE_SIZE) {
            throw new IllegalArgumentException(
                    "JSON字符串超过最大允许大小（" + MAX_RESPONSE_SIZE + " 字节），实际大小：" + jsonString.length());
        }

        // 解析JSON
        JsonNode root;
        try {
            root = MAPPER.readTree(jsonString);
        } catch (Exception e) {
            String preview = jsonString.length() > 200 ? jsonString.substring(0, 200) + "..." : jsonString;
            throw new RuntimeException("JSON解析失败，原始字符串前200字符: " + preview, e);
        }

        return extract(root);
    }

    /**
     * 从JsonNode中提取所有字段（公共入口）
     *
     * @param root JSON根节点
     * @return 字段出现记录列表
     */
    public List<FieldOccurrence> extract(JsonNode root) {
        List<FieldOccurrence> results = new ArrayList<>();
        if (root == null) {
            return results;
        }
        traverse(root, "", 0, 0, results);
        return results;
    }

    /**
     * 递归遍历JSON树
     *
     * @param node       当前节点
     * @param currentPath 当前字段路径
     * @param arrayDepth  数组嵌套深度
     * @param depth       当前嵌套层级
     * @param results     结果列表
     */
    private void traverse(JsonNode node, String currentPath, int arrayDepth, int depth,
                          List<FieldOccurrence> results) {
        // 嵌套层级检查
        if (depth > MAX_DEPTH) {
            log.warn("JSON嵌套层级超过{}层，停止深入。当前路径: {}", MAX_DEPTH, currentPath);
            return;
        }

        // 字段数上限检查
        if (results.size() >= MAX_FIELD_COUNT) {
            log.warn("字段数已达上限{}，停止遍历。当前路径: {}", MAX_FIELD_COUNT, currentPath);
            return;
        }

        if (node == null || node instanceof MissingNode) {
            return;
        }

        if (node instanceof ObjectNode) {
            // 对象节点：遍历所有子字段
            node.fields().forEachRemaining(entry -> {
                if (results.size() >= MAX_FIELD_COUNT) {
                    log.warn("字段数已达上限{}，停止遍历。", MAX_FIELD_COUNT);
                    return;
                }
                String key = entry.getKey();
                JsonNode value = entry.getValue();
                String newPath = currentPath.isEmpty() ? key : currentPath + "." + key;
                processNode(value, newPath, arrayDepth, depth, results);
            });
        } else if (node instanceof ArrayNode) {
            // 顶层或嵌套数组：不记录数组字段本身（由父节点记录），直接遍历元素
            for (JsonNode element : node) {
                if (results.size() >= MAX_FIELD_COUNT) {
                    log.warn("字段数已达上限{}，停止遍历。", MAX_FIELD_COUNT);
                    break;
                }
                traverse(element, currentPath + "[]", arrayDepth + 1, depth + 1, results);
            }
        } else {
            // 数组中的原始值元素（string, number, boolean, null）
            if (!currentPath.isEmpty() && currentPath.endsWith("[]")) {
                boolean isNull = checkNull(node);
                String type = inferType(node);
                results.add(FieldOccurrence.builder()
                        .fieldPath(currentPath)
                        .nullValue(isNull)
                        .arrayDepth(arrayDepth)
                        .fieldType(type)
                        .build());
            }
        }
    }

    /**
     * 处理单个字段节点
     */
    private void processNode(JsonNode value, String path, int arrayDepth, int depth,
                             List<FieldOccurrence> results) {
        if (results.size() >= MAX_FIELD_COUNT) {
            log.warn("字段数已达上限{}，停止遍历。", MAX_FIELD_COUNT);
            return;
        }

        if (value instanceof ObjectNode) {
            // 对象字段：记录该对象字段，然后继续深入
            results.add(FieldOccurrence.builder()
                    .fieldPath(path)
                    .nullValue(false)
                    .arrayDepth(arrayDepth)
                    .fieldType("OBJECT")
                    .build());
            traverse(value, path, arrayDepth, depth + 1, results);
        } else if (value instanceof ArrayNode) {
            // 数组字段：记录数组字段本身
            results.add(FieldOccurrence.builder()
                    .fieldPath(path)
                    .nullValue(false)
                    .arrayDepth(arrayDepth)
                    .fieldType("ARRAY")
                    .build());
            // 遍历数组元素
            ArrayNode arrayNode = (ArrayNode) value;
            for (JsonNode element : arrayNode) {
                if (results.size() >= MAX_FIELD_COUNT) {
                    log.warn("字段数已达上限{}，停止遍历。", MAX_FIELD_COUNT);
                    break;
                }
                traverse(element, path + "[]", arrayDepth + 1, depth + 1, results);
            }
        } else {
            // 叶子节点（string, number, boolean, null）
            boolean isNull = checkNull(value);
            String type = inferType(value);
            results.add(FieldOccurrence.builder()
                    .fieldPath(path)
                    .nullValue(isNull)
                    .arrayDepth(arrayDepth)
                    .fieldType(type)
                    .build());
        }
    }

    /**
     * 判断节点是否为空值
     * - null节点 → true
     * - 文本节点且去除空格后为空 → true
     * - MissingNode → true
     */
    private boolean checkNull(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return true;
        }
        if (node.isTextual() && node.textValue().trim().isEmpty()) {
            return true;
        }
        return false;
    }

    /**
     * 推断节点类型
     */
    private String inferType(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return "NULL";
        }
        if (node.isTextual()) {
            return "STRING";
        }
        if (node.isNumber()) {
            return "NUMBER";
        }
        if (node.isBoolean()) {
            return "BOOLEAN";
        }
        if (node.isArray()) {
            return "ARRAY";
        }
        if (node.isObject()) {
            return "OBJECT";
        }
        return "UNKNOWN";
    }
}
