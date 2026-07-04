package com.syb.gateway.extractor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JsonFieldExtractor 单元测试
 */
class JsonFieldExtractorTest {

    private JsonFieldExtractor extractor;

    @BeforeEach
    void setUp() {
        extractor = new JsonFieldExtractor();
    }

    /**
     * 辅助方法：将结果列表转为 fieldPath → FieldOccurrence 的Map（方便查找）
     */
    private Map<String, FieldOccurrence> toMap(List<FieldOccurrence> list) {
        return list.stream().collect(Collectors.toMap(
                FieldOccurrence::getFieldPath,
                f -> f,
                (a, b) -> a // 重复key取第一个
        ));
    }

    /**
     * 辅助方法：获取指定路径的所有FieldOccurrence（处理数组中重复路径）
     */
    private List<FieldOccurrence> filterByPath(List<FieldOccurrence> list, String path) {
        return list.stream().filter(f -> f.getFieldPath().equals(path)).collect(Collectors.toList());
    }

    // ==================== 基础结构测试 ====================

    @Test
    void testFlatObject() {
        // {"code":"0","message":"ok","data":null} → 3个字段
        String json = "{\"code\":\"0\",\"message\":\"ok\",\"data\":null}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(3, result.size());
        Map<String, FieldOccurrence> map = toMap(result);

        // code: STRING, 非空, depth=0
        FieldOccurrence code = map.get("code");
        assertNotNull(code);
        assertFalse(code.isNullValue());
        assertEquals(0, code.getArrayDepth());
        assertEquals("STRING", code.getFieldType());

        // message: STRING, 非空, depth=0
        FieldOccurrence message = map.get("message");
        assertNotNull(message);
        assertFalse(message.isNullValue());
        assertEquals(0, message.getArrayDepth());
        assertEquals("STRING", message.getFieldType());

        // data: NULL, 空值, depth=0
        FieldOccurrence data = map.get("data");
        assertNotNull(data);
        assertTrue(data.isNullValue());
        assertEquals(0, data.getArrayDepth());
        assertEquals("NULL", data.getFieldType());
    }

    @Test
    void testNestedObject() {
        // {"data":{"name":"张三","age":30,"address":""}} → data(OBJECT) + 3个叶子 = 4个字段
        String json = "{\"data\":{\"name\":\"张三\",\"age\":30,\"address\":\"\"}}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(4, result.size());
        Map<String, FieldOccurrence> map = toMap(result);

        // data: OBJECT, 非空
        assertNotNull(map.get("data"));
        assertEquals("OBJECT", map.get("data").getFieldType());
        assertFalse(map.get("data").isNullValue());

        // data.name: STRING, 非空
        FieldOccurrence name = map.get("data.name");
        assertNotNull(name);
        assertFalse(name.isNullValue());
        assertEquals(0, name.getArrayDepth());
        assertEquals("STRING", name.getFieldType());

        // data.age: NUMBER, 非空
        FieldOccurrence age = map.get("data.age");
        assertNotNull(age);
        assertFalse(age.isNullValue());
        assertEquals(0, age.getArrayDepth());
        assertEquals("NUMBER", age.getFieldType());

        // data.address: STRING, 空值（空字符串）
        FieldOccurrence address = map.get("data.address");
        assertNotNull(address);
        assertTrue(address.isNullValue());
        assertEquals(0, address.getArrayDepth());
        assertEquals("STRING", address.getFieldType());
    }

