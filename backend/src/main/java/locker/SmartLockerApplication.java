package locker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class SmartLockerApplication {
    public static void main(String[] args) {
        SpringApplication.run(SmartLockerApplication.class, args);
        System.out.println("Smart Locker start running: http://localhost:7816");
    }
}
