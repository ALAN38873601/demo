package com.orderingtest;

import org.mybatis.spring.annotation.MapperScan;
import org.mybatis.spring.annotation.MapperScans;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.orderingtest.mapper")
public class OrderingtestApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderingtestApplication.class, args);
    }

}
