package com.mozgosup.owd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mozgosup.owd.domain.model.OutboxStatus;
import com.mozgosup.owd.persistence.repository.EventOutboxRepository;
import com.mozgosup.owd.persistence.repository.SubscriptionRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiIntegrationTests {

    private static final String SECRET = "test-subscription-secret";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventOutboxRepository outboxRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Test
    void createsEventAndPersistsOutboxRow() throws Exception {
        var request = eventRequest();
        var result = postJson("/events", request)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventId").value(request.get("eventId").asText()))
                .andExpect(jsonPath("$.status").value("NEW"));

        var row = outboxRepository.findById(responseId(result, "outboxId")).orElseThrow();
        assertThat(row.getEventId()).isEqualTo(UUID.fromString(request.get("eventId").asText()));
        assertThat(row.getEventType()).isEqualTo(request.get("eventType").asText());
        assertThat(row.getPayload()).isEqualTo(request.get("payload"));
        assertThat(row.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(row.getPublishAttempts()).isZero();
    }

    @Test
    void reusesOutboxRowOnSequentialReplay() throws Exception {
        var request = eventRequest();
        long rowsBefore = outboxRepository.count();
        var created = postJson("/events", request).andExpect(status().isCreated());
        UUID id = responseId(created, "outboxId");

        postJson("/events", request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outboxId").value(id.toString()));

        assertThat(outboxRepository.count()).isEqualTo(rowsBefore + 1);
        assertThat(outboxRepository.findById(id)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"eventId", "eventType", "payload"})
    void rejectsInvalidEventWithoutInserting(String field) throws Exception {
        var request = eventRequest();
        if (field.equals("eventType")) {
            request.put(field, " ");
        } else {
            request.remove(field);
        }
        long rowsBefore = outboxRepository.count();

        postJson("/events", request).andExpect(status().isBadRequest());

        assertThat(outboxRepository.count()).isEqualTo(rowsBefore);
    }

    @Test
    void createsSubscriptionAndPersistsItWithoutExposingSecret() throws Exception {
        var request = subscriptionRequest();
        var result = postJson("/subscriptions", request)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventType").value(request.get("eventType").asText()))
                .andExpect(jsonPath("$.callbackUrl").value(request.get("callbackUrl").asText()))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.secret").doesNotHaveJsonPath())
                .andExpect(content().string(not(containsString(SECRET))));

        var row = subscriptionRepository.findById(responseId(result, "id")).orElseThrow();
        assertThat(row.getEventType()).isEqualTo(request.get("eventType").asText());
        assertThat(row.getCallbackUrl()).isEqualTo(request.get("callbackUrl").asText());
        assertThat(row.isActive()).isTrue();
        assertThat(row.getSecret()).isEqualTo(SECRET);
    }

    @Test
    void reusesSubscriptionOnSequentialReplayWithoutExposingSecret() throws Exception {
        var request = subscriptionRequest();
        long rowsBefore = subscriptionRepository.count();
        var created = postJson("/subscriptions", request).andExpect(status().isCreated());
        UUID id = responseId(created, "id");

        postJson("/subscriptions", request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.secret").doesNotHaveJsonPath())
                .andExpect(content().string(not(containsString(SECRET))));

        assertThat(subscriptionRepository.count()).isEqualTo(rowsBefore + 1);
        assertThat(subscriptionRepository.findById(id)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"eventType", "callbackUrl", "secret"})
    void rejectsInvalidSubscriptionWithoutInserting(String field) throws Exception {
        var request = subscriptionRequest();
        request.put(field, field.equals("secret") ? "short" : " ");
        long rowsBefore = subscriptionRepository.count();

        postJson("/subscriptions", request).andExpect(status().isBadRequest());

        assertThat(subscriptionRepository.count()).isEqualTo(rowsBefore);
    }

    private ObjectNode eventRequest() {
        var request = objectMapper.createObjectNode();
        request.put("eventId", UUID.randomUUID().toString());
        request.put("eventType", "order.created");
        request.putObject("payload").put("orderNumber", "A123");
        return request;
    }

    private ObjectNode subscriptionRequest() {
        return objectMapper.createObjectNode()
                .put("eventType", "order.created")
                .put("callbackUrl", "https://example.test/hooks/" + UUID.randomUUID())
                .put("secret", SECRET);
    }

    private ResultActions postJson(String path, JsonNode request) throws Exception {
        return mockMvc.perform(post(path)
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)));
    }

    private UUID responseId(ResultActions result, String field) throws Exception {
        var response = objectMapper.readTree(result.andReturn().getResponse().getContentAsByteArray());
        return UUID.fromString(response.get(field).asText());
    }
}
