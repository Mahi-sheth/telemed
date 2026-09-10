package com.mediconnect.telemed;

import org.mockito.Mockito;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Configuration
@Profile("test")
public class InMemoryRedisConfig {

    @Bean
    @SuppressWarnings("unchecked")
    public RedisTemplate<String, Object> redisTemplate() {
        ConcurrentHashMap<String, Object> store = new ConcurrentHashMap<>();
        ConcurrentHashMap<String, AtomicLong> counters = new ConcurrentHashMap<>();

        RedisTemplate<String, Object> template = Mockito.mock(RedisTemplate.class);
        ValueOperations<String, Object> ops = Mockito.mock(ValueOperations.class);
        Mockito.when(template.opsForValue()).thenReturn(ops);
        Mockito.when(ops.get(Mockito.anyString())).thenAnswer(inv -> store.get(inv.getArgument(0)));
        Mockito.doAnswer(inv -> {
            store.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        }).when(ops).set(Mockito.anyString(), Mockito.any());
        Mockito.doAnswer(inv -> {
            store.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        }).when(ops).set(Mockito.anyString(), Mockito.any(), Mockito.any(Duration.class));
        Mockito.when(ops.increment(Mockito.anyString())).thenAnswer(inv ->
                counters.computeIfAbsent(inv.getArgument(0), key -> new AtomicLong(0)).incrementAndGet());
        Mockito.when(template.expire(Mockito.anyString(), Mockito.any(Duration.class))).thenReturn(Boolean.TRUE);
        Mockito.when(template.delete(Mockito.anyString())).thenAnswer(inv -> store.remove(inv.getArgument(0)) != null);
        return template;
    }
}
