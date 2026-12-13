package com.isoftstone.container;

import com.isoftstone.common.exception.BizException;
import com.isoftstone.container.service.ContainerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.profiles.active=h2",
        "spring.datasource.url=jdbc:h2:mem:versiontest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.config.enabled=false",
        "spring.cloud.nacos.config.import-check.enabled=false"
})
class OptimisticLockingTest {

    @Autowired
    private ContainerService containerService;

    @Test
    void twoConcurrentTransitionsHaveExactlyOneWinner() throws Exception {
        int racers = 2;
        CyclicBarrier start = new CyclicBarrier(racers);
        ExecutorService pool = Executors.newFixedThreadPool(racers);
        List<Callable<Boolean>> jobs = new ArrayList<>();
        for (int i = 0; i < racers; i++) {
            jobs.add(() -> {
                start.await();
                try {
                    containerService.updateStatus("MSKU1234567", "DISPATCHED", "IN_YARD", null);
                    return true;
                } catch (BizException expected) {
                    return false;
                }
            });
        }
        List<Future<Boolean>> results = pool.invokeAll(jobs);
        long winners = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                winners++;
            }
        }
        pool.shutdown();
        assertThat(winners).isEqualTo(1);
    }
}
