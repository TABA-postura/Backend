package com.postura.ai.service;

import com.postura.ai.repository.PostureLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class LogCleanupServiceTest {

    @Test
    void 스프링이_주입한_리포지토리로_오래된_로그를_삭제한다() {
        PostureLogRepository repository = mock(PostureLogRepository.class);

        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(PostureLogRepository.class, () -> repository);
            context.register(LogCleanupService.class);
            context.refresh();

            context.getBean(LogCleanupService.class).cleanupOldLogs();
        }

        verify(repository).deleteByTimestampBefore(any(LocalDateTime.class));
    }
}
