package com.postura.monitor.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RealtimeFeedbackServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void 오래_일시정지해도_누적_횟수가_남도록_만료_시간을_설정한다() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        when(redisTemplate.opsForHash()).thenReturn(mock(HashOperations.class));

        new RealtimeFeedbackService(redisTemplate).updatePostureCache(1L, List.of("GOOD"));

        ArgumentCaptor<Long> timeout = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<TimeUnit> unit = ArgumentCaptor.forClass(TimeUnit.class);
        verify(redisTemplate).expire(eq("posture:feedback:1"), timeout.capture(), unit.capture());
        assertTrue(unit.getValue().toHours(timeout.getValue()) >= 24);
    }
}
