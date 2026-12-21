package com.logistics.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapGetter;

import java.util.HashMap;
import java.util.Map;

public class TraceContext {
    private static final TextMapGetter<Map<String, String>> GETTER = new TextMapGetter<>() {
        public Iterable<String> keys(Map<String, String> source) { return source.keySet(); }
        public String get(Map<String, String> source, String key) { return source.get(key); }
    };
    private final ObjectMapper mapper;
    private final Json json;

    public TraceContext(ObjectMapper mapper, Json json) {
        this.mapper = mapper;
        this.json = json;
    }

    public String capture() {
        Map<String, String> trace = new HashMap<>();
        GlobalOpenTelemetry.getPropagators().getTextMapPropagator().inject(Context.current(), trace, Map::put);
        return json.write(trace);
    }

    public Context restore(String value) {
        try {
            Map<String, String> trace = mapper.readValue(value, new TypeReference<>() {});
            return GlobalOpenTelemetry.getPropagators().getTextMapPropagator().extract(Context.root(), trace, GETTER);
        } catch (Exception ex) {
            return Context.root();
        }
    }
}
