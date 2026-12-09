package com.csu.loop.common.util;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 统一 Jackson 配置（P-02-07）。
 *
 * <p>时间格式 yyyy-MM-dd HH:mm:ss；不序列化 null；Long 转字符串，避免前端
 * JavaScript 精度丢失。业务代码不要各自 new ObjectMapper。</p>
 */
public final class JsonUtil {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final ObjectMapper MAPPER = createMapper();

    private JsonUtil() {
    }

    public static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("JSON 序列化失败", exception);
        }
    }

    public static <T> T parse(String json, Class<T> type) {
        try {
            return MAPPER.readValue(json, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("JSON 反序列化失败", exception);
        }
    }

    private static ObjectMapper createMapper() {
        ObjectMapper mapper = new ObjectMapper();
        SimpleModule javaTime = new SimpleModule("java-time");
        javaTime.addSerializer(LocalDateTime.class, dateTimeSerializer());
        javaTime.addSerializer(LocalDate.class, dateSerializer());
        javaTime.addSerializer(LocalTime.class, timeSerializer());
        javaTime.addDeserializer(LocalDateTime.class, dateTimeDeserializer());
        javaTime.addDeserializer(LocalDate.class, dateDeserializer());
        javaTime.addDeserializer(LocalTime.class, timeDeserializer());
        mapper.registerModule(javaTime);

        SimpleModule longAsText = new SimpleModule("long-as-text");
        longAsText.addSerializer(Long.class, ToStringSerializer.instance);
        longAsText.addSerializer(Long.TYPE, ToStringSerializer.instance);
        mapper.registerModule(longAsText);

        mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        mapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return mapper;
    }

    private static JsonSerializer<LocalDateTime> dateTimeSerializer() {
        return new JsonSerializer<LocalDateTime>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator generator,
                                  SerializerProvider serializers) throws java.io.IOException {
                generator.writeString(value.format(DATE_TIME));
            }
        };
    }

    private static JsonSerializer<LocalDate> dateSerializer() {
        return new JsonSerializer<LocalDate>() {
            @Override
            public void serialize(LocalDate value, JsonGenerator generator,
                                  SerializerProvider serializers) throws java.io.IOException {
                generator.writeString(value.format(DATE));
            }
        };
    }

    private static JsonSerializer<LocalTime> timeSerializer() {
        return new JsonSerializer<LocalTime>() {
            @Override
            public void serialize(LocalTime value, JsonGenerator generator,
                                  SerializerProvider serializers) throws java.io.IOException {
                generator.writeString(value.format(TIME));
            }
        };
    }

    private static JsonDeserializer<LocalDateTime> dateTimeDeserializer() {
        return new JsonDeserializer<LocalDateTime>() {
            @Override
            public LocalDateTime deserialize(JsonParser parser, DeserializationContext context)
                    throws java.io.IOException {
                String text = parser.getValueAsString();
                if (text == null || text.isEmpty()) {
                    return null;
                }
                return LocalDateTime.parse(text, DATE_TIME);
            }
        };
    }

    private static JsonDeserializer<LocalDate> dateDeserializer() {
        return new JsonDeserializer<LocalDate>() {
            @Override
            public LocalDate deserialize(JsonParser parser, DeserializationContext context)
                    throws java.io.IOException {
                String text = parser.getValueAsString();
                if (text == null || text.isEmpty()) {
                    return null;
                }
                return LocalDate.parse(text, DATE);
            }
        };
    }

    private static JsonDeserializer<LocalTime> timeDeserializer() {
        return new JsonDeserializer<LocalTime>() {
            @Override
            public LocalTime deserialize(JsonParser parser, DeserializationContext context)
                    throws java.io.IOException {
                String text = parser.getValueAsString();
                if (text == null || text.isEmpty()) {
                    return null;
                }
                return LocalTime.parse(text, TIME);
            }
        };
    }
}
