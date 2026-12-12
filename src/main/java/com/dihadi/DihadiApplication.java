package com.dihadi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DihadiApplication {

    public static void main(String[] args) {
        // The simulated city is Bengaluru; "today" must mean today in India regardless of server location.
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Kolkata"));
        SpringApplication.run(DihadiApplication.class, args);
    }
}
