package com.fooddelivery.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

/**
 * Isolates MongoDB auditing configuration from {@code @SpringBootApplication}
 * so web-slice tests ({@code @WebMvcTest}) can run without bootstrapping MongoDB.
 */
@Configuration
@EnableMongoAuditing
public class MongoConfig {
}
