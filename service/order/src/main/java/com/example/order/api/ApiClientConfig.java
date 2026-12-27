package com.example.order.api;

import com.example.order.api.book.BookApiClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class ApiClientConfig {

    @Bean
    public BookApiClient bookApiClient() {
        HttpComponentsClientHttpRequestFactory factory = new HttpComponentsClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(10));

        return new BookApiClient(
                RestClient.builder()
                        .requestFactory(factory)
                        .baseUrl("http://localhost:8080")
                        .build()
        );

    }

}
