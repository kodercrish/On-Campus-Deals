package com.oncampusdeals.chat.integration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/** Subscribes this replica to the chat channel. */
@Configuration
@ConditionalOnProperty(name = "chat.broker", havingValue = "redis", matchIfMissing = true)
public class RedisConfig {

    @Bean
    public RedisMessageListenerContainer redisListenerContainer(RedisConnectionFactory connectionFactory,
            RedisMessageBroker broker) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(broker, new ChannelTopic(RedisMessageBroker.CHANNEL));
        return container;
    }
}
