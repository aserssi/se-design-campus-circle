package cn.campuscircle;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class CampusCircle {
    public static void main(String[] args) {
        SpringApplication.run(CampusCircle.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
