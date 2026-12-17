package com.lnct.food;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling   // for the SSE heartbeat in EventBroadcaster
public class FoodDonationApplication {

    public static void main(String[] args) {
        SpringApplication.run(FoodDonationApplication.class, args);
    }
}
