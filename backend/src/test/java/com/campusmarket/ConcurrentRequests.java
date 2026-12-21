package com.campusmarket;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;

/** 用两个独立会话同时发起请求，按状态码排序，避免依赖哪个线程先提交。 */
final class ConcurrentRequests {

    private ConcurrentRequests() {}

    static List<MvcResult> submit(MockMvc mvc, RequestBuilder first, RequestBuilder second,
                                  int expectedSecondStatus) throws Exception {
        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return mvc.perform(first).andReturn();
            });
            var b = pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return mvc.perform(second).andReturn();
            });
            var results = Stream.of(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS))
                    .sorted(Comparator.comparingInt(result -> result.getResponse().getStatus())).toList();
            assertEquals(List.of(201, expectedSecondStatus),
                    results.stream().map(result -> result.getResponse().getStatus()).toList());
            return results;
        }
    }
}
