package com.example.portfolioassistente;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class PortfolioAssistenteApplication {

    public static void main(String[] args) {
        SpringApplication.run(PortfolioAssistenteApplication.class, args);
    }
}
