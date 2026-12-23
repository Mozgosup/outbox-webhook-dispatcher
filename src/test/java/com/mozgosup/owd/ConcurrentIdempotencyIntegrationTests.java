package com.mozgosup.owd;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ConcurrentIdempotencyIntegrationTests.InsertBarrierConfiguration.class})
class ConcurrentIdempotencyIntegrationTests {

    private static final ThreadLocal<CyclicBarrier> INSERT_BARRIER = new ThreadLocal<>();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void reusesOneOutboxRowOnConcurrentReplay() throws Exception {
        UUID eventId = UUID.randomUUID();
        var request = Map.of(
                "eventId", eventId,
                "eventType", "order.created",
                "payload", Map.of("orderNumber", "A123")
        );

        assertConcurrentReplay("/events", request, "outboxId", () -> jdbcTemplate.queryForList(
                "SELECT id FROM events_outbox WHERE event_id = ?", UUID.class, eventId
        ));
    }

    @Test
    void reusesOneSubscriptionOnConcurrentReplay() throws Exception {
        String eventType = "order.created";
        String callbackUrl = "https://example.test/hooks/" + UUID.randomUUID();
        var request = Map.of(
                "eventType", eventType,
                "callbackUrl", callbackUrl,
                "secret", "test-subscription-secret"
        );

        assertConcurrentReplay("/subscriptions", request, "id", () -> jdbcTemplate.queryForList(
                "SELECT id FROM subscriptions WHERE event_type = ? AND callback_url = ?",
                UUID.class, eventType, callbackUrl
        ));
    }

    private void assertConcurrentReplay(
            String path, Object request, String idField, Supplier<List<UUID>> findPersistedIds
    ) throws Exception {
        byte[] body = objectMapper.writeValueAsBytes(request);
        var bothInsertsReachedBarrier = new AtomicBoolean();
        var barrier = new CyclicBarrier(2, () -> bothInsertsReachedBarrier.set(true));
        Callable<MockHttpServletResponse> sendRequest = () -> {
            INSERT_BARRIER.set(barrier);
            try {
                return mockMvc.perform(post(path).contentType(APPLICATION_JSON).content(body))
                        .andReturn().getResponse();
            } finally {
                INSERT_BARRIER.remove();
            }
        };

        var executor = Executors.newFixedThreadPool(2);
        try {
            var requests = executor.invokeAll(List.of(sendRequest, sendRequest), 30, TimeUnit.SECONDS);
            assertThat(requests).noneMatch(Future::isCancelled, "both requests finish within the timeout");
            assertThat(bothInsertsReachedBarrier.get()).as("both requests reached the insert barrier").isTrue();
            var persistedIds = findPersistedIds.get();
            assertThat(persistedIds).as("persisted IDs for the request key").hasSize(1);

            var responses = List.of(requests.get(0).get(), requests.get(1).get());
            assertThat(responses).extracting(MockHttpServletResponse::getStatus)
                    .containsExactlyInAnyOrder(HttpStatus.CREATED.value(), HttpStatus.OK.value());
            for (var response : responses) {
                var json = objectMapper.readTree(response.getContentAsByteArray());
                assertThat(json.path(idField).asText()).isEqualTo(persistedIds.getFirst().toString());
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class InsertBarrierConfiguration {

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource) {
                @Override
                public <T> List<T> query(String sql, RowMapper<T> rowMapper, Object... args) {
                    var barrier = INSERT_BARRIER.get();
                    if (barrier != null && sql.startsWith("INSERT INTO ")) {
                        assertThat(TransactionSynchronizationManager.hasResource(dataSource))
                                .as("JPA transaction has bound the JDBC datasource").isTrue();
                        try {
                            barrier.await(10, TimeUnit.SECONDS);
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            throw new AssertionError("Interrupted while waiting for both inserts", ex);
                        } catch (BrokenBarrierException | TimeoutException ex) {
                            throw new AssertionError("Both requests did not reach the insert barrier", ex);
                        }
                    }
                    return super.query(sql, rowMapper, args);
                }
            };
        }
    }
}
