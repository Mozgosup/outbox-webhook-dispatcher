package com.mozgosup.owd;

import org.springframework.boot.SpringApplication;

public class TestOutboxWebhookDispatcherApplication {

    public static void main(String[] args) {
        SpringApplication.from(OutboxWebhookDispatcherApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
