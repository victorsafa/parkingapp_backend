package es.safareyes.parkingapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients(basePackages = "es.safareyes.parkingapp.client")
public class ParkingappApplication {

    public static void main(String[] args) {
        SpringApplication.run(ParkingappApplication.class, args);
    }
}