package com.example.order.outbox;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@EnableAsync
@EnableScheduling
@Configuration
public class MessageRelayConfig {


    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Bean
    public KafkaTemplate<String, String> messageRelayKafkaTemplate() {

        Map<String, Object> configProps = new HashMap<>();      //key값은 String, value는 Object로, value에 integer가 들어올 수도 있기에.
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.ACKS_CONFIG, "all");

        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(configProps));

    }


    @Bean
    public Executor messageRelayPublishEventExecutors() {

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(25); //기본 스레드 수
        executor.setMaxPoolSize(50);  //최대 스레드 수
        executor.setQueueCapacity(100); //최대 작업대기 수. 한 번에 그 이상 들어오는 건 취소될 수도 있음. 그건 배치처리로 처리.
        executor.setThreadNamePrefix("publish-event-");
        return executor;


    }


    //배치처리 스레드는 1개
    //배치처리 스케쥴러에 스레드를 여러 개 설정해도 배치 한 번의 실행은 스레드 하나가 맡는다.
    //for문의 각 outbox가 자동으로 여러 스레드에 분배되고 처리되지 않는다. 그냥 스레드 하나가 처리되는 구조.
    @Bean
    public Executor messageRelayPublishPendingEventExecutor() {
        return Executors.newSingleThreadScheduledExecutor();
    }


}