    @Test
    void testArrayObject() {
        // {"items":[{"name":"A","price":100},{"name":null,"price":0}]}
        // → items(ARRAY) + items[].name x2 + items[].price x2 = 5个
        String json = "{\"items\":[{\"name\":\"A\",\"price\":100},{\"name\":null,\"price\":0}]}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(5, result.size());

        // items: ARRAY
        FieldOccurrence items = result.get(0);
        assertEquals("items", items.getFieldPath());
        assertEquals("ARRAY", items.getFieldType());
        assertFalse(items.isNullValue());
        assertEquals(0, items.getArrayDepth());

        // items[].name 出现2次
        List<FieldOccurrence> names = filterByPath(result, "items[].name");
        assertEquals(2, names.size());
        // 第一个：非空
        assertFalse(names.get(0).isNullValue());
        assertEquals(1, names.get(0).getArrayDepth());
        assertEquals("STRING", names.get(0).getFieldType());
        // 第二个：空值
        assertTrue(names.get(1).isNullValue());
        assertEquals(1, names.get(1).getArrayDepth());
        assertEquals("NULL", names.get(1).getFieldType());

        // items[].price 出现2次
        List<FieldOccurrence> prices = filterByPath(result, "items[].price");
        assertEquals(2, prices.size());
        assertFalse(prices.get(0).isNullValue());
        assertEquals(1, prices.get(0).getArrayDepth());
        assertEquals("NUMBER", prices.get(0).getFieldType());
        assertFalse(prices.get(1).isNullValue());
        assertEquals(1, prices.get(1).getArrayDepth());
        assertEquals("NUMBER", prices.get(1).getFieldType());
    }

    @Test
    void testDeepNestedArray() {
        // {"data":{"orders":[{"items":[{"sku":"S1","qty":null}]}]}}
        String json = "{\"data\":{\"orders\":[{\"items\":[{\"sku\":\"S1\",\"qty\":null}]}]}}";
        List<FieldOccurrence> result = extractor.extract(json);

        // data(OBJECT) + data.orders(ARRAY) + data.orders[].items(ARRAY)
        // + data.orders[].items[].sku + data.orders[].items[].qty = 5个
        assertEquals(5, result.size());

        Map<String, FieldOccurrence> map = toMap(result);

        // data: OBJECT
        assertEquals("OBJECT", map.get("data").getFieldType());
        assertEquals(0, map.get("data").getArrayDepth());

        // data.orders: ARRAY
        assertEquals("ARRAY", map.get("data.orders").getFieldType());
        assertEquals(0, map.get("data.orders").getArrayDepth());

        // data.orders[].items: ARRAY
        assertEquals("ARRAY", map.get("data.orders[].items").getFieldType());
        assertEquals(1, map.get("data.orders[].items").getArrayDepth());

        // data.orders[].items[].sku: STRING, 非空, depth=2
        FieldOccurrence sku = map.get("data.orders[].items[].sku");
        assertNotNull(sku);
        assertFalse(sku.isNullValue());
        assertEquals(2, sku.getArrayDepth());
        assertEquals("STRING", sku.getFieldType());

        // data.orders[].items[].qty: NULL, 空值, depth=2
        FieldOccurrence qty = map.get("data.orders[].items[].qty");
        assertNotNull(qty);
        assertTrue(qty.isNullValue());
        assertEquals(2, qty.getArrayDepth());
        assertEquals("NULL", qty.getFieldType());
    }

    // ==================== 边界场景测试 ====================

    @Test
    void testEmptyArray() {
        // {"list":[]} → 只有list字段（ARRAY），无子字段
        String json = "{\"list\":[]}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(1, result.size());
        FieldOccurrence list = result.get(0);
        assertEquals("list", list.getFieldPath());
        assertEquals("ARRAY", list.getFieldType());
        assertFalse(list.isNullValue());
        assertEquals(0, list.getArrayDepth());
    }

    @Test
    void testEmptyObject() {
        // {"data":{}} → 只有data字段（OBJECT），无子字段
        String json = "{\"data\":{}}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(1, result.size());
        FieldOccurrence data = result.get(0);
        assertEquals("data", data.getFieldPath());
        assertEquals("OBJECT", data.getFieldType());
        assertFalse(data.isNullValue());
        assertEquals(0, data.getArrayDepth());
    }

    @Test
    void testNullValue() {
        // {"field":null} → isNull=true
        String json = "{\"field\":null}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(1, result.size());
        FieldOccurrence field = result.get(0);
        assertEquals("field", field.getFieldPath());
        assertTrue(field.isNullValue());
        assertEquals("NULL", field.getFieldType());
        assertEquals(0, field.getArrayDepth());
    }

    @Test
    void testEmptyString() {
        // {"field":""} → isNull=true
        String json = "{\"field\":\"\"}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(1, result.size());
        FieldOccurrence field = result.get(0);
        assertEquals("field", field.getFieldPath());
        assertTrue(field.isNullValue());
        assertEquals("STRING", field.getFieldType());
    }

