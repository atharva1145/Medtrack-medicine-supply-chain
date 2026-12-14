package com.medtrack.common.events;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("prod")
public class RabbitMqConfig {

    public static final String EXCHANGE_NAME = "medtrack.events";
    public static final String INVENTORY_QUEUE = "medtrack.inventory.events";
    public static final String TRANSFER_QUEUE = "medtrack.transfer.events";
    public static final String INVENTORY_ROUTING_KEY = "inventory.changed";
    public static final String TRANSFER_ROUTING_KEY = "transfer.changed";

    @Bean
    public TopicExchange medtrackExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }

    @Bean
    public Queue inventoryQueue() {
        return new Queue(INVENTORY_QUEUE, true);
    }

    @Bean
    public Queue transferQueue() {
        return new Queue(TRANSFER_QUEUE, true);
    }

    @Bean
    public Binding inventoryBinding(Queue inventoryQueue, TopicExchange medtrackExchange) {
        return BindingBuilder.bind(inventoryQueue).to(medtrackExchange).with(INVENTORY_ROUTING_KEY);
    }

    @Bean
    public Binding transferBinding(Queue transferQueue, TopicExchange medtrackExchange) {
        return BindingBuilder.bind(transferQueue).to(medtrackExchange).with(TRANSFER_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
