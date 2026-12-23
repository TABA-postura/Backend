package com.postura.report.service;

import com.postura.ai.repository.PostureLogRepository;
import com.postura.monitor.entity.MonitoringSession;
import com.postura.monitor.entity.SessionStatus;
import com.postura.monitor.repository.MonitoringSessionRepository;
import com.postura.report.entity.AggregateStat;
import com.postura.report.repository.AggregateStatRepository;
import com.postura.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StatAggregationServiceTest {

    private static final long USER_ID = 1L;
    private static final LocalDate DATE = LocalDate.of(2025, 12, 1);

    // 경고 로그 조회는 스텁하지 않으므로 항상 빈 목록을 반환한다.
    private final PostureLogRepository postureLogRepository = mock(PostureLogRepository.class);
    private final AggregateStatRepository aggregateStatRepository = mock(AggregateStatRepository.class);
    private final MonitoringSessionRepository sessionRepository = mock(MonitoringSessionRepository.class);
    private final StatAggregationService service = new StatAggregationService(
            postureLogRepository, aggregateStatRepository, mock(UserRepository.class), sessionRepository);

    @Test
    void 경고가_없는_날도_통계를_저장한다() {
        givenCompletedSession(100L, 100L);

        service.aggregateStatsForUser(USER_ID, DATE);

        ArgumentCaptor<AggregateStat> saved = ArgumentCaptor.forClass(AggregateStat.class);
        verify(aggregateStatRepository).save(saved.capture());
        assertEquals(100.0, saved.getValue().getCorrectRatio());
        assertEquals(0, saved.getValue().getTotalWarningCount());
        assertTrue(saved.getValue().isGoalAchieved());
    }

    @Test
    void 사용자가_감지되지_않은_날은_통계를_저장하지_않는다() {
        givenCompletedSession(0L, 100L);

        service.aggregateStatsForUser(USER_ID, DATE);

        verify(aggregateStatRepository, never()).save(any());
    }

    private void givenCompletedSession(long goodCount, long totalCount) {
        MonitoringSession session = MonitoringSession.builder()
                .status(SessionStatus.COMPLETED)
                .finalGoodCount(goodCount)
                .finalTotalCount(totalCount)
                .build();
        when(sessionRepository.findAllByUserIdAndStartAtBetween(eq(USER_ID), any(), any()))
                .thenReturn(List.of(session));
    }
}