    @Test
    void testBlankString() {
        // {"field":"  "} → isNull=true（trim后为空）
        String json = "{\"field\":\"  \"}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(1, result.size());
        FieldOccurrence field = result.get(0);
        assertEquals("field", field.getFieldPath());
        assertTrue(field.isNullValue());
        assertEquals("STRING", field.getFieldType());
    }

    @Test
    void testZeroValue() {
        // {"field":0} → isNull=false
        String json = "{\"field\":0}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(1, result.size());
        FieldOccurrence field = result.get(0);
        assertEquals("field", field.getFieldPath());
        assertFalse(field.isNullValue());
        assertEquals("NUMBER", field.getFieldType());
    }

    @Test
    void testFalseValue() {
        // {"field":false} → isNull=false
        String json = "{\"field\":false}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(1, result.size());
        FieldOccurrence field = result.get(0);
        assertEquals("field", field.getFieldPath());
        assertFalse(field.isNullValue());
        assertEquals("BOOLEAN", field.getFieldType());
    }

    @Test
    void testEmptyStringInArray() {
        // {"list":["a","","c"]} → list(ARRAY) + 3个occurrence, 其中1个null
        String json = "{\"list\":[\"a\",\"\",\"c\"]}";
        List<FieldOccurrence> result = extractor.extract(json);

        assertEquals(4, result.size()); // list + 3个元素

        // list: ARRAY
        assertEquals("list", result.get(0).getFieldPath());
        assertEquals("ARRAY", result.get(0).getFieldType());

        // 3个 list[] 元素
        List<FieldOccurrence> elements = filterByPath(result, "list[]");
        assertEquals(3, elements.size());

        // "a" → 非空
        assertFalse(elements.get(0).isNullValue());
        assertEquals("STRING", elements.get(0).getFieldType());
        assertEquals(1, elements.get(0).getArrayDepth());

        // "" → 空值
        assertTrue(elements.get(1).isNullValue());
        assertEquals("STRING", elements.get(1).getFieldType());

        // "c" → 非空
        assertFalse(elements.get(2).isNullValue());
        assertEquals("STRING", elements.get(2).getFieldType());
    }

    // ==================== 异常场景测试 ====================

    @Test
    void testLargeJson() {
        // 超过1MB应抛异常
        StringBuilder sb = new StringBuilder("{\"data\":\"");
        // 生成超过1MB的字符串
        for (int i = 0; i < 1024 * 1024; i++) {
            sb.append('x');
        }
        sb.append("\"}");
        String largeJson = sb.toString();

        assertThrows(IllegalArgumentException.class, () -> extractor.extract(largeJson));
    }

    @Test
    void testInvalidJson() {
        // 非法JSON字符串应抛异常
        assertThrows(RuntimeException.class, () -> extractor.extract("{invalid json}"));
    }

    @Test
    void testNullInput() {
        // null输入应抛异常
        assertThrows(IllegalArgumentException.class, () -> extractor.extract((String) null));
    }

    @Test
    void testEmptyInput() {
        // 空字符串输入应抛异常
        assertThrows(IllegalArgumentException.class, () -> extractor.extract(""));
    }

    @Test
    void testDeepNesting() {
        // 超过20层嵌套应停止深入，不会抛异常
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 25; i++) {
            sb.append("{\"level").append(i).append("\":");
        }
        sb.append("\"deep\"");
        for (int i = 0; i < 25; i++) {
            sb.append("}");
        }
        String deepJson = sb.toString();

        // 不应抛异常，但嵌套超过20层后停止深入
        List<FieldOccurrence> result = extractor.extract(deepJson);
        assertNotNull(result);

