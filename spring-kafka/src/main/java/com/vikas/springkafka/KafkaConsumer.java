package com.vikas.springkafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class KafkaConsumer {

	@KafkaListener(topics = "test-topic", groupId = "spring-ssl-group")
	public void consume(String message) {

		System.out.println("Received: " + message);
	}
}