        // 验证：能解析到的字段路径数应小于25（因为20层后停止）
        // 每层会记录一个OBJECT字段 + 最后一个是STRING叶子
        // 实际字段数 <= 20 + 1 (第20层停止，但第20层的key还是会被记录)
        assertTrue(result.size() <= 22, "嵌套超过20层应停止深入，字段数应有限。实际: " + result.size());
    }

    @Test
    void testMixedArrayAndObject() {
        // 混合结构完整测试
        String json = "{"
                + "\"code\":200,"
                + "\"data\":{"
                + "  \"users\":["
                + "    {\"name\":\"Alice\",\"tags\":[\"admin\",\"user\"],"
                + "     \"profile\":{\"email\":\"alice@test.com\",\"phone\":null}},"
                + "    {\"name\":\"Bob\",\"tags\":[],\"profile\":{\"email\":\"\",\"phone\":\"123\"}}"
                + "  ]"
                + "}"
                + "}";

        List<FieldOccurrence> result = extractor.extract(json);

        // code(NUMBER) + data(OBJECT) + data.users(ARRAY)
        // + users[0].name(STRING) + users[0].tags(ARRAY) + users[0].tags[](STRING) x2
        // + users[0].profile(OBJECT) + users[0].profile.email(STRING) + users[0].profile.phone(NULL)
        // + users[1].name(STRING) + users[1].tags(ARRAY) [空数组无子元素]
        // + users[1].profile(OBJECT) + users[1].profile.email(STRING,空) + users[1].profile.phone(STRING)
        // 总计: 1 + 1 + 1 + 1 + 1 + 2 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1 = 15

        assertEquals(15, result.size());

        Map<String, FieldOccurrence> map = toMap(result);

        // code: NUMBER
        assertEquals("NUMBER", map.get("code").getFieldType());
        assertFalse(map.get("code").isNullValue());

        // data: OBJECT
        assertEquals("OBJECT", map.get("data").getFieldType());

        // data.users: ARRAY
        assertEquals("ARRAY", map.get("data.users").getFieldType());
        assertEquals(0, map.get("data.users").getArrayDepth());

        // data.users[].name 出现2次
        List<FieldOccurrence> names = filterByPath(result, "data.users[].name");
        assertEquals(2, names.size());
        assertEquals(1, names.get(0).getArrayDepth());

        // data.users[].tags 出现2次（都是ARRAY）
        List<FieldOccurrence> tags = filterByPath(result, "data.users[].tags");
        assertEquals(2, tags.size());
        assertEquals("ARRAY", tags.get(0).getFieldType());
        assertEquals(1, tags.get(0).getArrayDepth());

        // data.users[].tags[] 出现2次（"admin"和"user"，来自第一个用户的tags）
        List<FieldOccurrence> tagElements = filterByPath(result, "data.users[].tags[]");
        assertEquals(2, tagElements.size());
        assertEquals(2, tagElements.get(0).getArrayDepth());
        assertFalse(tagElements.get(0).isNullValue());

        // data.users[].profile: OBJECT, 出现2次
        List<FieldOccurrence> profiles = filterByPath(result, "data.users[].profile");
        assertEquals(2, profiles.size());
        assertEquals("OBJECT", profiles.get(0).getFieldType());

        // data.users[].profile.email 出现2次
        List<FieldOccurrence> emails = filterByPath(result, "data.users[].profile.email");
        assertEquals(2, emails.size());
        assertFalse(emails.get(0).isNullValue()); // alice@test.com
        assertTrue(emails.get(1).isNullValue());   // "" → 空值

        // data.users[].profile.phone 出现2次
        List<FieldOccurrence> phones = filterByPath(result, "data.users[].profile.phone");
        assertEquals(2, phones.size());
        assertTrue(phones.get(0).isNullValue());    // null
        assertFalse(phones.get(1).isNullValue());   // "123"
    }

    @Test
    void testTopLevelArray() {
        // 顶层就是数组的情况: [{"id":1},{"id":2}]
        String json = "[{\"id\":1},{\"id\":2}]";
        List<FieldOccurrence> result = extractor.extract(json);

        // [] 路径下的 id 出现2次
        assertEquals(2, result.size());
        List<FieldOccurrence> ids = filterByPath(result, "[].id");
        assertEquals(2, ids.size());

        assertFalse(ids.get(0).isNullValue());
        assertEquals("NUMBER", ids.get(0).getFieldType());
        assertEquals(1, ids.get(0).getArrayDepth());

        assertFalse(ids.get(1).isNullValue());
        assertEquals("NUMBER", ids.get(1).getFieldType());
        assertEquals(1, ids.get(1).getArrayDepth());
    }
}
